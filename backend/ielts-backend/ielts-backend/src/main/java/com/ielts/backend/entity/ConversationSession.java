package com.ielts.backend.entity;

import com.ielts.backend.enums.ConversationMode;
import com.ielts.backend.enums.ConversationSessionStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "conversation_sessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversationSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private Users user;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, length = 20)
    private ConversationMode mode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scenario_id")
    private Scenario scenario;

    @Column(name = "topic", length = 255)
    private String topic;

    @Column(name = "difficulty_level", length = 40)
    private String difficultyLevel;

    @Column(name = "voice_accent", nullable = false, length = 10)
    @Builder.Default
    private String voiceAccent = "US";

    @Column(name = "voice_gender", nullable = false, length = 10)
    @Builder.Default
    private String voiceGender = "FEMALE";

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private ConversationSessionStatus status = ConversationSessionStatus.ACTIVE;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "completed_task_ids", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<String> completedTaskIds = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "injected_flashcards", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<Map<String, Object>> injectedFlashcards = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "matched_flashcard_ids", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<String> matchedFlashcardIds = new ArrayList<>();

    @Column(name = "overall_band", precision = 3, scale = 1)
    private BigDecimal overallBand;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "acoustic_summary", columnDefinition = "jsonb")
    private Map<String, Object> acousticSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "structured_feedback", columnDefinition = "jsonb")
    private Map<String, Object> structuredFeedback;

    @Column(name = "profile_applied_at")
    private LocalDateTime profileAppliedAt;

    @NotNull
    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private LocalDateTime startedAt = LocalDateTime.now();

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
