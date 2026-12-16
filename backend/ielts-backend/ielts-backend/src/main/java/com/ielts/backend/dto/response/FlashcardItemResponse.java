package com.ielts.backend.dto.response;

import com.ielts.backend.enums.FlashcardMasteryStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlashcardItemResponse {
    private UUID id;
    private UUID deckId;
    private String term;
    private String phonetic;
    private String partOfSpeech;
    private String definitionVi;
    private String definitionEn;
    private String exampleSentence;
    private List<String> collocations;
    private List<String> synonyms;
    private String bandLevel;
    private String audioUrl;
    private int ordering;
    private FlashcardMasteryStatus masteryStatus;
    private BigDecimal easeFactor;
    private int intervalDays;
    private int repetitions;
    private int lapses;
    private LocalDateTime lastReviewedAt;
    private LocalDateTime nextReviewAt;
}

