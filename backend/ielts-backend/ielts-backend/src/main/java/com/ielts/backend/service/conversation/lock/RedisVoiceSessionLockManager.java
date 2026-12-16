package com.ielts.backend.service.conversation.lock;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis-backed distributed voice lock using SET NX EX + atomic Lua renew/release scripts (SRD UC-04).
 */
@Component
@ConditionalOnProperty(name = "app.conversation.lock.mode", havingValue = "redis")
@RequiredArgsConstructor
public class RedisVoiceSessionLockManager implements VoiceSessionLockManager {

    private static final String KEY_PREFIX = "lock:voice:";

    private final StringRedisTemplate redisTemplate;

    private DefaultRedisScript<Long> renewScript;
    private DefaultRedisScript<Long> releaseScript;

    @PostConstruct
    void initScripts() {
        renewScript = new DefaultRedisScript<>();
        renewScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("redis/renew_lock.lua")));
        renewScript.setResultType(Long.class);

        releaseScript = new DefaultRedisScript<>();
        releaseScript.setScriptSource(new ResourceScriptSource(new ClassPathResource("redis/release_lock.lua")));
        releaseScript.setResultType(Long.class);
    }

    @Override
    public boolean acquireOrReconnect(UUID userId, String sessionId, int ttlSeconds) {
        if (userId == null || sessionId == null || sessionId.isBlank()) {
            return false;
        }
        String key = keyOf(userId);
        Duration ttl = Duration.ofSeconds(Math.max(1, ttlSeconds));
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, sessionId, ttl);
        if (Boolean.TRUE.equals(acquired)) {
            return true;
        }
        // Reconnect: same sessionId re-attaches and renews atomically via Lua
        return renew(userId, sessionId, ttlSeconds);
    }

    @Override
    public boolean renew(UUID userId, String sessionId, int ttlSeconds) {
        if (userId == null || sessionId == null) {
            return false;
        }
        Long res = redisTemplate.execute(renewScript, List.of(keyOf(userId)), sessionId, String.valueOf(Math.max(1, ttlSeconds)));
        return res != null && res == 1L;
    }

    @Override
    public boolean release(UUID userId, String sessionId) {
        if (userId == null || sessionId == null) {
            return false;
        }
        Long res = redisTemplate.execute(releaseScript, List.of(keyOf(userId)), sessionId);
        return res != null && res == 1L;
    }

    @Override
    public Optional<String> currentSession(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(redisTemplate.opsForValue().get(keyOf(userId)));
    }

    private static String keyOf(UUID userId) {
        return KEY_PREFIX + userId;
    }
}
