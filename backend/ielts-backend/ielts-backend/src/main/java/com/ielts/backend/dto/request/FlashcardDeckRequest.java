package com.ielts.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class FlashcardDeckRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 255)
    private String title;

    private String description;

    @Size(max = 120)
    private String topicTag;

    @Size(max = 20)
    private String targetBand;

    private Boolean aiGenerated;

    @PositiveOrZero
    private Integer ordering;

    private Boolean isActive;

    @Valid
    private List<FlashcardInputRequest> cards;
}

