package com.ielts.backend.service.conversation.lock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Single-instance atomic lock fallback matching the exact SET NX EX + owner-checked renew/release semantics
 * of {@link RedisVoiceSessionLockManager} when Redis is disabled locally or in tests.
 */
@Component
@ConditionalOnProperty(name = "app.conversation.lock.mode", havingValue = "memory", matchIfMissing = true)
public class InMemoryVoiceSessionLockManager implements VoiceSessionLockManager {

    private record Entry(String sessionId, Instant expiresAt) {
        boolean isExpired(Instant now) {
            return !expiresAt.isAfter(now);
        }
    }

    private final Map<UUID, Entry> locks = new ConcurrentHashMap<>();

    @Override
    public boolean acquireOrReconnect(UUID userId, String sessionId, int ttlSeconds) {
        if (userId == null || sessionId == null || sessionId.isBlank()) {
            return false;
        }
        Instant now = Instant.now();
        Instant nextExpiry = now.plusSeconds(Math.max(1, ttlSeconds));
        AtomicBoolean acquired = new AtomicBoolean(false);
        locks.compute(userId, (k, existing) -> {
            if (existing == null || existing.isExpired(now) || existing.sessionId().equals(sessionId)) {
                acquired.set(true);
                return new Entry(sessionId, nextExpiry);
            }
            return existing;
        });
        return acquired.get();
    }

    @Override
    public boolean renew(UUID userId, String sessionId, int ttlSeconds) {
        if (userId == null || sessionId == null) {
            return false;
        }
        Instant now = Instant.now();
        Instant nextExpiry = now.plusSeconds(Math.max(1, ttlSeconds));
        AtomicBoolean renewed = new AtomicBoolean(false);
        locks.computeIfPresent(userId, (k, existing) -> {
            if (existing.isExpired(now)) {
                return null;
            }
            if (existing.sessionId().equals(sessionId)) {
                renewed.set(true);
                return new Entry(sessionId, nextExpiry);
            }
            return existing;
        });
        return renewed.get();
    }

    @Override
    public boolean release(UUID userId, String sessionId) {
        if (userId == null || sessionId == null) {
            return false;
        }
        AtomicBoolean released = new AtomicBoolean(false);
        locks.computeIfPresent(userId, (k, existing) -> {
            if (existing.sessionId().equals(sessionId)) {
                released.set(true);
                return null;
            }
            return existing;
        });
        return released.get();
    }

    @Override
    public Optional<String> currentSession(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        Instant now = Instant.now();
        Entry entry = locks.get(userId);
        if (entry == null || entry.isExpired(now)) {
            if (entry != null) {
                locks.remove(userId, entry);
            }
            return Optional.empty();
        }
        return Optional.of(entry.sessionId());
    }
}
