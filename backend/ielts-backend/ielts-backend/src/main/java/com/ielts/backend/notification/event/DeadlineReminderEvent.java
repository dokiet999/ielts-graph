package com.ielts.backend.notification.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record DeadlineReminderEvent(
        UUID exerciseId,
        String exerciseTitle,
        UUID courseId,
        String courseTitle,
        UUID studentId,
        String studentEmail,
        String studentName,
        LocalDateTime dueAt,
        Milestone milestone
) {
    public enum Milestone {
        HOURS_24,
        HOUR_1
    }
}
