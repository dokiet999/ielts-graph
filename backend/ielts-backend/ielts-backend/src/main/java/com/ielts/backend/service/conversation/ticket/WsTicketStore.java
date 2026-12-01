package com.ielts.backend.service.conversation.ticket;

import java.util.Optional;

/**
 * Issues and atomically consumes short-lived single-use tickets for WebSocket handshake authentication (NFR-10).
 */
public interface WsTicketStore {

    String issueTicket(String username, int ttlSeconds);

    Optional<String> consumeTicket(String ticket);
}
