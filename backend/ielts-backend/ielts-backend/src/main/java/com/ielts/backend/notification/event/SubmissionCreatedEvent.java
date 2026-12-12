package com.ielts.backend.notification.event;

import com.ielts.backend.enums.SkillType;

import java.util.UUID;

public record SubmissionCreatedEvent(
        UUID submissionId,
        UUID studentId,
        String studentName,
        UUID exerciseId,
        String exerciseTitle,
        SkillType skillType,
        UUID courseId,
        String courseTitle,
        UUID teacherId
) {
}
