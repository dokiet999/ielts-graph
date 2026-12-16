package com.ielts.backend.notification.event;

import com.ielts.backend.enums.SkillType;

import java.util.UUID;

public record GradingFailedEvent(
        UUID submissionId,
        UUID studentId,
        UUID exerciseId,
        String exerciseTitle,
        SkillType skillType,
        String errorCode
) {
}
