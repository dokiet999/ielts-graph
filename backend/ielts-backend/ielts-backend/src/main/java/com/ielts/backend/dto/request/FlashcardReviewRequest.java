package com.ielts.backend.dto.request;

import com.ielts.backend.enums.FlashcardRating;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FlashcardReviewRequest {

    @NotNull(message = "Rating is required")
    private FlashcardRating rating;
}

