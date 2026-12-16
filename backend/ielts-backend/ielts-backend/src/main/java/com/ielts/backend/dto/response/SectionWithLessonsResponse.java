package com.ielts.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class SectionWithLessonsResponse {
    private UUID id;
    private String title;
    private String description;
    private Integer ordering;
    /** Band range of the section's prompts; null for introduction and mock-test sections. */
    private Double bandMin;
    private Double bandMax;
    private List<LessonSummaryResponse> lessons;
    private int exerciseCount;
    /** Mock tests of the section (not counted in exerciseCount). */
    private int mockTestCount;
    /** Null when anonymous. */
    private Integer completedExerciseCount;
    private int flashcardDeckCount;
    /** Null when anonymous. */
    private Integer completedFlashcardDeckCount;
}
