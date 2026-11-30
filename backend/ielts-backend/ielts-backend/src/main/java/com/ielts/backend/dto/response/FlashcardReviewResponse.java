package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlashcardReviewResponse {
    private FlashcardItemResponse card;
    private FlashcardDeckSummaryResponse deck;
    private boolean deckJustCompleted;
    private UUID courseId;
    private BigDecimal courseProgressPercent;
}

