package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** One chatbot message; an answer comes with its sources and the practice it suggests. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageResponse {

    private UUID id;
    /** USER or ASSISTANT. */
    private String role;
    private String content;
    /** ASSISTANT: MY_SUBMISSION, KNOWLEDGE, WHAT_TO_PRACTICE, OUT_OF_SCOPE or REFUSED. */
    private String intent;
    private List<Citation> citations;
    private List<SuggestedPractice> resources;
    private LocalDateTime createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Citation {
        /** Chunk id, e.g. lesson:RES_LESSON_ARTICLE_01#1. */
        private String id;
        private String title;
        /** LESSON, TOPIC_LESSON, MODEL_ANSWER, BAND_DESCRIPTOR or RUBRIC. */
        private String sourceType;
        private String sourceId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SuggestedPractice {
        private String resourceId;
        private String nameVi;
        private String nameEn;
        private String kind;
        private UUID exerciseId;
        /** The item of "My practice" it was added to, when it could be. */
        private UUID practiceItemId;
        private String errorType;
        private String errorName;
    }
}
