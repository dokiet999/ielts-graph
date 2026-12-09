package com.ielts.backend.notification.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record CourseStartingSoonEvent(
        UUID courseId,
        String courseTitle,
        UUID studentId,
        String studentEmail,
        String studentName,
        LocalDateTime startDate
) {
}
