package com.ielts.backend.notification.dto;

import com.ielts.backend.notification.enums.NotificationType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
public class NotificationResponse {
    private UUID id;
    private NotificationType type;
    private String title;
    private String message;
    private String link;
    private Map<String, Object> metadata;
    private UUID actorId;
    private String actorName;
    private Boolean isRead;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
