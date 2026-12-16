package com.ielts.backend.repository;

import com.ielts.backend.entity.ConversationTurn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConversationTurnRepository extends JpaRepository<ConversationTurn, UUID> {

    List<ConversationTurn> findBySessionIdOrderByTurnIndexAsc(UUID sessionId);
}
