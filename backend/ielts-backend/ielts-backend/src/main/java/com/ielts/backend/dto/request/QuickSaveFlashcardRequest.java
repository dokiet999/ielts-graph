package com.ielts.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.UUID;

@Data
public class QuickSaveFlashcardRequest {

    private UUID deckId;

    @NotBlank(message = "Term is required")
    @Size(max = 255)
    private String term;

    @Size(max = 100)
    private String phonetic;

    @Size(max = 50)
    private String partOfSpeech;

    private String definitionVi;

    private String definitionEn;

    private String exampleSentence;

    @Size(max = 512)
    private String audioUrl;
}

