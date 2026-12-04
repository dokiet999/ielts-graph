package com.ielts.backend.service.conversation.lock;

import java.util.Optional;
import java.util.UUID;

/**
 * Distributed/atomic lock enforcing at most one active realtime voice session per user (SRD UC-04 / FR-C-07).
 */
public interface VoiceSessionLockManager {

    /**
     * Acquires the voice lock for {@code userId} with value {@code sessionId} (or renews it if the lock
     * already belongs to {@code sessionId} for seamless WebSocket reconnect).
     *
     * @return {@code true} if acquired or re-attached; {@code false} if another session owns the lock.
     */
    boolean acquireOrReconnect(UUID userId, String sessionId, int ttlSeconds);

    /**
     * Extends TTL only if {@code sessionId} still owns the lock.
     */
    boolean renew(UUID userId, String sessionId, int ttlSeconds);

    /**
     * Releases the lock only if {@code sessionId} still owns it.
     */
    boolean release(UUID userId, String sessionId);

    Optional<String> currentSession(UUID userId);
}
