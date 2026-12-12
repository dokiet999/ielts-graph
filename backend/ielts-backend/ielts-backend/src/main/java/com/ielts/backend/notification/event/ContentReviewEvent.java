package com.ielts.backend.notification.event;

import java.util.UUID;

public record ContentReviewEvent(
        TargetType targetType,
        Action action,
        UUID courseId,
        String courseTitle,
        UUID lessonId,
        String lessonTitle,
        UUID teacherId,
        String teacherName,
        UUID actorId,
        String actorName,
        String note
) {
    public enum TargetType {
        COURSE,
        LESSON
    }

    public enum Action {
        SUBMITTED,
        APPROVED,
        REJECTED
    }
}
