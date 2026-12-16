package com.ielts.backend.service.chat;

import com.ielts.backend.config.ChatConfig;
import com.ielts.backend.dto.response.DiagnosisResponse;
import com.ielts.backend.dto.response.KgRecommendationResponse;
import com.ielts.backend.dto.response.KgRecommendationResponse.RecommendationItem;
import com.ielts.backend.dto.response.PersonalizationResponse;
import com.ielts.backend.dto.response.PersonalizationResponse.NodeRef;
import com.ielts.backend.dto.response.PersonalizationResponse.PracticeResource;
import com.ielts.backend.entity.ChatConversation;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.exception.customException.KgUnavailableException;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.KgRecommendationService;
import com.ielts.backend.service.PersonalizationService;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.ResourceRow;
import com.ielts.backend.service.kg.KgVectorClient;
import com.ielts.backend.service.kg.KgVectorClient.ChunkHit;
import com.ielts.backend.service.llm.EmbeddingClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * GraphRAG retrieval of one chatbot question:
 * <ol>
 *   <li>the learner data of the intent, computed by the existing services (no LLM): the diagnosis of the attempt
 *       ({@link PersonalizationService#getDiagnosis}) or the ranked weaknesses ({@link
 *       PersonalizationService#getPersonalization});</li>
 *   <li>a vector search of the knowledge base with the question;</li>
 *   <li>the graph expansion: the chunks linked to the learner's errors and the SubSkills they affect
 *       ({@code ErrorType -AFFECTS-> SubSkill <-DESCRIBES- Chunk}) and to the band aimed at (BandDescriptor,
 *       rubric), scored against the question with a small bonus;</li>
 *   <li>the practice the answer may suggest: the Resources of the learner data and of the chunks found.</li>
 * </ol>
 * A Knowledge Graph that is down leaves the learner's own grades: the answer then says it found no material.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContextRetriever {

    private static final Set<String> PASSAGE_SOURCES = Set.of("LESSON", "TOPIC_LESSON", "MODEL_ANSWER");
    private static final int MAX_WEAKNESSES = 3;
    private static final int MAX_RECOMMENDATIONS = 2;
    private static final int MAX_RESOURCES = 8;

    private final ChatConfig config;
    private final EmbeddingClient embeddingClient;
    private final KgVectorClient vectorClient;
    private final KgGraphClient kgGraphClient;
    private final PersonalizationService personalizationService;
    private final KgRecommendationService kgRecommendationService;
    private final UserSubmissionRepository userSubmissionRepository;

    /** A chunk given to the answer model. */
    public record ContextChunk(String id, String title, String text, String sourceType, String sourceId,
                               double score, boolean fromGraph) {}

    /** A practice exercise the answer may suggest. */
    public record CandidateResource(String resourceId, String nameVi, String nameEn, String kind, UUID exerciseId,
                                    String errorType, String errorName) {}

    /**
     * @param skill        SKILL_W or SKILL_S when the question is about one skill, else null
     * @param learnerData  compact facts about the learner for the prompt (empty for a knowledge question)
     * @param kgAvailable  false when the graph could not be read (the answer has no knowledge chunks)
     */
    public record ChatContext(String intent, String skill, Map<String, Object> learnerData,
                              List<ContextChunk> chunks, Map<String, CandidateResource> resources,
                              boolean kgAvailable) {}

    /** Collected while reading the learner data: the starting points of the graph expansion. */
    private static final class Seeds {
        final Set<String> errors = new LinkedHashSet<>();
        final Set<String> chunkIds = new LinkedHashSet<>();
        final Map<String, CandidateResource> resources = new LinkedHashMap<>();
        String skill;
    }

    public ChatContext retrieve(String username, ChatConversation conversation, String intent, String question) {
        Seeds seeds = new Seeds();
        boolean kgAvailable = true;
        Map<String, Object> learnerData = new LinkedHashMap<>();
        try {
            if (IntentRouter.MY_SUBMISSION.equals(intent) && conversation.getContextId() != null) {
                learnerData = submissionData(username, conversation.getContextId(), seeds);
            } else if (IntentRouter.WHAT_TO_PRACTICE.equals(intent)) {
                learnerData = practiceData(username, seeds);
            }
        } catch (KgUnavailableException e) {
            kgAvailable = false;
            log.warn("Chat: knowledge graph unavailable for the learner data ({})", e.getMessage());
            if (IntentRouter.MY_SUBMISSION.equals(intent) && conversation.getContextId() != null) {
                learnerData = rawSubmissionData(username, conversation.getContextId(), seeds);
            }
        }

        List<ContextChunk> chunks = List.of();
        if (kgAvailable) {
            float[] vector = embeddingClient.embedQuery(question);
            try {
                chunks = search(vector, seeds);
                addPassageResources(chunks, seeds);
            } catch (KgUnavailableException e) {
                kgAvailable = false;
                log.warn("Chat: knowledge graph unavailable for the search ({})", e.getMessage());
            }
        }
        Map<String, CandidateResource> resources = new LinkedHashMap<>();
        seeds.resources.values().stream().limit(MAX_RESOURCES).forEach(r -> resources.put(r.resourceId(), r));
        return new ChatContext(intent, seeds.skill, learnerData, chunks, resources, kgAvailable);
    }

    /** Vector hits above the threshold, plus the chunks reached through the learner's errors in the graph. */
    List<ContextChunk> search(float[] vector, Seeds seeds) {
        Map<String, ContextChunk> merged = new LinkedHashMap<>();
        for (ChunkHit hit : vectorClient.search(vector, config.getTopK())) {
            if (hit.score() >= config.getMinScore()) {
                merged.put(hit.id(), chunk(hit, hit.score(), false));
            }
        }
        if (!seeds.errors.isEmpty() || !seeds.chunkIds.isEmpty()) {
            Set<String> nodeIds = new LinkedHashSet<>(seeds.errors);
            if (seeds.skill != null && !seeds.errors.isEmpty()) {
                nodeIds.addAll(kgGraphClient.findAffectedSubSkills(seeds.skill, List.copyOf(seeds.errors)));
            }
            for (ChunkHit hit : vectorClient.searchLinked(vector, nodeIds, seeds.chunkIds, config.getTopK())) {
                double score = Math.min(1.0, hit.score() + config.getGraphBonus());
                ContextChunk existing = merged.get(hit.id());
                if (existing == null || existing.score() < score) {
                    merged.put(hit.id(), chunk(hit, score, true));
                }
            }
        }
        return merged.values().stream()
                .sorted(Comparator.comparingDouble(ContextChunk::score).reversed())
                .limit(config.getContextChunks())
                .toList();
    }

    private static ContextChunk chunk(ChunkHit hit, double score, boolean fromGraph) {
        return new ContextChunk(hit.id(), hit.title(), hit.text(), hit.sourceType(), hit.sourceId(), score,
                fromGraph);
    }

    /** A lesson or model answer in the context can be suggested as practice too. */
    private void addPassageResources(List<ContextChunk> chunks, Seeds seeds) {
        for (ContextChunk c : chunks) {
            if (!PASSAGE_SOURCES.contains(c.sourceType()) || seeds.resources.containsKey(c.sourceId())) {
                continue;
            }
            ResourceRow r = kgGraphClient.findResource(c.sourceId());
            UUID exerciseId = r == null ? null : exerciseIdOf(r.sqlRef());
            if (exerciseId != null) {
                seeds.resources.put(r.id(), new CandidateResource(r.id(), r.nameVi(), r.nameEn(), r.kind(),
                        exerciseId, null, null));
            }
        }
    }

    // ------------------------------------------------------------------ learner data

    private Map<String, Object> submissionData(String username, UUID submissionId, Seeds seeds) {
        DiagnosisResponse d = personalizationService.getDiagnosis(username, submissionId);
        if (d == null) {
            return rawSubmissionData(username, submissionId, seeds);
        }
        seeds.skill = d.getKgSkill();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("about", "the graded attempt the learner is asking about");
        data.put("skill", d.getSkill());
        data.put("overallBand", d.getOverallBand());
        data.put("targetBand", d.getTargetBand());
        data.put("aimBand", d.getAimBand());
        data.put("headline", d.getHeadlineVi());
        if (d.getPlan() != null) {
            data.put("raisePlan", d.getPlan().stream()
                    .map(s -> name(s.getCriterion()) + ": " + s.getFromBand() + " -> " + s.getToBand())
                    .toList());
        }
        List<Map<String, Object>> bottlenecks = new ArrayList<>();
        for (DiagnosisResponse.Bottleneck b : d.getBottlenecks() == null
                ? List.<DiagnosisResponse.Bottleneck>of() : d.getBottlenecks()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("criterion", name(b.getCriterion()));
            m.put("band", b.getBand());
            m.put("nextBand", b.getNextBand());
            m.put("cause", b.getCauseVi());
            m.put("nextBandNeeds", b.getDescriptorVi());
            if (b.getErrors() != null && !b.getErrors().isEmpty()) {
                m.put("errors", b.getErrors().stream().map(e -> {
                    Map<String, Object> err = new LinkedHashMap<>();
                    err.put("error", name(e.getErrorType()));
                    err.put("errorId", e.getErrorType() != null ? e.getErrorType().getId() : null);
                    err.put("count", e.getCount());
                    err.put("quote", e.getQuote());
                    err.put("suggestion", e.getSuggestion());
                    err.put("recurring", e.isRecurring());
                    return err;
                }).toList());
                b.getErrors().forEach(e -> {
                    if (e.getErrorType() != null) {
                        seeds.errors.add(e.getErrorType().getId());
                    }
                });
            }
            if (b.getDescriptorId() != null) {
                seeds.chunkIds.add("band:" + b.getDescriptorId());
            }
            if (b.getCriterion() != null) {
                seeds.chunkIds.add("rubric:" + b.getCriterion().getId() + ":" + b.getNextBand());
            }
            bottlenecks.add(m);
        }
        data.put("bottlenecks", bottlenecks);
        if (d.getActions() != null) {
            data.put("nextActions", d.getActions().stream()
                    .map(a -> a.getTitleVi() + (a.getDetailVi() != null ? ": " + a.getDetailVi() : ""))
                    .toList());
            for (DiagnosisResponse.Action a : d.getActions()) {
                addResource(seeds, a.getResource(), null);
            }
        }
        // The practice of the result page (same loop guard), for the errors of the attempt
        if (seeds.skill != null && !seeds.errors.isEmpty()) {
            String band = d.getOverallBand() != null ? String.valueOf((int) Math.floor(d.getOverallBand())) : null;
            try {
                KgRecommendationResponse recs = kgRecommendationService.getRecommendations(seeds.skill,
                        String.join(",", seeds.errors), band, null, username);
                for (RecommendationItem item : recs.getRecommendations() == null
                        ? List.<RecommendationItem>of() : recs.getRecommendations()) {
                    UUID exerciseId = exerciseIdOf(item.getSqlRef());
                    if (exerciseId != null && !seeds.resources.containsKey(item.getResourceId())) {
                        var err = item.getPath() != null ? item.getPath().getErrorType() : null;
                        seeds.resources.put(item.getResourceId(), new CandidateResource(item.getResourceId(),
                                item.getNameVi(), item.getNameEn(), item.getKind(), exerciseId,
                                err != null ? err.getId() : null,
                                err != null ? (err.getNameVi() != null ? err.getNameVi() : err.getNameEn()) : null));
                    }
                }
            } catch (RuntimeException e) {
                if (e instanceof KgUnavailableException kg) {
                    throw kg;
                }
                log.warn("Chat: no recommendations for submission {} ({})", submissionId, e.getMessage());
            }
        }
        return data;
    }

    /** Without the graph: the bands and evidence stored with the attempt. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> rawSubmissionData(String username, UUID submissionId, Seeds seeds) {
        Map<String, Object> data = new LinkedHashMap<>();
        UserSubmission s = userSubmissionRepository.findByIdWithExerciseAndUser(submissionId).orElse(null);
        if (s == null || s.getUser() == null || !username.equalsIgnoreCase(s.getUser().getUsername())) {
            return data;
        }
        if (s.getExercise() != null) {
            seeds.skill = s.getExercise().getSkillType() == SkillType.SPEAKING ? "SKILL_S" : "SKILL_W";
            data.put("skill", s.getExercise().getSkillType().name());
        }
        data.put("about", "the graded attempt the learner is asking about (no diagnosis available)");
        data.put("overallBand", s.getAiScore());
        Map<String, Object> feedback = s.getAiStructuredFeedback();
        if (feedback != null && feedback.get("criteria") instanceof Map<?, ?> criteria) {
            Map<String, Object> bands = new LinkedHashMap<>();
            criteria.forEach((id, body) -> {
                if (body instanceof Map<?, ?> m) {
                    Map<String, Object> c = new LinkedHashMap<>();
                    c.put("band", m.get("band"));
                    c.put("comment", m.get("comment"));
                    c.put("evidence", m.get("evidence"));
                    bands.put(String.valueOf(id), c);
                }
            });
            data.put("criteria", bands);
        }
        return data;
    }

    private Map<String, Object> practiceData(String username, Seeds seeds) {
        PersonalizationResponse p = personalizationService.getPersonalization(username);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("about", "the learner's profile across their graded Writing and Speaking attempts");
        List<Map<String, Object>> skills = new ArrayList<>();
        for (PersonalizationResponse.SkillProfile profile : p.getSkills() == null
                ? List.<PersonalizationResponse.SkillProfile>of() : p.getSkills()) {
            if (profile.getAttemptCount() == 0) {
                continue;
            }
            if (seeds.skill == null) {
                seeds.skill = profile.getKgSkill();
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("skill", profile.getSkill());
            m.put("currentBand", profile.getCurrentBand());
            m.put("targetBand", profile.getTargetBand());
            m.put("gradedAttempts", profile.getAttemptCount());
            List<Map<String, Object>> weaknesses = new ArrayList<>();
            for (PersonalizationResponse.Weakness w : profile.getWeaknesses() == null
                    ? List.<PersonalizationResponse.Weakness>of() : profile.getWeaknesses()) {
                if ("RESOLVED".equals(w.getStatus()) || weaknesses.size() >= MAX_WEAKNESSES) {
                    continue;
                }
                Map<String, Object> wm = new LinkedHashMap<>();
                wm.put("error", name(w.getErrorType()));
                wm.put("subSkill", name(w.getSubSkill()));
                wm.put("criterion", name(w.getCriterion()));
                wm.put("status", w.getStatus());
                wm.put("occurrences", w.getOccurrences());
                wm.put("mastery", w.getMastery());
                if (w.getPrerequisite() != null) {
                    wm.put("strengthenFirst", name(w.getPrerequisite()));
                }
                weaknesses.add(wm);
                if (w.getErrorType() != null) {
                    seeds.errors.add(w.getErrorType().getId());
                }
                if (w.getResources() != null) {
                    w.getResources().stream().filter(PracticeResource::isFixesError).findFirst()
                            .ifPresent(r -> addResource(seeds, r, w.getErrorType()));
                }
            }
            m.put("weaknesses", weaknesses);
            if (profile.getRecommendations() != null) {
                List<String> bandUp = new ArrayList<>();
                for (PersonalizationResponse.Recommendation rec : first(profile.getRecommendations().getBandUp())) {
                    bandUp.add(rec.getReasonVi());
                    addResource(seeds, rec.getResource(), null);
                }
                if (!bandUp.isEmpty()) {
                    m.put("toReachTheNextBand", bandUp);
                }
            }
            skills.add(m);
        }
        data.put("skills", skills);
        return data;
    }

    private static List<PersonalizationResponse.Recommendation> first(
            List<PersonalizationResponse.Recommendation> list) {
        return list == null ? List.of() : list.stream().limit(MAX_RECOMMENDATIONS).toList();
    }

    private static void addResource(Seeds seeds, PracticeResource r, NodeRef error) {
        if (r == null || r.getExerciseId() == null || seeds.resources.containsKey(r.getResourceId())) {
            return;
        }
        seeds.resources.put(r.getResourceId(), new CandidateResource(r.getResourceId(), r.getNameVi(),
                r.getNameEn(), r.getKind(), r.getExerciseId(), error != null ? error.getId() : null,
                error != null ? name(error) : null));
    }

    private static String name(NodeRef ref) {
        if (ref == null) {
            return null;
        }
        return ref.getNameVi() != null ? ref.getNameVi() : ref.getNameEn() != null ? ref.getNameEn() : ref.getId();
    }

    static UUID exerciseIdOf(String sqlRef) {
        if (sqlRef == null || !sqlRef.startsWith("exercises:")) {
            return null;
        }
        try {
            return UUID.fromString(sqlRef.substring("exercises:".length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
