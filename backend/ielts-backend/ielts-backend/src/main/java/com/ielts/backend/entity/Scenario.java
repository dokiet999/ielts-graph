package com.ielts.backend.entity;

import com.ielts.backend.enums.DifficultyLevel;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
@Table(name = "scenarios")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Scenario {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private Users createdBy;

    @NotBlank
    @Size(max = 255)
    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @NotBlank
    @Size(max = 120)
    @Column(name = "topic", nullable = false, length = 120)
    private String topic;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty_level", nullable = false, length = 40)
    @Builder.Default
    private DifficultyLevel difficultyLevel = DifficultyLevel.INTERMEDIATE;

    @NotNull
    @Column(name = "target_band", nullable = false, precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal targetBand = new BigDecimal("6.5");

    @NotBlank
    @Column(name = "context", nullable = false, columnDefinition = "TEXT")
    private String context;

    @NotBlank
    @Size(max = 255)
    @Column(name = "ai_persona", nullable = false, length = 255)
    private String aiPersona;

    @NotBlank
    @Column(name = "ai_opening_line", nullable = false, columnDefinition = "TEXT")
    private String aiOpeningLine;

    @NotBlank
    @Size(max = 255)
    @Column(name = "user_role", nullable = false, length = 255)
    private String userRole;

    @NotBlank
    @Column(name = "system_prompt", nullable = false, columnDefinition = "TEXT")
    private String systemPrompt;

    @Size(max = 10)
    @Column(name = "default_accent", nullable = false, length = 10)
    @Builder.Default
    private String defaultAccent = "US";

    @Size(max = 10)
    @Column(name = "default_gender", nullable = false, length = 10)
    @Builder.Default
    private String defaultGender = "FEMALE";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "target_subskills", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<String> targetSubskills = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "suggested_vocab", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<Map<String, Object>> suggestedVocab = new ArrayList<>();

    @NotNull
    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @NotNull
    @Column(name = "ordering", nullable = false)
    @Builder.Default
    private Integer ordering = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
