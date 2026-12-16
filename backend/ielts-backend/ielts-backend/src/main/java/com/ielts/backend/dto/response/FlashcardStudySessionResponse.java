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
public class FlashcardStudySessionResponse {
    private FlashcardDeckSummaryResponse deck;
    private String mode;
    private List<FlashcardItemResponse> cards;
}

