package com.ielts.backend.repository;

import com.ielts.backend.entity.ConversationSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationSessionRepository extends JpaRepository<ConversationSession, UUID> {

    @Query("""
            SELECT cs FROM ConversationSession cs
            LEFT JOIN FETCH cs.scenario
            WHERE cs.user.id = :userId
            ORDER BY cs.startedAt DESC
            """)
    List<ConversationSession> findByUserIdWithScenarioOrderByStartedAtDesc(@Param("userId") UUID userId);

    @Query("""
            SELECT cs FROM ConversationSession cs
            JOIN FETCH cs.user
            LEFT JOIN FETCH cs.scenario
            WHERE cs.id = :sessionId
            """)
    Optional<ConversationSession> findByIdWithUserAndScenario(@Param("sessionId") UUID sessionId);
}
