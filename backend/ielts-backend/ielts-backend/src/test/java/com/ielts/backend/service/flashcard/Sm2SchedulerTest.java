package com.ielts.backend.service.flashcard;

import com.ielts.backend.enums.FlashcardMasteryStatus;
import com.ielts.backend.enums.FlashcardRating;
import com.ielts.backend.service.flashcard.Sm2Scheduler.ScheduleUpdate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class Sm2SchedulerTest {

    private final Sm2Scheduler scheduler = new Sm2Scheduler();
    private final LocalDateTime now = LocalDateTime.of(2026, 11, 28, 10, 0);

    @Test
    void goodProgression_followsSm2IntervalsAndReachesMastered() {
        ScheduleUpdate first = scheduler.schedule(Sm2Scheduler.DEFAULT_EASE_FACTOR, 0, 0, 0, FlashcardRating.GOOD, now);
        assertThat(first.repetitions()).isEqualTo(1);
        assertThat(first.intervalDays()).isEqualTo(1);
        assertThat(first.status()).isEqualTo(FlashcardMasteryStatus.REVIEWING);
        assertThat(first.nextReviewAt()).isEqualTo(now.plusDays(1));

        ScheduleUpdate second = scheduler.schedule(first.easeFactor(), first.intervalDays(), first.repetitions(), first.lapses(), FlashcardRating.GOOD, now);
        assertThat(second.repetitions()).isEqualTo(2);
        assertThat(second.intervalDays()).isEqualTo(6);

        ScheduleUpdate third = scheduler.schedule(second.easeFactor(), second.intervalDays(), second.repetitions(), second.lapses(), FlashcardRating.GOOD, now);
        assertThat(third.repetitions()).isEqualTo(3);
        assertThat(third.intervalDays()).isEqualTo(15);
        assertThat(third.status()).isEqualTo(FlashcardMasteryStatus.REVIEWING);

        ScheduleUpdate fourth = scheduler.schedule(third.easeFactor(), third.intervalDays(), third.repetitions(), third.lapses(), FlashcardRating.GOOD, now);
        assertThat(fourth.intervalDays()).isGreaterThanOrEqualTo(21);
        assertThat(fourth.status()).isEqualTo(FlashcardMasteryStatus.MASTERED);
    }

    @Test
    void again_resetsRepetitionsAndClampsEaseFactor() {
        ScheduleUpdate update = scheduler.schedule(new BigDecimal("1.35"), 10, 4, 1, FlashcardRating.AGAIN, now);
        assertThat(update.repetitions()).isZero();
        assertThat(update.intervalDays()).isZero();
        assertThat(update.lapses()).isEqualTo(2);
        assertThat(update.easeFactor()).isEqualByComparingTo("1.30");
        assertThat(update.status()).isEqualTo(FlashcardMasteryStatus.LEARNING);
        assertThat(update.nextReviewAt()).isEqualTo(now);
    }

    @Test
    void easy_increasesEaseFactorAndCapsAtMax() {
        ScheduleUpdate update = scheduler.schedule(new BigDecimal("2.95"), 4, 1, 0, FlashcardRating.EASY, now);
        assertThat(update.repetitions()).isEqualTo(2);
        assertThat(update.intervalDays()).isGreaterThanOrEqualTo(15);
        assertThat(update.easeFactor()).isEqualByComparingTo("3.00");
    }

    @Test
    void hard_keepsUnlearnedAtZeroRepsAsLearning() {
        ScheduleUpdate update = scheduler.schedule(Sm2Scheduler.DEFAULT_EASE_FACTOR, 0, 0, 0, FlashcardRating.HARD, now);
        assertThat(update.repetitions()).isZero();
        assertThat(update.intervalDays()).isEqualTo(1);
        assertThat(update.status()).isEqualTo(FlashcardMasteryStatus.LEARNING);
    }

    @Test
    void isDeckCompleted_requiresAtLeast80Percent() {
        assertThat(scheduler.isDeckCompleted(0, 0)).isFalse();
        assertThat(scheduler.isDeckCompleted(3, 5)).isFalse();
        assertThat(scheduler.isDeckCompleted(4, 5)).isTrue();
        assertThat(scheduler.isDeckCompleted(7, 9)).isFalse(); // 77.7%
        assertThat(scheduler.isDeckCompleted(8, 10)).isTrue(); // 80.0%
        assertThat(scheduler.isDeckCompleted(4, 6)).isFalse(); // 66.7%
        assertThat(scheduler.isDeckCompleted(5, 6)).isTrue();  // 83.3%
    }
}

