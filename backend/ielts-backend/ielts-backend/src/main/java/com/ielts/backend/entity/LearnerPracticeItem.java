package com.ielts.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * One practice exercise suggested to a learner ("My practice" tab, V28). Names and the KG path are a copy taken
 * when the row is written.
 */
@Entity
@Table(name = "learner_practice_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearnerPracticeItem {

    public static final String MODE_REPAIR = "REPAIR";
    public static final String MODE_BAND_UP = "BAND_UP";
    public static final String MODE_TOPIC = "TOPIC";

    public static final String SOURCE_SUBMISSION = "SUBMISSION";
    public static final String SOURCE_PERSONALIZATION = "PERSONALIZATION";
    public static final String SOURCE_CHAT = "CHAT";

    public static final String STATUS_SUGGESTED = "SUGGESTED";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_DISMISSED = "DISMISSED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "resource_id", nullable = false, length = 64)
    private String resourceId;

    @Column(name = "exercise_id", nullable = false)
    private UUID exerciseId;

    @Column(name = "skill", nullable = false, length = 8)
    private String skill;

    @Column(name = "mode", nullable = false, length = 16)
    private String mode;

    @Column(name = "kind", length = 16)
    private String kind;

    @Column(name = "name_vi")
    private String nameVi;

    @Column(name = "name_en")
    private String nameEn;

    @Column(name = "error_type", length = 64)
    private String errorType;

    @Column(name = "error_name_vi")
    private String errorNameVi;

    @Column(name = "error_name_en")
    private String errorNameEn;

    @Column(name = "sub_skill_id", length = 64)
    private String subSkillId;

    @Column(name = "sub_skill_name_vi")
    private String subSkillNameVi;

    @Column(name = "criterion_id", length = 64)
    private String criterionId;

    @Column(name = "criterion_name_en")
    private String criterionNameEn;

    @Column(name = "reason_vi", length = 500)
    private String reasonVi;

    @Column(name = "source", nullable = false, length = 16)
    private String source;

    @Column(name = "source_ref")
    private UUID sourceRef;

    @Column(name = "status", nullable = false, length = 16)
    @Builder.Default
    private String status = STATUS_SUGGESTED;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 0;

    @Column(name = "last_submission_id")
    private UUID lastSubmissionId;

    @Column(name = "last_percentage", precision = 5, scale = 2)
    private BigDecimal lastPercentage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
