package com.ielts.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class FlashcardBatchRequest {

    @NotEmpty(message = "At least one flashcard is required")
    private List<@Valid FlashcardInputRequest> cards;
}

