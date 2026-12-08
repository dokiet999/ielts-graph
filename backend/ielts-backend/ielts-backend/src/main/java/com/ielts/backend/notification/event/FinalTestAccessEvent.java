package com.ielts.backend.notification.event;

import java.util.UUID;

public record FinalTestAccessEvent(
        UUID courseId,
        String courseTitle,
        UUID sectionId,
        String sectionTitle,
        UUID studentId,
        UUID actorId,
        String actorName,
        boolean unlocked,
        Integer deadlineDays
) {
}
