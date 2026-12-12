package com.ielts.backend.notification.repository;

import com.ielts.backend.notification.entity.EmailOutbox;
import com.ielts.backend.notification.enums.EmailStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, UUID> {

    boolean existsByDedupKey(String dedupKey);

    long countByStatus(EmailStatus status);

    @Query(value = """
            SELECT * FROM email_outbox
            WHERE status = 'PENDING' AND next_attempt_at <= :now
            ORDER BY next_attempt_at ASC, created_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<EmailOutbox> claimDueBatch(@Param("now") LocalDateTime now, @Param("batchSize") int batchSize);
}
