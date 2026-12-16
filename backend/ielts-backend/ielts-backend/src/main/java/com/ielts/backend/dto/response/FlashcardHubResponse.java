package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlashcardHubResponse {
    private int totalDueCards;
    private int totalLearnedCards;
    private int totalMasteredCards;
    private long reviewedToday;
    private List<FlashcardDeckSummaryResponse> courseDecks;
    private List<FlashcardDeckSummaryResponse> personalDecks;
}

