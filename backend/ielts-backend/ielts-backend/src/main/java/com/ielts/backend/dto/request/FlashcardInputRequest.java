package com.ielts.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlashcardInputRequest {

    @NotBlank(message = "Term is required")
    @Size(max = 255)
    private String term;

    @Size(max = 100)
    private String phonetic;

    @Size(max = 50)
    private String partOfSpeech;

    @NotBlank(message = "Vietnamese definition is required")
    private String definitionVi;

    private String definitionEn;

    private String exampleSentence;

    private List<String> collocations;

    private List<String> synonyms;

    @Size(max = 20)
    private String bandLevel;

    @Size(max = 512)
    private String audioUrl;

    @PositiveOrZero
    private Integer ordering;
}

