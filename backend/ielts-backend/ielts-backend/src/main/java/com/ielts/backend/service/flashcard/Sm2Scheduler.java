package com.ielts.backend.service.flashcard;

import com.ielts.backend.enums.FlashcardMasteryStatus;
import com.ielts.backend.enums.FlashcardRating;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Simplified SM-2 spaced-repetition scheduler for IELTS flashcards.
 */
@Component
public class Sm2Scheduler {

    public static final BigDecimal DEFAULT_EASE_FACTOR = new BigDecimal("2.50");
    public static final BigDecimal MIN_EASE_FACTOR = new BigDecimal("1.30");
    public static final BigDecimal MAX_EASE_FACTOR = new BigDecimal("3.00");
    private static final int MASTERED_INTERVAL_DAYS = 21;

    public record ScheduleUpdate(
            FlashcardMasteryStatus status,
            BigDecimal easeFactor,
            int intervalDays,
            int repetitions,
            int lapses,
            LocalDateTime lastReviewedAt,
            LocalDateTime nextReviewAt
    ) {
    }

    public ScheduleUpdate schedule(
            BigDecimal currentEaseFactor,
            int currentIntervalDays,
            int currentRepetitions,
            int currentLapses,
            FlashcardRating rating,
            LocalDateTime now
    ) {
        BigDecimal ef = currentEaseFactor != null ? currentEaseFactor : DEFAULT_EASE_FACTOR;
        int interval = Math.max(0, currentIntervalDays);
        int reps = Math.max(0, currentRepetitions);
        int lapses = Math.max(0, currentLapses);

        FlashcardMasteryStatus status;
        int nextInterval;
        int nextReps;
        int nextLapses = lapses;
        BigDecimal nextEf = ef;

        switch (rating) {
            case AGAIN -> {
                nextReps = 0;
                nextInterval = 0;
                nextLapses = lapses + 1;
                nextEf = clampEase(ef.subtract(new BigDecimal("0.20")));
                status = FlashcardMasteryStatus.LEARNING;
            }
            case HARD -> {
                nextReps = reps;
                nextInterval = interval <= 0 ? 1 : Math.max(1, Math.round(interval * 1.2f));
                nextEf = clampEase(ef.subtract(new BigDecimal("0.15")));
                status = nextReps == 0 ? FlashcardMasteryStatus.LEARNING
                        : (nextInterval >= MASTERED_INTERVAL_DAYS ? FlashcardMasteryStatus.MASTERED : FlashcardMasteryStatus.REVIEWING);
            }
            case GOOD -> {
                nextReps = reps + 1;
                if (nextReps == 1) {
                    nextInterval = 1;
                } else if (nextReps == 2) {
                    nextInterval = 6;
                } else {
                    nextInterval = Math.max(1, Math.round(interval * ef.floatValue()));
                }
                status = nextInterval >= MASTERED_INTERVAL_DAYS
                        ? FlashcardMasteryStatus.MASTERED
                        : FlashcardMasteryStatus.REVIEWING;
            }
            case EASY -> {
                nextReps = reps + 1;
                if (nextReps == 1) {
                    nextInterval = 4;
                } else {
                    nextInterval = Math.max(4, Math.round(interval * ef.floatValue() * 1.3f));
                }
                nextEf = clampEase(ef.add(new BigDecimal("0.15")));
                status = nextInterval >= MASTERED_INTERVAL_DAYS
                        ? FlashcardMasteryStatus.MASTERED
                        : FlashcardMasteryStatus.REVIEWING;
            }
            default -> throw new IllegalArgumentException("Unsupported rating: " + rating);
        }

        LocalDateTime nextReviewAt = nextInterval == 0 ? now : now.plusDays(nextInterval);
        return new ScheduleUpdate(
                status,
                nextEf.setScale(2, RoundingMode.HALF_UP),
                nextInterval,
                nextReps,
                nextLapses,
                now,
                nextReviewAt
        );
    }

    /**
     * A deck is completed once >= 80% of its cards have been rated GOOD or EASY at least once (repetitions >= 1).
     */
    public boolean isDeckCompleted(int learnedCards, int totalCards) {
        return totalCards > 0 && (long) learnedCards * 5L >= (long) totalCards * 4L;
    }

    private static BigDecimal clampEase(BigDecimal value) {
        if (value.compareTo(MIN_EASE_FACTOR) < 0) {
            return MIN_EASE_FACTOR;
        }
        if (value.compareTo(MAX_EASE_FACTOR) > 0) {
            return MAX_EASE_FACTOR;
        }
        return value;
    }
}

