package com.ielts.backend.security;

import com.ielts.backend.exception.customException.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Slows down password guessing: after too many wrong passwords for one username from one IP,
 * login is refused for the rest of the window. The key includes the IP so that someone else
 * cannot lock a learner out from another machine. In memory: one backend instance only.
 *
 * <p>An attempt is counted when it starts ({@link #acquire}), not when its password check ends,
 * so parallel requests cannot all pass the check before the first failure is recorded.
 * Each acquired attempt must end with {@link #recordFailure}, {@link #reset} or {@link #release}.
 */
@Component
public class LoginAttemptLimiter {

    /** Above this many tracked keys, expired entries are dropped. */
    private static final int CLEANUP_THRESHOLD = 10_000;

    private final int maxFailures;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptLimiter(@Value("${app.security.login.max-failures:5}") int maxFailures,
                               @Value("${app.security.login.window:PT15M}") Duration window) {
        this(maxFailures, window, Clock.systemUTC());
    }

    LoginAttemptLimiter(int maxFailures, Duration window, Clock clock) {
        this.maxFailures = maxFailures;
        this.window = window;
        this.clock = clock;
    }

    /** Starts an attempt, or throws 429 when failures plus attempts in progress reach the limit. */
    public void acquire(String key) {
        Instant now = clock.instant();
        Attempts[] refused = new Attempts[1];
        attempts.compute(key, (k, current) -> {
            if (current == null || current.expired(now, window)) {
                return new Attempts(0, 1, now);
            }
            if (current.failures() + current.inProgress() >= maxFailures) {
                refused[0] = current;
                return current;
            }
            return new Attempts(current.failures(), current.inProgress() + 1, current.windowStart());
        });
        if (refused[0] != null) {
            long retryAfter = Math.max(1, Duration.between(now, refused[0].windowStart().plus(window)).toSeconds());
            throw new TooManyRequestsException("TOO_MANY_LOGIN_ATTEMPTS",
                    "Too many failed login attempts. Try again later", retryAfter);
        }
        if (attempts.size() > CLEANUP_THRESHOLD) {
            attempts.values().removeIf(a -> a.expired(now, window));
        }
    }

    /** Ends an attempt with a wrong password. */
    public void recordFailure(String key) {
        Instant now = clock.instant();
        attempts.compute(key, (k, current) -> current == null || current.expired(now, window)
                ? new Attempts(1, 0, now)
                : new Attempts(current.failures() + 1, Math.max(0, current.inProgress() - 1), current.windowStart()));
    }

    /** Ends an attempt that proved the password: earlier failures are forgotten. */
    public void reset(String key) {
        attempts.remove(key);
    }

    /** Ends an attempt that failed for another reason (e.g. database error): it is not counted. */
    public void release(String key) {
        attempts.computeIfPresent(key, (k, current) -> current.failures() == 0 && current.inProgress() <= 1
                ? null
                : new Attempts(current.failures(), Math.max(0, current.inProgress() - 1), current.windowStart()));
    }

    private record Attempts(int failures, int inProgress, Instant windowStart) {
        boolean expired(Instant now, Duration window) {
            return !now.isBefore(windowStart.plus(window));
        }
    }
}
