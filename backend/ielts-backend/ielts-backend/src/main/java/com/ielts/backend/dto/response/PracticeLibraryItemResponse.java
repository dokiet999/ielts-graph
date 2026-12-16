package com.ielts.backend.dto.response;

import com.ielts.backend.dto.response.KgRecommendationResponse.NodeRef;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/** One exercise of the practice library: every KG Resource the learner can open, with what it trains. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PracticeLibraryItemResponse {

    private String resourceId;
    private UUID exerciseId;
    private String nameVi;
    private String nameEn;
    /** lesson, drill, strategy, stretch or model. */
    private String kind;
    /**
     * Skills it helps (SKILL_W, SKILL_S, SKILL_R): its own skill, the skills of the criteria of the SubSkills it
     * trains and of the question types it targets; both Writing and Speaking for a topic word list.
     */
    private List<String> skills;
    private List<NodeRef> subSkills;
    private List<CriterionRef> criteria;
    private List<Integer> bands;
    private List<NodeRef> topics;
    /** Errors it FIXES. */
    private List<NodeRef> fixes;
    /** Graded attempts of the learner on the exercise. */
    private int practicedCount;
    /** The item of the "My practice" list when it is suggested to the learner (not hidden), else null. */
    private UUID practiceItemId;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CriterionRef {
        private String id;
        private String nameVi;
        private String nameEn;
        private String skill;
    }
}
