package com.ielts.backend.notification.event;

import com.ielts.backend.enums.SkillType;

import java.util.UUID;

public record AiQuotaAlertEvent(
        SkillType skillType,
        String errorCode,
        UUID submissionId
) {
}
        