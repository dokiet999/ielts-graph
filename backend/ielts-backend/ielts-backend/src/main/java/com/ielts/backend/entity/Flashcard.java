package com.ielts.backend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "flashcards")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Flashcard {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deck_id", nullable = false)
    private FlashcardDeck deck;

    @NotBlank
    @Size(max = 255)
    @Column(name = "term", nullable = false, length = 255)
    private String term;

    @Size(max = 100)
    @Column(name = "phonetic", length = 100)
    private String phonetic;

    @Size(max = 50)
    @Column(name = "part_of_speech", length = 50)
    private String partOfSpeech;

    @NotBlank
    @Column(name = "definition_vi", nullable = false, columnDefinition = "TEXT")
    private String definitionVi;

    @Column(name = "definition_en", columnDefinition = "TEXT")
    private String definitionEn;

    @Column(name = "example_sentence", columnDefinition = "TEXT")
    private String exampleSentence;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "collocations", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<String> collocations = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "synonyms", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private List<String> synonyms = new ArrayList<>();

    @Size(max = 20)
    @Column(name = "band_level", length = 20)
    private String bandLevel;

    @Size(max = 512)
    @Column(name = "audio_url", length = 512)
    private String audioUrl;

    @NotNull
    @PositiveOrZero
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

