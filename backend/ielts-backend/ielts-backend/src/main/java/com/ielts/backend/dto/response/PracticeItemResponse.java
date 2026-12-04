package com.ielts.backend.dto.response;

import com.ielts.backend.dto.response.KgRecommendationResponse.NodeRef;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** One row of the "My practice" tab. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PracticeItemResponse {

    private UUID id;
    private String resourceId;
    private UUID exerciseId;
    /** SKILL_W or SKILL_S. */
    private String skill;
    /** REPAIR, BAND_UP or TOPIC. */
    private String mode;
    /** KG kind: lesson, drill, strategy, stretch or model. */
    private String kind;
    private String nameVi;
    private String nameEn;
    /** REPAIR: the error, SubSkill and criterion of the KG path; null otherwise. */
    private NodeRef errorType;
    private NodeRef subSkill;
    private NodeRef criterion;
    private String reasonVi;
    /** SUBMISSION, PERSONALIZATION or CHAT. */
    private String source;
    private UUID sourceRef;
    /** SUGGESTED, DONE or DISMISSED. */
    private String status;
    private int attemptCount;
    private UUID lastSubmissionId;
    /** Score of the last graded attempt, 0-100. */
    private BigDecimal lastPercentage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime completedAt;
}
