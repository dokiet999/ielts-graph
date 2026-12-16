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
public class AiExtractFlashcardsResponse {
    private String deckTitle;
    private String topicTag;
    private List<ExtractedFlashcardDraft> cards;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExtractedFlashcardDraft {
        private String term;
        private String phonetic;
        private String partOfSpeech;
        private String definitionVi;
        private String definitionEn;
        private String exampleSentence;
        private List<String> collocations;
        private List<String> synonyms;
        private String bandLevel;
    }
}

