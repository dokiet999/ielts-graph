package com.ielts.backend.service.profile;

import com.ielts.backend.dto.response.PersonalizationResponse.NodeRef;
import com.ielts.backend.dto.response.PersonalizationResponse.PracticePrompt;
import com.ielts.backend.dto.response.PersonalizationResponse.PracticeResource;
import com.ielts.backend.dto.response.PersonalizationResponse.Recommendation;
import com.ielts.backend.dto.response.PersonalizationResponse.Recommendations;
import com.ielts.backend.dto.response.PersonalizationResponse.Weakness;
import com.ielts.backend.service.kg.KgGraphClient.BandDescriptorRow;
import com.ielts.backend.service.kg.KgGraphClient.ErrorTypeRow;
import com.ielts.backend.service.kg.KgGraphClient.SubSkillResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.TopicResourceRow;
import com.ielts.backend.service.profile.PersonalizationAssembler.GradedAttempt;
import com.ielts.backend.service.profile.PersonalizationAssembler.MasteryState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * KG v1 recommendations of one skill, in three modes. Pure, like {@link PersonalizationAssembler}.
 * <ul>
 *   <li><b>Repair</b>: one Resource per active error. A remediable error gets a drill first; once the learner has
 *       done a drill for it and the error is still in the latest attempt, a lesson comes first (loop guard). A
 *       non-remediable error (slip or habit) gets a strategy.</li>
 *   <li><b>Band-up</b>: for each criterion below the target, the BandDescriptor of the next band and the weakest
 *       SubSkill it REQUIRES, with a stretch task or a model answer at bands 7-8. Works without errors. Ranked by
 *       {@code 0.5 * (1 - mastery of that SubSkill) + 0.5 * min(gap to the target, 2) / 2}.</li>
 *   <li><b>Topic</b>: topics of the graded prompts where the overall band is clearly below the other topics, or
 *       where Lexical Resource is low or lexical errors recur, with the topic word list or drill (ABOUT) and a
 *       prompt of the same topic at the learner's band.</li>
 * </ul>
 * A Resource is suggested at most once across the three modes.
 */
public final class RecommendationPlanner {

    public static final int MAX_PER_MODE = 3;
    public static final int MIN_DESCRIPTOR_BAND = 5;
    public static final int MAX_DESCRIPTOR_BAND = 8;
    private static final double UNKNOWN_MASTERY = 0.5;
    private static final Set<String> REPAIR_KINDS = Set.of("lesson", "drill", "strategy");

    /** The KG v1 data the planner needs; empty for a v0 graph. */
    public record KgV1(List<BandDescriptorRow> descriptors, Map<String, ErrorTypeRow> errorTypes,
                       List<TopicResourceRow> topicResources, List<TopicPrompt> prompts) {
        public static final KgV1 EMPTY = new KgV1(List.of(), Map.of(), List.of(), List.of());

        public static KgV1 of(List<BandDescriptorRow> descriptors, List<ErrorTypeRow> errorTypes,
                              List<TopicResourceRow> topicResources) {
            Map<String, ErrorTypeRow> byId = new HashMap<>();
            errorTypes.forEach(e -> byId.put(e.id(), e));
            return new KgV1(descriptors, byId, topicResources, List.of());
        }

        /** Same data, with the prompts of the skill tagged with a topic (exercises.content.topic). */
        public KgV1 withPrompts(List<TopicPrompt> topicPrompts) {
            return new KgV1(descriptors, errorTypes, topicResources, topicPrompts);
        }

        boolean remediable(String errorId) {
            ErrorTypeRow row = errorTypes.get(errorId);
            return row == null || row.remediable();
        }
    }

    /** A Writing/Speaking prompt of a band section, tagged with a KG Topic; {@code attempts} by the learner. */
    public record TopicPrompt(String topicId, UUID exerciseId, String title, Double bandMin, Double bandMax,
                              int attempts) {
    }

    private RecommendationPlanner() {
    }

    // ------------------------------------------------------------------------------------------- repair

    /** Why a Resource is suggested first for an error: NOT_REMEDIABLE, LOOP_GUARD or FIRST_STEP. */
    static String repairTrigger(String errorId, String status, List<SubSkillResourceRow> candidates,
                                Map<UUID, Integer> practicedCounts, KgV1 v1) {
        if (!v1.remediable(errorId)) {
            return "NOT_REMEDIABLE";
        }
        return "WEAK".equals(status) && drillPractice(errorId, candidates, practicedCounts) > 0
                ? "LOOP_GUARD" : "FIRST_STEP";
    }

    /** Graded attempts of the learner on the drills that FIX the error. */
    static int drillPractice(String errorId, List<SubSkillResourceRow> candidates, Map<UUID, Integer> practicedCounts) {
        return candidates.stream()
                .filter(r -> "drill".equals(r.kind()) && r.fixes().contains(errorId))
                .map(r -> PersonalizationAssembler.exerciseIdOf(r.sqlRef()))
                .filter(id -> id != null)
                .distinct()
                .mapToInt(id -> practicedCounts.getOrDefault(id, 0))
                .sum();
    }

    /** Order of kinds for an error, by trigger: a drill first, a lesson after a drill that did not help, a strategy for a habit. */
    public static int repairKindRank(String kind, String trigger) {
        List<String> order = switch (trigger) {
            case "NOT_REMEDIABLE" -> List.of("strategy", "lesson", "drill");
            case "LOOP_GUARD" -> List.of("lesson", "strategy", "drill");
            default -> List.of("drill", "lesson", "strategy");
        };
        int i = order.indexOf(kind);
        return i >= 0 ? i : order.size();
    }

    /** Resources that can repair an error: no topic resource, no stretch task or model answer. */
    static boolean repairCandidate(SubSkillResourceRow row) {
        return row.topics().isEmpty() && REPAIR_KINDS.contains(row.kind());
    }

    // ------------------------------------------------------------------------------------------- plan

    /**
     * @param weaknesses      ranked weaknesses of the skill (their resources already ordered for repair)
     * @param criterionIds    criteria of the skill, in display order
     * @param criterionCurrent current band by criterion (null without data)
     * @param node            names of the KG nodes of the skill
     */
    public static Recommendations plan(String kgSkill, Double targetBand, List<GradedAttempt> attempts,
                                       Map<String, MasteryState> states, List<Weakness> weaknesses,
                                       List<String> criterionIds, Map<String, Double> criterionCurrent,
                                       Map<String, List<String>> subSkillsByCriterion,
                                       Function<String, NodeRef> node, List<SubSkillResourceRow> resources,
                                       Map<UUID, Integer> practicedCounts, KgV1 v1) {
        Set<String> used = new HashSet<>();
        List<Recommendation> repair = repair(weaknesses, resources, practicedCounts, v1, used);
        List<Recommendation> bandUp = bandUp(targetBand, states, criterionIds, criterionCurrent, subSkillsByCriterion,
                node, resources, practicedCounts, v1, used);
        List<Recommendation> topic = topic(kgSkill, targetBand, attempts, criterionCurrent, node, practicedCounts, v1,
                used);
        return Recommendations.builder().repair(repair).bandUp(bandUp).topic(topic).build();
    }

    private static List<Recommendation> repair(List<Weakness> weaknesses, List<SubSkillResourceRow> resources,
                                               Map<UUID, Integer> practicedCounts, KgV1 v1, Set<String> used) {
        List<Recommendation> out = new ArrayList<>();
        for (Weakness w : weaknesses) {
            if (out.size() >= MAX_PER_MODE) {
                break;
            }
            if ("RESOLVED".equals(w.getStatus())) {
                continue;
            }
            PracticeResource chosen = w.getResources().stream()
                    .filter(r -> !used.contains(r.getResourceId()))
                    .findFirst().orElse(null);
            if (chosen == null) {
                continue;
            }
            used.add(chosen.getResourceId());
            String errorId = w.getErrorType().getId();
            List<SubSkillResourceRow> candidates = resources.stream()
                    .filter(r -> r.fixes().contains(errorId) || r.subSkillId().equals(w.getSubSkill().getId()))
                    .toList();
            String trigger = repairTrigger(errorId, w.getStatus(), candidates, practicedCounts, v1);
            String error = name(w.getErrorType());
            String reason = switch (trigger) {
                case "NOT_REMEDIABLE" -> String.format(Locale.ROOT,
                        "Lỗi \"%s\" thường là thói quen hoặc sơ suất, một bài luyện ngắn khó sửa được. "
                                + "Hãy xem mẹo để thay đổi cách làm bài.", error);
                case "LOOP_GUARD" -> String.format(Locale.ROOT,
                        "Bạn đã làm bài luyện cho lỗi \"%s\" %d lần nhưng lỗi vẫn có trong bài gần nhất. "
                                + "Hãy xem lại phần giải thích trước khi luyện tiếp.",
                        error, drillPractice(errorId, candidates, practicedCounts));
                default -> String.format(Locale.ROOT,
                        "Lỗi \"%s\" có trong %d/%d bài gần nhất, ảnh hưởng tới kỹ năng %s (%s).",
                        error, w.getRecentOccurrences(), w.getRecentWindow(), name(w.getSubSkill()),
                        nameEn(w.getCriterion()));
            };
            out.add(Recommendation.builder()
                    .mode("REPAIR")
                    .trigger(trigger)
                    .reasonVi(reason)
                    .path(List.of(w.getErrorType(), w.getSubSkill(), w.getCriterion()))
                    .resource(chosen)
                    .build());
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------- band-up

    private record BandUpCandidate(double priority, double mastery, Recommendation recommendation) {
    }

    /** The band aimed at for a criterion: the next whole band above the current one, within the descriptors. */
    static Integer nextBand(Double current, Double target) {
        if (current == null || current >= MAX_DESCRIPTOR_BAND || (target != null && current >= target)) {
            return null;
        }
        return Math.max(MIN_DESCRIPTOR_BAND, Math.min(MAX_DESCRIPTOR_BAND, (int) Math.floor(current) + 1));
    }

    static int bandUpKindRank(String kind, int nextBand) {
        List<String> order = nextBand >= 7
                ? List.of("stretch", "model", "lesson", "drill", "strategy")
                : List.of("lesson", "drill", "strategy", "stretch", "model");
        int i = order.indexOf(kind);
        return i >= 0 ? i : order.size();
    }

    private static List<Recommendation> bandUp(Double targetBand, Map<String, MasteryState> states,
                                               List<String> criterionIds, Map<String, Double> criterionCurrent,
                                               Map<String, List<String>> subSkillsByCriterion,
                                               Function<String, NodeRef> node, List<SubSkillResourceRow> resources,
                                               Map<UUID, Integer> practicedCounts, KgV1 v1, Set<String> used) {
        Map<String, Map<Integer, BandDescriptorRow>> descriptors = new HashMap<>();
        for (BandDescriptorRow d : v1.descriptors()) {
            descriptors.computeIfAbsent(d.criterionId(), k -> new HashMap<>()).put(d.band(), d);
        }
        List<BandUpCandidate> candidates = new ArrayList<>();
        for (String criterionId : criterionIds) {
            Double current = criterionCurrent.get(criterionId);
            Integer next = nextBand(current, targetBand);
            BandDescriptorRow descriptor = next == null ? null
                    : descriptors.getOrDefault(criterionId, Map.of()).get(next);
            if (descriptor == null) {
                continue;
            }
            List<String> ofCriterion = subSkillsByCriterion.getOrDefault(criterionId, List.of());
            String weakest = descriptor.required().stream()
                    .filter(ofCriterion::contains)
                    .min(Comparator.comparingDouble((String s) -> masteryOr(states, s)).thenComparing(s -> s))
                    .orElse(null);
            if (weakest == null) {
                continue;
            }
            int level = next - 1;
            SubSkillResourceRow chosen = resources.stream()
                    .filter(r -> r.subSkillId().equals(weakest) && r.topics().isEmpty())
                    .filter(r -> !used.contains(r.resourceId()))
                    .sorted(Comparator.comparingInt((SubSkillResourceRow r) -> bandUpKindRank(r.kind(), next))
                            .thenComparingInt(r -> practiced(r, practicedCounts) > 0 ? 1 : 0)
                            .thenComparingInt(r -> bandDistance(r.bands(), level))
                            .thenComparingInt(r -> -lowestBand(r.bands()))
                            .thenComparing(SubSkillResourceRow::resourceId))
                    .findFirst().orElse(null);
            if (chosen == null) {
                continue;
            }
            double mastery = masteryOr(states, weakest);
            MasteryState state = states.get(weakest);
            String masteryText = state != null
                    ? String.format(Locale.ROOT, "mức nắm vững hiện tại %d%%", Math.round(state.mastery() * 100))
                    : "chưa có dữ liệu về kỹ năng này";
            NodeRef criterion = node.apply(criterionId);
            NodeRef subSkill = node.apply(weakest);
            String reason = String.format(Locale.ROOT, "%s của bạn hiện ở band %s. Band %d cần: %s Kỹ năng nên "
                            + "luyện: %s (%s).", nameEn(criterion), formatBand(current), next,
                    descriptor.summaryVi(), name(subSkill), masteryText);
            // Same spirit as the weakness priority: a weak required SubSkill and a large gap rank first
            double gap = (targetBand != null ? targetBand : next) - current;
            double priority = 0.5 * (1 - mastery) + 0.5 * Math.min(Math.max(gap, 0), 2.0) / 2.0;
            candidates.add(new BandUpCandidate(priority, mastery, Recommendation.builder()
                    .mode("BAND_UP")
                    .trigger("BAND_REQUIREMENT")
                    .reasonVi(reason)
                    .path(List.of(criterion,
                            new NodeRef(descriptor.descriptorId(), "Band " + next, "Band " + next), subSkill))
                    .resource(practiceResource(chosen.resourceId(), chosen.nameVi(), chosen.nameEn(), chosen.kind(),
                            chosen.sqlRef(), chosen.bands(), false, practicedCounts))
                    .nextBand(next)
                    .descriptorVi(descriptor.summaryVi())
                    .build()));
            used.add(chosen.resourceId());
        }
        return candidates.stream()
                .sorted(Comparator.comparingDouble(BandUpCandidate::priority).reversed()
                        .thenComparingDouble(BandUpCandidate::mastery))
                .limit(MAX_PER_MODE)
                .map(BandUpCandidate::recommendation)
                .toList();
    }

    // ------------------------------------------------------------------------------------------- topic

    /** A topic is weak on its overall band when it is this much below the mean of the other topics. */
    public static final double TOPIC_BAND_MARGIN = 0.5;
    /** Attempts on a topic before its overall band counts. */
    public static final int TOPIC_MIN_ATTEMPTS = 2;

    private record TopicStats(String topicId, int attempts, Double lexicalBand, Set<String> lexicalErrors,
                              Double overallBand, Double othersBand, boolean bandWeak) {
        double deficit() {
            return bandWeak ? othersBand - overallBand : 0;
        }
    }

    private static List<Recommendation> topic(String kgSkill, Double targetBand, List<GradedAttempt> attempts,
                                              Map<String, Double> criterionCurrent, Function<String, NodeRef> node,
                                              Map<UUID, Integer> practicedCounts, KgV1 v1, Set<String> used) {
        String lexical = "SKILL_S".equals(kgSkill) ? "CRIT_S_LR" : "CRIT_W_LR";
        Map<String, List<GradedAttempt>> byTopic = new LinkedHashMap<>();
        for (GradedAttempt a : attempts) {
            if (a.topicId() != null) {
                byTopic.computeIfAbsent(a.topicId(), k -> new ArrayList<>()).add(a);
            }
        }
        Map<String, List<TopicResourceRow>> topicResources = new HashMap<>();
        Map<String, NodeRef> topicNodes = new HashMap<>();
        for (TopicResourceRow r : v1.topicResources()) {
            topicResources.computeIfAbsent(r.topicId(), k -> new ArrayList<>()).add(r);
            topicNodes.putIfAbsent(r.topicId(), new NodeRef(r.topicId(), r.topicNameVi(), r.topicNameEn()));
        }
        Double overall = criterionCurrent.get(lexical);
        List<TopicStats> weak = new ArrayList<>();
        for (Map.Entry<String, List<GradedAttempt>> e : byTopic.entrySet()) {
            List<Double> bands = e.getValue().stream()
                    .map(a -> a.criterionBands().get(lexical)).filter(b -> b != null).toList();
            Double band = bands.isEmpty() ? null
                    : round2(bands.stream().mapToDouble(d -> d).average().orElseThrow());
            Set<String> lexicalErrors = new LinkedHashSet<>();
            for (GradedAttempt a : e.getValue()) {
                for (String code : a.errorIds()) {
                    ErrorTypeRow row = v1.errorTypes().get(code);
                    if (row != null && "lexis".equals(row.category())) {
                        lexicalErrors.add(code);
                    }
                }
            }
            // Overall band on this topic against the other topics
            Double topicOverall = meanOverall(e.getValue());
            Double othersOverall = meanOverall(attempts.stream()
                    .filter(a -> a.topicId() != null && !a.topicId().equals(e.getKey())).toList());
            boolean bandWeak = e.getValue().size() >= TOPIC_MIN_ATTEMPTS && topicOverall != null
                    && othersOverall != null && topicOverall <= othersOverall - TOPIC_BAND_MARGIN;
            double reference = targetBand != null ? targetBand : overall != null ? overall : Double.MAX_VALUE;
            boolean low = band != null && (targetBand != null ? band < reference : band <= reference);
            if (bandWeak || low || !lexicalErrors.isEmpty()) {
                weak.add(new TopicStats(e.getKey(), e.getValue().size(), band, lexicalErrors, topicOverall,
                        othersOverall, bandWeak));
            }
        }
        // Topics weak on the overall band first (largest gap first), then the lexical ones
        weak.sort(Comparator.comparing((TopicStats t) -> !t.bandWeak())
                .thenComparing(TopicStats::deficit, Comparator.reverseOrder())
                .thenComparingDouble(t -> t.lexicalBand() != null ? t.lexicalBand() : 9.0)
                .thenComparing(t -> -t.lexicalErrors().size())
                .thenComparing(TopicStats::topicId));

        Double learnerBand = meanOverall(attempts.subList(Math.max(0, attempts.size() - 3), attempts.size()));
        List<Recommendation> out = new ArrayList<>();
        for (TopicStats t : weak) {
            if (out.size() >= MAX_PER_MODE) {
                break;
            }
            // The word list first, then the drill once the list has been done
            TopicResourceRow chosen = topicResources.getOrDefault(t.topicId(), List.of()).stream()
                    .filter(r -> ("lesson".equals(r.kind()) || "drill".equals(r.kind())) && !used.contains(r.resourceId()))
                    .sorted(Comparator.comparingInt((TopicResourceRow r) -> practiced(r.sqlRef(), practicedCounts) > 0 ? 1 : 0)
                            .thenComparingInt(r -> "lesson".equals(r.kind()) ? 0 : 1)
                            .thenComparing(TopicResourceRow::resourceId))
                    .findFirst().orElse(null);
            if (chosen == null) {
                continue;
            }
            used.add(chosen.resourceId());
            NodeRef topic = topicNodes.getOrDefault(t.topicId(), new NodeRef(t.topicId(), null, null));
            StringBuilder reason = new StringBuilder();
            if (t.bandWeak()) {
                reason.append(String.format(Locale.ROOT, "%d bài về chủ đề %s có band trung bình %s, thấp hơn các "
                                + "chủ đề khác của bạn (%s)", t.attempts(), name(topic),
                        formatBand(t.overallBand()), formatBand(t.othersBand())));
                if (t.lexicalBand() != null) {
                    reason.append(String.format(Locale.ROOT, ", Lexical Resource trung bình %s",
                            formatBand(t.lexicalBand())));
                }
                reason.append(". Bạn nên luyện thêm chủ đề này");
                if (!t.lexicalErrors().isEmpty()) {
                    reason.append("; lỗi từ vựng: ").append(String.join(", ",
                            t.lexicalErrors().stream().map(id -> name(node.apply(id))).toList()));
                }
            } else {
                reason.append(String.format(Locale.ROOT, "%d bài về chủ đề %s", t.attempts(), name(topic)));
                if (t.lexicalBand() != null) {
                    reason.append(String.format(Locale.ROOT, " có Lexical Resource trung bình %s",
                            formatBand(t.lexicalBand())));
                    if (overall != null && t.lexicalBand() < overall) {
                        reason.append(String.format(Locale.ROOT, ", thấp hơn mức chung của bạn (%s)",
                                formatBand(overall)));
                    }
                }
                if (!t.lexicalErrors().isEmpty()) {
                    reason.append(t.lexicalBand() != null ? "; " : " có ").append("lỗi từ vựng: ")
                            .append(String.join(", ", t.lexicalErrors().stream().map(id -> name(node.apply(id))).toList()));
                }
            }
            reason.append('.');
            out.add(Recommendation.builder()
                    .mode("TOPIC")
                    .trigger(t.bandWeak() ? "TOPIC_BAND" : "TOPIC_LEXIS")
                    .reasonVi(reason.toString())
                    .path(List.of(topic, node.apply(lexical)))
                    .resource(practiceResource(chosen.resourceId(), chosen.nameVi(), chosen.nameEn(), chosen.kind(),
                            chosen.sqlRef(), chosen.bands(), false, practicedCounts))
                    .prompt(promptFor(t.topicId(), learnerBand, v1.prompts()))
                    .build());
        }
        return out;
    }

    /**
     * A prompt of the topic to practise it again: the band section that holds the learner's band first, then the
     * closest one; a prompt not done yet before one done already.
     */
    static PracticePrompt promptFor(String topicId, Double learnerBand, List<TopicPrompt> prompts) {
        double band = learnerBand != null ? Math.round(learnerBand * 2) / 2.0 : 6.0;
        return prompts.stream()
                .filter(p -> topicId.equals(p.topicId()))
                .min(Comparator.comparingDouble((TopicPrompt p) -> bandGap(p, band))
                        .thenComparingInt(TopicPrompt::attempts)
                        .thenComparing(TopicPrompt::title))
                .map(p -> PracticePrompt.builder()
                        .exerciseId(p.exerciseId())
                        .title(p.title())
                        .bandMin(p.bandMin())
                        .bandMax(p.bandMax())
                        .attempts(p.attempts())
                        .build())
                .orElse(null);
    }

    private static double bandGap(TopicPrompt p, double band) {
        if (p.bandMin() == null || p.bandMax() == null) {
            return 9;
        }
        return band < p.bandMin() ? p.bandMin() - band : band > p.bandMax() ? band - p.bandMax() : 0;
    }

    private static Double meanOverall(List<GradedAttempt> attempts) {
        List<Double> bands = attempts.stream().map(GradedAttempt::overallBand).filter(b -> b != null).toList();
        return bands.isEmpty() ? null : round2(bands.stream().mapToDouble(d -> d).average().orElseThrow());
    }

    // ------------------------------------------------------------------------------------------- helpers

    static PracticeResource practiceResource(String id, String nameVi, String nameEn, String kind, String sqlRef,
                                             List<Integer> bands, boolean fixesError, Map<UUID, Integer> practicedCounts) {
        UUID exerciseId = PersonalizationAssembler.exerciseIdOf(sqlRef);
        return PracticeResource.builder()
                .resourceId(id)
                .nameVi(nameVi)
                .nameEn(nameEn)
                .kind(kind)
                .exerciseId(exerciseId)
                .fixesError(fixesError)
                .bands(bands.stream().sorted().toList())
                .practicedCount(exerciseId != null ? practicedCounts.getOrDefault(exerciseId, 0) : 0)
                .build();
    }

    private static int practiced(SubSkillResourceRow r, Map<UUID, Integer> practicedCounts) {
        return practiced(r.sqlRef(), practicedCounts);
    }

    private static int practiced(String sqlRef, Map<UUID, Integer> practicedCounts) {
        UUID id = PersonalizationAssembler.exerciseIdOf(sqlRef);
        return id != null ? practicedCounts.getOrDefault(id, 0) : 0;
    }

    /** At equal band distance, a Resource for higher bands is preferred (a band 6 learner gets the band 5 drill, not
     * the band 4 foundation one). */
    public static int lowestBand(List<Integer> bands) {
        return bands.stream().mapToInt(Integer::intValue).min().orElse(0);
    }

    static int bandDistance(List<Integer> bands, int level) {
        return bands.stream().mapToInt(b -> Math.abs(b - level)).min().orElse(Integer.MAX_VALUE);
    }

    private static double masteryOr(Map<String, MasteryState> states, String subSkillId) {
        MasteryState state = states.get(subSkillId);
        return state != null ? state.mastery() : UNKNOWN_MASTERY;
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

    private static double round2(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
