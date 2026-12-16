package com.ielts.backend.dto.response;

import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.SkillType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherLessonFlashcardsResponse {
    private UUID lessonId;
    private String lessonTitle;
    private ContentStatus lessonStatus;
    private UUID sectionId;
    private String sectionTitle;
    private UUID courseId;
    private String courseTitle;
    private ContentStatus courseStatus;
    private SkillType courseSkillFocus;
    private List<TeacherFlashcardDeckResponse> decks;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeacherFlashcardDeckResponse {
        private UUID id;
        private UUID lessonId;
        private String title;
        private String description;
        private String topicTag;
        private String targetBand;
        private boolean aiGenerated;
        private int ordering;
        private boolean isActive;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<FlashcardItemResponse> cards;
    }
}

