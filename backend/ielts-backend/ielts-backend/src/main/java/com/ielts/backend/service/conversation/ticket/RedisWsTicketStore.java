package com.ielts.backend.service.conversation.ticket;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "app.conversation.lock.mode", havingValue = "redis")
@RequiredArgsConstructor
public class RedisWsTicketStore implements WsTicketStore {

    private static final String KEY_PREFIX = "ws:ticket:";

    private final SecureRandom random = new SecureRandom();
    private final StringRedisTemplate redisTemplate;

    @Override
    public String issueTicket(String username, int ttlSeconds) {
        byte[] buf = new byte[24];
        random.nextBytes(buf);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
        redisTemplate.opsForValue().set(KEY_PREFIX + token, username, Duration.ofSeconds(Math.max(5, ttlSeconds)));
        return token;
    }

    @Override
    public Optional<String> consumeTicket(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            return Optional.empty();
        }
        String username = redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + ticket);
        return Optional.ofNullable(username);
    }
}
