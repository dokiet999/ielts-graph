package com.ielts.backend.dto.response;

import com.ielts.backend.dto.response.PersonalizationResponse.NodeRef;
import com.ielts.backend.dto.response.PersonalizationResponse.PracticeResource;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * Why one graded Writing or Speaking attempt is not at the band aimed at: the criteria that hold the overall band
 * back, what the next band of each requires (KG BandDescriptor), whether errors or a lack of range keep it there,
 * and one or two next actions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosisResponse {

    private UUID submissionId;
    /** WRITING or SPEAKING. */
    private String skill;
    private String kgSkill;
    private Double overallBand;
    private Double targetBand;
    /** The band aimed at: the target when the attempt is below it, otherwise the next band. Null at band 9. */
    private Double aimBand;
    /** BELOW_TARGET, TARGET_REACHED, NO_TARGET or TOP_BAND (nothing left to diagnose). */
    private String status;
    /** One sentence for the learner (Vietnamese). */
    private String headlineVi;
    /** Smallest set of criterion raises that brings the overall band to {@link #aimBand}, lowest criteria first. */
    private List<RaiseStep> plan;
    /** Overall band after the raises of the plan. */
    private Double projectedBand;
    /** The criteria of the plan, in plan order. */
    private List<Bottleneck> bottlenecks;
    /** At most two things to do next, from the first bottlenecks. */
    private List<Action> actions;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RaiseStep {
        private NodeRef criterion;
        private int fromBand;
        private int toBand;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Bottleneck {
        private NodeRef criterion;
        private int band;
        /** The next band of this criterion, whose descriptor is shown (5-8). */
        private int nextBand;
        private String descriptorId;
        private String descriptorVi;
        /**
         * ERRORS: at least two errors in this criterion, or an error already in a previous attempt, so fixing them
         * comes first. RANGE: few or no errors, the band is held by what the next band requires (range, development).
         */
        private String cause;
        private String causeVi;
        private List<ErrorEvidence> errors;
        /** SubSkills of this criterion that the next band REQUIRES, weakest first. */
        private List<SubSkillNeed> requiredSubSkills;
        /** True for a Pronunciation band estimated without pronunciation scores. */
        private boolean indirect;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ErrorEvidence {
        private NodeRef errorType;
        /** Quotes with this error in the attempt. */
        private int count;
        /** First quote and the grader's suggestion for it. */
        private String quote;
        private String suggestion;
        /** Also in at least one of the previous attempts (at most 3) of the skill. */
        private boolean recurring;
        /** KG v1: false for a slip or a habit that a short drill does not fix. */
        private boolean remediable;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubSkillNeed {
        private NodeRef subSkill;
        /** Null before any evidence. */
        private Double mastery;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Action {
        /** FIX_ERROR or BUILD_RANGE. */
        private String type;
        private NodeRef criterion;
        private String titleVi;
        private String detailVi;
        /** A KG Resource for this action; null when none fits. */
        private PracticeResource resource;
    }
}
