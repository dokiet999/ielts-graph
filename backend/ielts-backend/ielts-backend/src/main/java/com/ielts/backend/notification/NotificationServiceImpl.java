package com.ielts.backend.notification;

import com.ielts.backend.entity.Users;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.notification.dto.MarkAllReadResponse;
import com.ielts.backend.notification.dto.NotificationResponse;
import com.ielts.backend.notification.dto.UnreadCountResponse;
import com.ielts.backend.notification.entity.Notification;
import com.ielts.backend.notification.enums.NotificationType;
import com.ielts.backend.notification.repository.NotificationRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.security.DbUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationServiceImpl implements NotificationService {

    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_LINK_LENGTH = 512;
    private static final int MAX_DEDUP_LENGTH = 200;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Override
    public void notify(UUID recipientId,
                       NotificationType type,
                       String title,
                       String message,
                       String link,
                       Map<String, Object> metadata,
                       UUID actorId) {
        notifyWithDedup(recipientId, type, title, message, link, metadata, actorId, null);
    }

    @Override
    public boolean notifyWithDedup(UUID recipientId,
                                   NotificationType type,
                                   String title,
                                   String message,
                                   String link,
                                   Map<String, Object> metadata,
                                   UUID actorId,
                                   String dedupKey) {
        if (recipientId == null || type == null || title == null || title.isBlank()) {
            return false;
        }
        String normalizedDedup = dedupKey != null && !dedupKey.isBlank()
                ? truncate(dedupKey.trim(), MAX_DEDUP_LENGTH)
                : null;
        if (normalizedDedup != null && notificationRepository.existsByDedupKey(normalizedDedup)) {
            return false;
        }
        Notification entity = buildNotification(recipientId, type, title, message, link, metadata, actorId, normalizedDedup);
        notificationRepository.save(entity);
        return true;
    }

    @Override
    public void notifyMany(Collection<UUID> recipientIds,
                           NotificationType type,
                           String title,
                           String message,
                           String link,
                           Map<String, Object> metadata,
                           UUID actorId) {
        if (recipientIds == null || recipientIds.isEmpty() || type == null || title == null || title.isBlank()) {
            return;
        }
        Set<UUID> uniqueRecipients = new LinkedHashSet<>();
        for (UUID id : recipientIds) {
            if (id != null) {
                uniqueRecipients.add(id);
            }
        }
        if (uniqueRecipients.isEmpty()) {
            return;
        }
        List<Notification> batch = new ArrayList<>(uniqueRecipients.size());
        for (UUID recipientId : uniqueRecipients) {
            batch.add(buildNotification(recipientId, type, title, message, link, metadata, actorId, null));
        }
        notificationRepository.saveAll(batch);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(String username, boolean unreadOnly, Pageable pageable) {
        Users user = findUserOrUnauthorized(username);
        Page<Notification> page = unreadOnly
                ? notificationRepository.findByRecipientIdAndIsReadFalse(user.getId(), pageable)
                : notificationRepository.findByRecipientId(user.getId(), pageable);
        return page.map(NotificationServiceImpl::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(String username) {
        Users user = findUserOrUnauthorized(username);
        return new UnreadCountResponse(notificationRepository.countByRecipientIdAndIsReadFalse(user.getId()));
    }

    @Override
    public NotificationResponse markAsRead(UUID notificationId, String username) {
        Users user = findUserOrUnauthorized(username);
        Notification notification = notificationRepository.findByIdAndRecipientId(notificationId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification", notificationId));
        if (!Boolean.TRUE.equals(notification.getIsRead())) {
            notification.setIsRead(true);
            notification.setReadAt(LocalDateTime.now());
            notification = notificationRepository.saveAndFlush(notification);
        }
        return toResponse(notification);
    }

    @Override
    public MarkAllReadResponse markAllAsRead(String username) {
        Users user = findUserOrUnauthorized(username);
        int updated = notificationRepository.markAllAsRead(user.getId(), LocalDateTime.now());
        return new MarkAllReadResponse(updated);
    }

    @Override
    public void delete(UUID notificationId, String username) {
        Users user = findUserOrUnauthorized(username);
        long deleted = notificationRepository.deleteByIdAndRecipientId(notificationId, user.getId());
        if (deleted == 0) {
            throw new ResourceNotFoundException("Notification", notificationId);
        }
    }

    private Notification buildNotification(UUID recipientId,
                                           NotificationType type,
                                           String title,
                                           String message,
                                           String link,
                                           Map<String, Object> metadata,
                                           UUID actorId,
                                           String dedupKey) {
        Users recipientRef = userRepository.getReferenceById(recipientId);
        Users actorRef = actorId != null ? userRepository.getReferenceById(actorId) : null;
        return Notification.builder()
                .recipient(recipientRef)
                .type(type)
                .title(truncate(title.trim(), MAX_TITLE_LENGTH))
                .message(message != null && !message.isBlank() ? message.trim() : null)
                .link(link != null && !link.isBlank() ? truncate(link.trim(), MAX_LINK_LENGTH) : null)
                .metadata(metadata != null && !metadata.isEmpty() ? metadata : null)
                .actor(actorRef)
                .dedupKey(dedupKey)
                .isRead(false)
                .build();
    }

    private Users findUserOrUnauthorized(String username) {
        return userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
    }

    private static NotificationResponse toResponse(Notification n) {
        Users actor = n.getActor();
        return NotificationResponse.builder()
                .id(n.getId())
                .type(n.getType())
                .title(n.getTitle())
                .message(n.getMessage())
                .link(n.getLink())
                .metadata(n.getMetadata())
                .actorId(actor != null ? actor.getId() : null)
                .actorName(actor != null ? actor.getFullName() : null)
                .isRead(Boolean.TRUE.equals(n.getIsRead()))
                .readAt(n.getReadAt())
                .createdAt(n.getCreatedAt())
                .build();
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 1) + "…";
    }
}
