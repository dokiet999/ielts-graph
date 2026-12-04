package com.ielts.backend.security;

import com.ielts.backend.exception.customException.TooManyRequestsException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatRateLimiterTest {

    private static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-04T10:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void allowsTheLimitPerWindow_thenRefuses_untilTheOldestMessageLeavesTheWindow() {
        MutableClock clock = new MutableClock();
        ChatRateLimiter limiter = new ChatRateLimiter(2, Duration.ofMinutes(10), clock);
        UUID learner = UUID.randomUUID();

        limiter.acquire(learner);
        clock.now = clock.now.plusSeconds(60);
        limiter.acquire(learner);
        assertThatThrownBy(() -> limiter.acquire(learner)).isInstanceOf(TooManyRequestsException.class);
        assertThatCode(() -> limiter.acquire(UUID.randomUUID())).doesNotThrowAnyException();

        clock.now = clock.now.plusSeconds(540);
        assertThatCode(() -> limiter.acquire(learner)).doesNotThrowAnyException();
    }
}
