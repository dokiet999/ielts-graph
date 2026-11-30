package com.ielts.backend.dto.response;

import com.ielts.backend.enums.FlashcardDeckType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlashcardDeckSummaryResponse {
    private UUID id;
    private UUID lessonId;
    private String lessonTitle;
    private UUID sectionId;
    private UUID courseId;
    private String courseTitle;
    private FlashcardDeckType deckType;
    private String title;
    private String description;
    private String topicTag;
    private String targetBand;
    private boolean aiGenerated;
    private int ordering;
    private boolean isActive;
    private int cardCount;
    private int learnedCards;
    private int masteredCards;
    private int dueCards;
    private int newCards;
    private int wrongCards;
    private long completedLearnerCount;
    private boolean completed;
    private LocalDateTime completedAt;
    private LocalDateTime lastStudiedAt;
}

