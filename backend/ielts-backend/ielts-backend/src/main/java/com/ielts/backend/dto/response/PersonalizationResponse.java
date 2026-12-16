package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The personalization tab: for each AI-graded skill, the learner's bands against their target, the mastery of each
 * SubSkill, and the recurring errors ranked with the Knowledge Graph (error -> SubSkill -> Criterion).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PersonalizationResponse {

    private List<SkillProfile> skills;
    /** Overall target and the target of each of the four skills, with a suggested split of the overall target. */
    private Targets targets;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Targets {
        /** Null when the learner has not set an overall target. */
        private Double overallTarget;
        /** IELTS overall band from the current band of the four skills; null unless all four are known. */
        private Double currentOverall;
        /** READING, LISTENING, WRITING, SPEAKING. */
        private List<SkillTarget> skills;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SkillTarget {
        private String skill;
        /** Mean band of the last graded attempts (at most 3); null without data. */
        private Double currentBand;
        /** Target set by the learner; null when not set. */
        private Double targetBand;
        /** Target that reaches the overall target with the least effort; null without an overall target. */
        private Double suggestedBand;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SkillProfile {
        /** WRITING or SPEAKING. */
        private String skill;
        /** Matching KG Skill id: SKILL_W or SKILL_S. */
        private String kgSkill;
        private Double targetBand;
        /** Mean overall band of the last graded attempts (at most 3); null without attempts. */
        private Double currentBand;
        private int attemptCount;
        /** Overall band of every graded attempt, oldest first. */
        private List<BandPoint> bandHistory;
        private List<CriterionProfile> criteria;
        /** Errors seen in the attempts, most urgent first; resolved errors come last. */
        private List<Weakness> weaknesses;
        /** Criteria whose current band is below the target. */
        private List<CriterionGap> gaps;
        /** KG v1: practice suggestions in three modes (error repair, band-up, topic), each with its reason. */
        private Recommendations recommendations;
        /** Why the latest graded attempt is not at the band aimed at; null without a graded attempt. */
        private DiagnosisResponse latestDiagnosis;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BandPoint {
        private UUID submissionId;
        private LocalDateTime gradedAt;
        private Double band;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CriterionProfile {
        private NodeRef criterion;
        /** Mean band of this criterion over the last graded attempts (at most 3); null without data. */
        private Double currentBand;
        /** targetBand - currentBand; null without a target or a current band. */
        private Double gap;
        private List<BandPoint> history;
        private List<SubSkillProfile> subSkills;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubSkillProfile {
        private NodeRef subSkill;
        /** Estimated mastery in [0, 1] (docs/learner-profile-rules.md); null before any evidence. */
        private Double mastery;
        private Double evidence;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Weakness {
        private NodeRef errorType;
        private NodeRef subSkill;
        private NodeRef criterion;
        /** WEAK (in the latest attempt), IMPROVING (gone from the latest attempt) or RESOLVED (gone from the last 3). */
        private String status;
        /** Number of attempts that had this error. */
        private int occurrences;
        /** Attempts with this error among the last {@code recentWindow} attempts. */
        private int recentOccurrences;
        private int recentWindow;
        /** Attempts in a row without this error since it was last seen. */
        private int cleanStreak;
        private LocalDateTime lastSeenAt;
        private Double mastery;
        private Double criterionBand;
        private Double targetBand;
        /** Ranking score in [0, 1]: weak mastery, recurring error and a large gap to the target rank higher. */
        private Double priority;
        /** A weak prerequisite of the SubSkill (PREREQUISITE_OF), to strengthen first; null if none. */
        private NodeRef prerequisite;
        private Double prerequisiteMastery;
        private List<PracticeResource> resources;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PracticeResource {
        private String resourceId;
        private String nameVi;
        private String nameEn;
        /** Exercise to open in the runner (from sql_ref exercises:&lt;uuid&gt;). */
        private UUID exerciseId;
        /** KG v1 kind: lesson, drill, strategy, stretch, model. */
        private String kind;
        /** True when the Resource FIXES this error, false when it only PRACTICES the SubSkill. */
        private boolean fixesError;
        private List<Integer> bands;
        /** Graded attempts of the learner on this exercise. */
        private int practicedCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CriterionGap {
        private NodeRef criterion;
        private Double currentBand;
        private Double targetBand;
        private Double gap;
        /** Errors of this criterion that are WEAK or IMPROVING; 0 means the band is held back by range, not errors. */
        private int activeErrorCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NodeRef {
        private String id;
        private String nameVi;
        private String nameEn;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Recommendations {
        /** Active errors, with a lesson after a drill that did not help and a strategy for non-remediable errors. */
        private List<Recommendation> repair;
        /** Criteria below the next band: SubSkills that the next band REQUIRES (BandDescriptor), even without errors. */
        private List<Recommendation> bandUp;
        /** Topics where the Lexical Resource band is low or lexical errors recur. */
        private List<Recommendation> topic;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Recommendation {
        /** REPAIR, BAND_UP or TOPIC. */
        private String mode;
        /**
         * Why this Resource: FIRST_STEP (a drill for an active error), LOOP_GUARD (the drill was done but the error is
         * still in the latest attempt, so a lesson comes first), NOT_REMEDIABLE (a strategy for a habit or slip),
         * BAND_REQUIREMENT (the next band needs a weak SubSkill), TOPIC_LEXIS (low Lexical Resource on a topic),
         * TOPIC_BAND (the overall band on a topic is clearly below the other topics).
         */
        private String trigger;
        /** The reason shown to the learner (Vietnamese), built from the graph path. */
        private String reasonVi;
        /** Graph path of the reason, e.g. ErrorType -> SubSkill -> Criterion or Criterion -> BandDescriptor -> SubSkill. */
        private List<NodeRef> path;
        private PracticeResource resource;
        /** BAND_UP: the band aimed at and what it requires (paraphrase of the IELTS descriptor). */
        private Integer nextBand;
        private String descriptorVi;
        /** TOPIC: a prompt of the same topic at the learner's band, to practise the topic again; may be null. */
        private PracticePrompt prompt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PracticePrompt {
        private UUID exerciseId;
        private String title;
        /** Band range of the section the prompt is in. */
        private Double bandMin;
        private Double bandMax;
        /** Graded attempts of the learner on this prompt. */
        private int attempts;
    }
}
