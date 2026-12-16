package com.ielts.backend.notification.event;

import java.util.UUID;

public record CourseDeactivatedEvent(
        UUID courseId,
        String courseTitle,
        UUID teacherId,
        String reason
) {
}
