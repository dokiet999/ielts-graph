package com.ielts.backend.security;

import com.ielts.backend.exception.customException.TooManyRequestsException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptLimiterTest {

    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-28T08:00:00Z"));
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(3, WINDOW, clock);

    @Test
    void blocksAfterMaxFailuresUntilTheWindowEnds() {
        for (int i = 0; i < 3; i++) {
            fail("ip|user");
        }
        clock.advance(Duration.ofMinutes(5));
        assertThatThrownBy(() -> limiter.acquire("ip|user"))
                .isInstanceOf(TooManyRequestsException.class)
                .satisfies(ex -> assertThat(((TooManyRequestsException) ex).getRetryAfterSeconds())
                        .isEqualTo(Duration.ofMinutes(10).toSeconds()));

        clock.advance(Duration.ofMinutes(10));
        assertThatCode(() -> limiter.acquire("ip|user")).doesNotThrowAnyException();
    }

    @Test
    void attemptsInProgressCountAgainstTheLimit() {
        // Three parallel guesses: none has failed yet, but a fourth one must already be refused
        limiter.acquire("ip|user");
        limiter.acquire("ip|user");
        limiter.acquire("ip|user");
        assertThatThrownBy(() -> limiter.acquire("ip|user")).isInstanceOf(TooManyRequestsException.class);

        limiter.recordFailure("ip|user");
        limiter.recordFailure("ip|user");
        limiter.recordFailure("ip|user");
        assertThatThrownBy(() -> limiter.acquire("ip|user")).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void releasedAttemptsAreNotCounted() {
        fail("ip|user");
        fail("ip|user");
        limiter.acquire("ip|user");
        limiter.release("ip|user");
        // Two failures only: one more attempt is still allowed
        assertThatCode(() -> limiter.acquire("ip|user")).doesNotThrowAnyException();
    }

    @Test
    void keysAreIndependentAndResetClearsFailures() {
        for (int i = 0; i < 3; i++) {
            fail("ip1|user");
        }
        assertThatCode(() -> limiter.acquire("ip2|user")).doesNotThrowAnyException();

        limiter.reset("ip1|user");
        assertThatCode(() -> limiter.acquire("ip1|user")).doesNotThrowAnyException();
    }

    @Test
    void failuresBelowTheLimitDoNotBlock() {
        fail("ip|user");
        fail("ip|user");
        assertThatCode(() -> limiter.acquire("ip|user")).doesNotThrowAnyException();
    }

    private void fail(String key) {
        limiter.acquire(key);
        limiter.recordFailure(key);
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }
}
