package com.ielts.backend.service.progress;

import com.ielts.backend.entity.Enrollment;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.FlashcardDeck;
import com.ielts.backend.enums.FlashcardDeckType;
import com.ielts.backend.repository.EnrollmentRepository;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.FlashcardDeckRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Keeps {@code enrollments.progress_percentage} and {@code completion_date} aligned with
 * the course exercises and flashcard decks a learner has completed (equal weight per item).
 */
@Service
@RequiredArgsConstructor
public class EnrollmentProgressSyncService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ExerciseRepository exerciseRepository;
    private final FlashcardDeckRepository flashcardDeckRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final LearningProgressReader learningProgressReader;

    @Transactional
    public void syncForUserAndExercise(UUID userId, UUID exerciseId) {
        if (userId == null || exerciseId == null) {
            return;
        }
        Exercise exercise = exerciseRepository.findByIdWithLessonAndCourse(exerciseId).orElse(null);
        if (exercise == null || exercise.getLesson() == null) {
            return;
        }
        UUID courseId = exercise.getLesson().getSection().getCourse().getId();
        syncForUserAndCourse(userId, courseId);
    }

    @Transactional
    public BigDecimal syncForUserAndDeck(UUID userId, UUID deckId) {
        if (userId == null || deckId == null) {
            return null;
        }
        FlashcardDeck deck = flashcardDeckRepository.findByIdWithHierarchy(deckId).orElse(null);
        if (deck == null || deck.getDeckType() != FlashcardDeckType.COURSE || deck.getLesson() == null) {
            return null;
        }
        UUID courseId = deck.getLesson().getSection().getCourse().getId();
        return syncForUserAndCourse(userId, courseId);
    }

    @Transactional
    public BigDecimal syncForUserAndCourse(UUID userId, UUID courseId) {
        if (userId == null || courseId == null) {
            return null;
        }
        Enrollment enrollment = enrollmentRepository.findByUserIdAndCourseIdAndIsActiveTrue(userId, courseId)
                .orElse(null);
        if (enrollment == null) {
            return null;
        }

        ExerciseCounts exerciseCounts = learningProgressReader.countExercises(List.of(courseId), userId);
        ExerciseCounts deckCounts = learningProgressReader.countFlashcardDecks(List.of(courseId), userId);
        int total = exerciseCounts.total(courseId) + deckCounts.total(courseId);
        int completed = exerciseCounts.completed(courseId) + deckCounts.completed(courseId);

        BigDecimal percentage = total <= 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(completed)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        enrollment.setProgressPercentage(percentage);
        if (total > 0 && completed >= total && enrollment.getCompletionDate() == null) {
            enrollment.setCompletionDate(LocalDateTime.now());
        }
        enrollmentRepository.save(enrollment);
        return percentage;
    }
}
