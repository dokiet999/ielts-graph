package com.ielts.backend.repository;

import com.ielts.backend.entity.ChatConversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, UUID> {

    Optional<ChatConversation> findByIdAndUserId(UUID id, UUID userId);

    List<ChatConversation> findTop20ByUserIdOrderByUpdatedAtDesc(UUID userId);

    Optional<ChatConversation> findFirstByUserIdAndContextTypeAndContextIdOrderByUpdatedAtDesc(
            UUID userId, String contextType, UUID contextId);

    Optional<ChatConversation> findFirstByUserIdAndContextTypeAndContextIdIsNullOrderByUpdatedAtDesc(
            UUID userId, String contextType);
}
