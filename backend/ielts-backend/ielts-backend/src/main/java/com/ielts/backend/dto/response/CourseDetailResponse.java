package com.ielts.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class CourseDetailResponse {
    private CourseResponse course;
    private int totalLessons;
    private List<SectionWithLessonsResponse> sections;
    /** Exercises that count towards progress (in a lesson, with questions, not a mock test). */
    private int exerciseCount;
    /** Exercises the current user has a graded submission for; null when anonymous. */
    private Integer completedExerciseCount;
    /** Active COURSE flashcard decks (with >= 1 card) in approved lessons. */
    private int flashcardDeckCount;
    /** Flashcard decks completed (>= 80% learned) by current user; null when anonymous. */
    private Integer completedFlashcardDeckCount;
    /** The current user's active enrollment; null when anonymous or not enrolled. */
    private CourseEnrollmentResponse enrollment;
    /** Current band of the user in the course's skill (mean of the last graded attempts); null without data. */
    private Double learnerBand;
    /** The band section whose range holds {@link #learnerBand}; null without a band. */
    private java.util.UUID recommendedSectionId;
}
