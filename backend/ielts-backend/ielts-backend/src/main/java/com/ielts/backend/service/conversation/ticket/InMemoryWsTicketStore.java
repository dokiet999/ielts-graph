package com.ielts.backend.service.conversation.ticket;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "app.conversation.lock.mode", havingValue = "memory", matchIfMissing = true)
public class InMemoryWsTicketStore implements WsTicketStore {

    private record TicketEntry(String username, Instant expiresAt) {}

    private final SecureRandom random = new SecureRandom();
    private final Map<String, TicketEntry> tickets = new ConcurrentHashMap<>();

    @Override
    public String issueTicket(String username, int ttlSeconds) {
        byte[] buf = new byte[24];
        random.nextBytes(buf);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
        tickets.put(token, new TicketEntry(username, Instant.now().plusSeconds(Math.max(5, ttlSeconds))));
        return token;
    }

    @Override
    public Optional<String> consumeTicket(String ticket) {
        if (ticket == null || ticket.isBlank()) {
            return Optional.empty();
        }
        TicketEntry entry = tickets.remove(ticket);
        if (entry == null || !entry.expiresAt().isAfter(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(entry.username());
    }
}
