package com.ielts.backend.entity;

import com.ielts.backend.enums.ConversationSpeaker;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "conversation_turns")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversationTurn {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private ConversationSession session;

    @NotNull
    @Column(name = "turn_index", nullable = false)
    private Integer turnIndex;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "speaker", nullable = false, length = 10)
    private ConversationSpeaker speaker;

    @NotNull
    @Column(name = "transcript", nullable = false, columnDefinition = "TEXT")
    private String transcript;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pronunciation_scores", columnDefinition = "jsonb")
    private Map<String, Object> pronunciationScores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "acoustic_details", columnDefinition = "jsonb")
    private Map<String, Object> acousticDetails;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "grammar_feedback", columnDefinition = "jsonb")
    private Map<String, Object> grammarFeedback;

    @Column(name = "first_audio_latency_ms")
    private Integer firstAudioLatencyMs;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
