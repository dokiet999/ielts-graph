package com.ielts.backend.notification.event;

import java.util.UUID;

public record TeacherRegisteredEvent(
        UUID teacherId,
        String teacherName,
        String teacherUsername,
        String teacherEmail
) {
}
