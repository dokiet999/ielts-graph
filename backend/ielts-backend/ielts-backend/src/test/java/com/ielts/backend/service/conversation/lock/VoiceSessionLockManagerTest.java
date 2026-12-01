package com.ielts.backend.service.conversation.lock;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class VoiceSessionLockManagerTest {

    private final InMemoryVoiceSessionLockManager lockManager = new InMemoryVoiceSessionLockManager();

    @Test
    void acquireRejectsConcurrentSession_allowsReconnect_andEnforcesOwnerRelease() {
        UUID userId = UUID.randomUUID();
        String s1 = "session-111";
        String s2 = "session-222";

        assertThat(lockManager.acquireOrReconnect(userId, s1, 60)).isTrue();
        // Concurrent device/tab rejected
        assertThat(lockManager.acquireOrReconnect(userId, s2, 60)).isFalse();
        assertThat(lockManager.currentSession(userId)).contains(s1);

        // Same sessionId can reconnect and renew
        assertThat(lockManager.acquireOrReconnect(userId, s1, 60)).isTrue();
        assertThat(lockManager.renew(userId, s1, 60)).isTrue();
        assertThat(lockManager.renew(userId, s2, 60)).isFalse();

        // Wrong owner cannot release
        assertThat(lockManager.release(userId, s2)).isFalse();
        assertThat(lockManager.currentSession(userId)).contains(s1);

        // Owner release frees lock for s2
        assertThat(lockManager.release(userId, s1)).isTrue();
        assertThat(lockManager.currentSession(userId)).isEmpty();
        assertThat(lockManager.acquireOrReconnect(userId, s2, 60)).isTrue();
    }

    @Test
    void expiredLockIsReclaimedByNewSession() throws InterruptedException {
        UUID userId = UUID.randomUUID();
        assertThat(lockManager.acquireOrReconnect(userId, "s-old", 1)).isTrue();
        Thread.sleep(1100);
        assertThat(lockManager.acquireOrReconnect(userId, "s-new", 60)).isTrue();
        assertThat(lockManager.currentSession(userId)).contains("s-new");
    }
}
