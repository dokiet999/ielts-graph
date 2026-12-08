package com.ielts.backend.notification.event;

import com.ielts.backend.enums.SkillType;

import java.math.BigDecimal;
import java.util.UUID;

public record SubmissionGradedEvent(
        UUID submissionId,
        UUID studentId,
        UUID exerciseId,
        String exerciseTitle,
        SkillType skillType,
        BigDecimal score
) {
}
