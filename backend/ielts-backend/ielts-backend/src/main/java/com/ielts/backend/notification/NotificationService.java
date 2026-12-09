package com.ielts.backend.notification;

import com.ielts.backend.notification.dto.MarkAllReadResponse;
import com.ielts.backend.notification.dto.NotificationResponse;
import com.ielts.backend.notification.dto.UnreadCountResponse;
import com.ielts.backend.notification.enums.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface NotificationService {

    void notify(UUID recipientId,
                NotificationType type,
                String title,
                String message,
                String link,
                Map<String, Object> metadata,
                UUID actorId);

    boolean notifyWithDedup(UUID recipientId,
                            NotificationType type,
                            String title,
                            String message,
                            String link,
                            Map<String, Object> metadata,
                            UUID actorId,
                            String dedupKey);

    void notifyMany(Collection<UUID> recipientIds,
                    NotificationType type,
                    String title,
                    String message,
                    String link,
                    Map<String, Object> metadata,
                    UUID actorId);

    Page<NotificationResponse> list(String username, boolean unreadOnly, Pageable pageable);

    UnreadCountResponse getUnreadCount(String username);

    NotificationResponse markAsRead(UUID notificationId, String username);

    MarkAllReadResponse markAllAsRead(String username);

    void delete(UUID notificationId, String username);
}
