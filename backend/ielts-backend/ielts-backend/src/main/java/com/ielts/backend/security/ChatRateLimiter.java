package com.ielts.backend.security;

import com.ielts.backend.config.ChatConfig;
import com.ielts.backend.exception.customException.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * At most {@code app.chat.rate-limit-messages} chatbot messages per learner in a sliding window, so one learner
 * cannot use up the Gemini quota. In memory: one backend instance only (like {@link LoginAttemptLimiter}).
 */
@Component
public class ChatRateLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final int maxMessages;
    private final Duration window;
    private final Clock clock;
    private final Map<UUID, Deque<Instant>> sent = new ConcurrentHashMap<>();

    @Autowired
    public ChatRateLimiter(ChatConfig config) {
        this(config.getRateLimitMessages(), config.getRateLimitWindow(), Clock.systemUTC());
    }

    ChatRateLimiter(int maxMessages, Duration window, Clock clock) {
        this.maxMessages = maxMessages;
        this.window = window;
        this.clock = clock;
    }

    /** Counts one message, or throws 429 with the seconds until the oldest one leaves the window. */
    public void acquire(UUID userId) {
        Instant now = clock.instant();
        Instant[] refusedUntil = new Instant[1];
        sent.compute(userId, (id, times) -> {
            Deque<Instant> deque = times == null ? new ArrayDeque<>() : times;
            while (!deque.isEmpty() && !deque.peekFirst().plus(window).isAfter(now)) {
                deque.pollFirst();
            }
            if (deque.size() >= maxMessages) {
                refusedUntil[0] = deque.peekFirst().plus(window);
                return deque;
            }
            deque.addLast(now);
            return deque;
        });
        if (refusedUntil[0] != null) {
            long retryAfter = Math.max(1, Duration.between(now, refusedUntil[0]).toSeconds());
            throw new TooManyRequestsException("CHAT_RATE_LIMITED",
                    "Too many chatbot messages. Try again later", retryAfter);
        }
        if (sent.size() > CLEANUP_THRESHOLD) {
            sent.values().removeIf(d -> d.isEmpty() || !d.peekLast().plus(window).isAfter(now));
        }
    }
}
