package com.ielts.backend.notification.repository;

import com.ielts.backend.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @EntityGraph(attributePaths = "actor")
    Page<Notification> findByRecipientId(UUID recipientId, Pageable pageable);

    @EntityGraph(attributePaths = "actor")
    Page<Notification> findByRecipientIdAndIsReadFalse(UUID recipientId, Pageable pageable);

    long countByRecipientIdAndIsReadFalse(UUID recipientId);

    @EntityGraph(attributePaths = "actor")
    Optional<Notification> findByIdAndRecipientId(UUID id, UUID recipientId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Notification n
            set n.isRead = true, n.readAt = :now
            where n.recipient.id = :recipientId and n.isRead = false
            """)
    int markAllAsRead(@Param("recipientId") UUID recipientId, @Param("now") LocalDateTime now);

    long deleteByIdAndRecipientId(UUID id, UUID recipientId);

    boolean existsByDedupKey(String dedupKey);
}
