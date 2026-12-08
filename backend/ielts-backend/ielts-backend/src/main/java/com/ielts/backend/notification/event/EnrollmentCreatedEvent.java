package com.ielts.backend.notification.event;

import java.util.UUID;

public record EnrollmentCreatedEvent(
        UUID courseId,
        String courseTitle,
        UUID studentId,
        String studentName,
        UUID teacherId
) {
}
