package com.ielts.backend.service.profile;

import com.ielts.backend.dto.response.DiagnosisResponse;
import com.ielts.backend.dto.response.DiagnosisResponse.Action;
import com.ielts.backend.dto.response.DiagnosisResponse.Bottleneck;
import com.ielts.backend.dto.response.DiagnosisResponse.ErrorEvidence;
import com.ielts.backend.dto.response.DiagnosisResponse.RaiseStep;
import com.ielts.backend.dto.response.DiagnosisResponse.SubSkillNeed;
import com.ielts.backend.dto.response.PersonalizationResponse.NodeRef;
import com.ielts.backend.dto.response.PersonalizationResponse.PracticeResource;
import com.ielts.backend.service.kg.KgGraphClient.BandDescriptorRow;
import com.ielts.backend.service.kg.KgGraphClient.SkillStructureRow;
import com.ielts.backend.service.kg.KgGraphClient.SubSkillResourceRow;
import com.ielts.backend.service.profile.PersonalizationAssembler.GradedAttempt;
import com.ielts.backend.service.profile.PersonalizationAssembler.Graph;
import com.ielts.backend.service.profile.PersonalizationAssembler.MasteryState;
import com.ielts.backend.service.profile.RecommendationPlanner.KgV1;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Diagnosis of one graded attempt: why it is not at the band aimed at. Pure, like {@link PersonalizationAssembler}.
 * <ol>
 *   <li>The band aimed at is the target when the attempt is below it, otherwise the next half band.</li>
 *   <li>The plan raises the lowest criterion by one band until the IELTS overall (mean rounded to the nearest 0.5)
 *       reaches it; at equal bands a criterion not raised yet, then the one with more errors, goes first. Its criteria are the bottlenecks.</li>
 *   <li>Each bottleneck gets the BandDescriptor of its next band and the SubSkills it REQUIRES, and a cause: ERRORS
 *       (two or more errors, or one that was already in a previous attempt) or RANGE (the band is held by what the
 *       next band requires, not by errors).</li>
 *   <li>At most two actions: fix the main error, or build what the next band requires, each with a KG Resource.</li>
 * </ol>
 */
public final class AttemptDiagnoser {

    public static final int MAX_ACTIONS = 2;
    /** Previous attempts in which an error counts as recurring. */
    public static final int PREVIOUS_WINDOW = 3;
    private static final int MAX_STEPS = 16;
    private static final double UNKNOWN_MASTERY = 0.5;
    private static final String PRONUNCIATION_CRITERION = "CRIT_S_P";
    private static final List<String> CRITERION_ORDER = List.of(
            "CRIT_W_TA", "CRIT_W_TR", "CRIT_W_CC", "CRIT_W_LR", "CRIT_W_GRA",
            "CRIT_S_FC", "CRIT_S_LR", "CRIT_S_GRA", "CRIT_S_P");

    /** One quote of the grader with an ErrorType. */
    record Evidence(String errorType, String quote, String suggestion) {
    }

    /** Criterion bands and evidence of the structured feedback, in criterion order. */
    record Feedback(Map<String, Integer> bands, Map<String, List<Evidence>> evidence, Set<String> indirect) {
    }

    private AttemptDiagnoser() {
    }

    /**
     * @param overallBand stored overall band of the attempt; recomputed from the criteria when null
     * @param feedback    ai_structured_feedback of the attempt
     * @param answers     answers of the attempt (Speaking: pronunciation scores)
     * @param previous    earlier graded attempts of the same skill, oldest first
     * @return null when the feedback has no criterion band
     */
    public static DiagnosisResponse diagnose(UUID submissionId, String skill, String kgSkill, Double targetBand,
                                             BigDecimal overallBand, Map<String, Object> feedback,
                                             Map<String, Object> answers, List<GradedAttempt> previous,
                                             List<SkillStructureRow> structure, KgV1 v1,
                                             Map<String, MasteryState> states, List<SubSkillResourceRow> resources,
                                             Map<UUID, Integer> practicedCounts) {
        Feedback fb = parse(feedback, answers);
        if (fb.bands().isEmpty()) {
            return null;
        }
        Graph graph = Graph.of(structure);
        double overall = overallBand != null ? overallBand.doubleValue() : overallOf(fb.bands());

        DiagnosisResponse.DiagnosisResponseBuilder out = DiagnosisResponse.builder()
                .submissionId(submissionId)
                .skill(skill)
                .kgSkill(kgSkill)
                .overallBand(overall)
                .targetBand(targetBand);
        if (overall >= 9.0) {
            return out.status("TOP_BAND")
                    .headlineVi(String.format(Locale.ROOT, "Bài này đạt band %s, không còn tiêu chí nào cần nâng.",
                            formatBand(overall)))
                    .plan(List.of()).bottlenecks(List.of()).actions(List.of())
                    .build();
        }
        String status = targetBand == null ? "NO_TARGET" : overall < targetBand ? "BELOW_TARGET" : "TARGET_REACHED";
        double aim = "BELOW_TARGET".equals(status) ? targetBand : Math.min(9.0, overall + 0.5);

        // Errors seen in the previous attempts, for the recurring flag
        Set<String> previousErrors = new HashSet<>();
        for (int i = Math.max(0, previous.size() - PREVIOUS_WINDOW); i < previous.size(); i++) {
            previousErrors.addAll(previous.get(i).errorIds());
        }

        // 1. Plan: raise the lowest criterion by one band until the overall band reaches the aim
        Map<String, Integer> working = new LinkedHashMap<>(fb.bands());
        Map<String, Integer> raisedTo = new LinkedHashMap<>();
        int steps = 0;
        while (overallOf(working) < aim && steps++ < MAX_STEPS) {
            String next = pickRaise(working, fb, true);
            if (next == null) {
                next = pickRaise(working, fb, false);
            }
            if (next == null) {
                break;
            }
            working.merge(next, 1, Integer::sum);
            raisedTo.put(next, working.get(next));
        }
        List<RaiseStep> plan = new ArrayList<>();
        raisedTo.forEach((criterionId, to) -> plan.add(RaiseStep.builder()
                .criterion(graph.node(criterionId))
                .fromBand(fb.bands().get(criterionId))
                .toBand(to)
                .build()));

        // 2. Bottlenecks: the criteria of the plan
        Map<String, Map<Integer, BandDescriptorRow>> descriptors = new HashMap<>();
        for (BandDescriptorRow d : v1.descriptors()) {
            descriptors.computeIfAbsent(d.criterionId(), k -> new HashMap<>()).put(d.band(), d);
        }
        List<Bottleneck> bottlenecks = new ArrayList<>();
        for (String criterionId : raisedTo.keySet()) {
            bottlenecks.add(bottleneckOf(criterionId, fb, graph, descriptors, previousErrors, states, v1));
        }

        // 3. Actions: one per bottleneck, then what the next band requires for the first one
        List<Action> actions = new ArrayList<>();
        Set<String> usedResources = new HashSet<>();
        for (Bottleneck b : bottlenecks) {
            if (actions.size() >= MAX_ACTIONS) {
                break;
            }
            Action action = "ERRORS".equals(b.getCause())
                    ? fixAction(b, graph, resources, practicedCounts, v1, usedResources)
                    : rangeAction(b, resources, practicedCounts, usedResources);
            if (action != null) {
                actions.add(action);
            }
        }
        if (actions.size() < MAX_ACTIONS && !bottlenecks.isEmpty() && "ERRORS".equals(bottlenecks.get(0).getCause())) {
            Action range = rangeAction(bottlenecks.get(0), resources, practicedCounts, usedResources);
            if (range != null) {
                actions.add(range);
            }
        }

        return out.status(status)
                .aimBand(aim)
                .plan(plan)
                .projectedBand(overallOf(working))
                .bottlenecks(bottlenecks)
                .actions(actions)
                .headlineVi(headline(status, overall, targetBand, aim, plan))
                .build();
    }

    // ------------------------------------------------------------------------------------------- feedback

    /** Reads the criterion bands and the evidence. A Pronunciation band without pronunciation scores is indirect. */
    static Feedback parse(Map<String, Object> feedback, Map<String, Object> answers) {
        boolean pronunciationScored = answers != null
                && answers.get("pronunciation") instanceof Map<?, ?> scores && !scores.isEmpty();
        Map<String, Integer> bands = new HashMap<>();
        Map<String, List<Evidence>> evidence = new HashMap<>();
        Set<String> indirect = new HashSet<>();
        if (feedback != null && feedback.get("criteria") instanceof Map<?, ?> criteria) {
            for (Map.Entry<?, ?> entry : criteria.entrySet()) {
                if (!(entry.getKey() instanceof String criterionId) || !(entry.getValue() instanceof Map<?, ?> body)
                        || !(body.get("band") instanceof Number band)) {
                    continue;
                }
                bands.put(criterionId, band.intValue());
                if (PRONUNCIATION_CRITERION.equals(criterionId) && !pronunciationScored) {
                    indirect.add(criterionId);
                }
                List<Evidence> items = new ArrayList<>();
                if (body.get("evidence") instanceof Iterable<?> list) {
                    for (Object item : list) {
                        if (item instanceof Map<?, ?> ev && ev.get("error_type") instanceof String code
                                && !code.isBlank()) {
                            items.add(new Evidence(code, text(ev.get("quote")), text(ev.get("suggestion"))));
                        }
                    }
                }
                evidence.put(criterionId, items);
            }
        }
        Map<String, Integer> ordered = new LinkedHashMap<>();
        bands.keySet().stream().sorted(Comparator.comparingInt(AttemptDiagnoser::order).thenComparing(c -> c))
                .forEach(c -> ordered.put(c, bands.get(c)));
        return new Feedback(ordered, evidence, indirect);
    }

    /** IELTS overall band: mean of the criteria rounded to the nearest 0.5 (6.25 -> 6.5, 6.75 -> 7.0). */
    static double overallOf(Map<String, Integer> bands) {
        double mean = bands.values().stream().mapToInt(Integer::intValue).average().orElse(0);
        return Math.round(mean * 2) / 2.0;
    }

    /**
     * The lowest criterion below 9; at equal bands the one raised fewer times (two criteria up one band each rather
     * than one up two), then the one with more errors, then the criterion order.
     */
    private static String pickRaise(Map<String, Integer> working, Feedback fb, boolean directOnly) {
        return working.entrySet().stream()
                .filter(e -> e.getValue() < 9)
                .filter(e -> !directOnly || !fb.indirect().contains(e.getKey()))
                .min(Comparator.comparingInt((Map.Entry<String, Integer> e) -> e.getValue())
                        .thenComparingInt(e -> e.getValue() - fb.bands().get(e.getKey()))
                        .thenComparingInt(e -> -fb.evidence().getOrDefault(e.getKey(), List.of()).size())
                        .thenComparingInt(e -> order(e.getKey())))
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    // ------------------------------------------------------------------------------------------- bottleneck

    private static Bottleneck bottleneckOf(String criterionId, Feedback fb, Graph graph,
                                           Map<String, Map<Integer, BandDescriptorRow>> descriptors,
                                           Set<String> previousErrors, Map<String, MasteryState> states, KgV1 v1) {
        int band = fb.bands().get(criterionId);
        int next = Math.max(RecommendationPlanner.MIN_DESCRIPTOR_BAND, band + 1);
        BandDescriptorRow descriptor = descriptors.getOrDefault(criterionId, Map.of()).get(next);

        // Errors of this criterion, grouped by ErrorType, most frequent first
        Map<String, List<Evidence>> byError = new LinkedHashMap<>();
        for (Evidence e : fb.evidence().getOrDefault(criterionId, List.of())) {
            byError.computeIfAbsent(e.errorType(), k -> new ArrayList<>()).add(e);
        }
        List<ErrorEvidence> errors = new ArrayList<>();
        byError.forEach((errorId, items) -> errors.add(ErrorEvidence.builder()
                .errorType(graph.node(errorId))
                .count(items.size())
                .quote(items.get(0).quote())
                .suggestion(items.get(0).suggestion())
                .recurring(previousErrors.contains(errorId))
                .remediable(v1.remediable(errorId))
                .build()));
        errors.sort(Comparator.comparingInt((ErrorEvidence e) -> -e.getCount())
                .thenComparing(e -> !e.isRecurring())
                .thenComparing(e -> !e.isRemediable()));
        int errorCount = errors.stream().mapToInt(ErrorEvidence::getCount).sum();
        boolean recurring = errors.stream().anyMatch(ErrorEvidence::isRecurring);
        String cause = errorCount >= 2 || recurring ? "ERRORS" : "RANGE";

        List<String> ofCriterion = graph.subSkillsOf(criterionId);
        List<SubSkillNeed> required = descriptor == null ? List.of() : descriptor.required().stream()
                .filter(ofCriterion::contains)
                .sorted(Comparator.comparingDouble((String s) -> masteryOr(states, s)).thenComparing(s -> s))
                .map(s -> SubSkillNeed.builder()
                        .subSkill(graph.node(s))
                        .mastery(states.containsKey(s) ? round3(states.get(s).mastery()) : null)
                        .build())
                .toList();

        String causeVi;
        if ("ERRORS".equals(cause)) {
            causeVi = String.format(Locale.ROOT, "Có %d lỗi ở tiêu chí này%s. Sửa các lỗi này là cách nhanh nhất "
                    + "để lên band %d.", errorCount, recurring ? ", trong đó có lỗi đã gặp ở bài trước" : "", next);
        } else if (errorCount == 0) {
            causeVi = String.format(Locale.ROOT, "AI không ghi nhận lỗi cụ thể ở tiêu chí này. Band đang bị giới hạn "
                    + "bởi những gì band %d yêu cầu (độ phong phú, độ phát triển ý), không phải do lỗi.", next);
        } else {
            causeVi = String.format(Locale.ROOT, "Chỉ có 1 lỗi ở tiêu chí này nên lỗi không phải lý do chính. Band "
                    + "đang bị giới hạn bởi những gì band %d yêu cầu.", next);
        }
        boolean indirect = fb.indirect().contains(criterionId);
        if (indirect) {
            causeVi += " Band phát âm này được ước lượng gián tiếp vì không có điểm phát âm.";
        }
        return Bottleneck.builder()
                .criterion(graph.node(criterionId))
                .band(band)
                .nextBand(next)
                .descriptorId(descriptor != null ? descriptor.descriptorId() : null)
                .descriptorVi(descriptor != null ? descriptor.summaryVi() : null)
                .cause(cause)
                .causeVi(causeVi)
                .errors(errors)
                .requiredSubSkills(required)
                .indirect(indirect)
                .build();
    }

    // ------------------------------------------------------------------------------------------- actions

    private static Action fixAction(Bottleneck b, Graph graph, List<SubSkillResourceRow> resources,
                                    Map<UUID, Integer> practicedCounts, KgV1 v1, Set<String> used) {
        ErrorEvidence main = b.getErrors().get(0);
        String errorId = main.getErrorType().getId();
        List<String> subSkills = graph.subSkillsOfError(errorId);
        Map<String, SubSkillResourceRow> byId = new LinkedHashMap<>();
        for (SubSkillResourceRow row : resources) {
            if ((row.fixes().contains(errorId) || subSkills.contains(row.subSkillId()))
                    && RecommendationPlanner.repairCandidate(row)) {
                byId.putIfAbsent(row.resourceId(), row);
            }
        }
        List<SubSkillResourceRow> candidates = List.copyOf(byId.values());
        String trigger = RecommendationPlanner.repairTrigger(errorId, "WEAK", candidates, practicedCounts, v1);
        SubSkillResourceRow chosen = candidates.stream()
                .filter(r -> !used.contains(r.resourceId()))
                .sorted(Comparator.comparing((SubSkillResourceRow r) -> !r.fixes().contains(errorId))
                        .thenComparingInt(r -> RecommendationPlanner.repairKindRank(r.kind(), trigger))
                        .thenComparingInt(r -> RecommendationPlanner.bandDistance(r.bands(), b.getBand()))
                        .thenComparingInt(r -> -RecommendationPlanner.lowestBand(r.bands()))
                        .thenComparing(SubSkillResourceRow::resourceId))
                .findFirst().orElse(null);

        StringBuilder detail = new StringBuilder(String.format(Locale.ROOT, "Lỗi này có %d lần trong bài%s.",
                main.getCount(), main.isRecurring() ? " và đã xuất hiện ở bài trước" : ""));
        if (main.getQuote() != null) {
            detail.append(" Ví dụ: “").append(main.getQuote()).append("”");
            if (main.getSuggestion() != null) {
                detail.append(" → ").append(main.getSuggestion());
            }
            detail.append(main.getSuggestion() != null && main.getSuggestion().endsWith(".") ? "" : ".");
        }
        if (!main.isRemediable()) {
            detail.append(" Lỗi này thường là thói quen hoặc sơ suất: hãy tự soát lại bài trước khi nộp.");
        }
        return Action.builder()
                .type("FIX_ERROR")
                .criterion(b.getCriterion())
                .titleVi(String.format(Locale.ROOT, "Sửa lỗi \"%s\" (%s)", name(main.getErrorType()),
                        nameEn(b.getCriterion())))
                .detailVi(detail.toString())
                .resource(resource(chosen, true, practicedCounts, used))
                .build();
    }

    private static Action rangeAction(Bottleneck b, List<SubSkillResourceRow> resources,
                                      Map<UUID, Integer> practicedCounts, Set<String> used) {
        if (b.getDescriptorVi() == null) {
            return null;
        }
        int next = b.getNextBand();
        NodeRef focus = b.getRequiredSubSkills().isEmpty() ? null : b.getRequiredSubSkills().get(0).getSubSkill();
        SubSkillResourceRow chosen = focus == null ? null : resources.stream()
                .filter(r -> r.subSkillId().equals(focus.getId()) && r.topics().isEmpty())
                .filter(r -> !used.contains(r.resourceId()))
                .sorted(Comparator.comparingInt((SubSkillResourceRow r) -> RecommendationPlanner.bandUpKindRank(r.kind(), next))
                        .thenComparingInt(r -> RecommendationPlanner.bandDistance(r.bands(), next - 1))
                        .thenComparingInt(r -> -RecommendationPlanner.lowestBand(r.bands()))
                        .thenComparing(SubSkillResourceRow::resourceId))
                .findFirst().orElse(null);
        String detail = "Band " + next + " cần: " + b.getDescriptorVi()
                + (focus != null ? " Kỹ năng nên tập trung: " + name(focus) + "." : "");
        return Action.builder()
                .type("BUILD_RANGE")
                .criterion(b.getCriterion())
                .titleVi(String.format(Locale.ROOT, "Nâng %s lên band %d", nameEn(b.getCriterion()), next))
                .detailVi(detail)
                .resource(resource(chosen, false, practicedCounts, used))
                .build();
    }

    private static PracticeResource resource(SubSkillResourceRow row, boolean fixesError,
                                             Map<UUID, Integer> practicedCounts, Set<String> used) {
        if (row == null) {
            return null;
        }
        used.add(row.resourceId());
        return RecommendationPlanner.practiceResource(row.resourceId(), row.nameVi(), row.nameEn(), row.kind(),
                row.sqlRef(), row.bands(), fixesError, practicedCounts);
    }

    // ------------------------------------------------------------------------------------------- text

    private static String headline(String status, double overall, Double target, double aim, List<RaiseStep> plan) {
        StringBuilder s = new StringBuilder("Bài này đạt band ").append(formatBand(overall));
        switch (status) {
            case "BELOW_TARGET" -> s.append(", mục tiêu của bạn là ").append(formatBand(target)).append('.');
            case "TARGET_REACHED" -> s.append(", đã đạt mục tiêu ").append(formatBand(target)).append('.');
            default -> s.append('.');
        }
        if (!plan.isEmpty()) {
            List<String> steps = plan.stream()
                    .map(p -> String.format(Locale.ROOT, "%s từ %d lên %d", nameEn(p.getCriterion()), p.getFromBand(),
                            p.getToBand()))
                    .toList();
            String joined = steps.size() == 1 ? steps.get(0)
                    : String.join(", ", steps.subList(0, steps.size() - 1)) + " và " + steps.get(steps.size() - 1);
            s.append(" Để đạt ").append(formatBand(aim)).append(", cần nâng ").append(joined).append('.');
        }
        if ("NO_TARGET".equals(status)) {
            s.append(" Đặt band mục tiêu ở tab Cá nhân hóa để chẩn đoán sát hơn.");
        }
        return s.toString();
    }

    private static String text(Object value) {
        return value instanceof String s && !s.isBlank() ? s.trim() : null;
    }

    private static int order(String criterionId) {
        int i = CRITERION_ORDER.indexOf(criterionId);
        return i >= 0 ? i : CRITERION_ORDER.size();
    }

    private static double masteryOr(Map<String, MasteryState> states, String subSkillId) {
        MasteryState state = states.get(subSkillId);
        return state != null ? state.mastery() : UNKNOWN_MASTERY;
    }

    private static double round3(double value) {
        return Math.round(value * 1000) / 1000.0;
    }

    private static String name(NodeRef n) {
        return n.getNameVi() != null ? n.getNameVi() : n.getNameEn() != null ? n.getNameEn() : n.getId();
    }

    private static String nameEn(NodeRef n) {
        return n.getNameEn() != null ? n.getNameEn() : name(n);
    }

    private static String formatBand(double band) {
        return String.format(Locale.ROOT, "%.1f", band);
    }
}
