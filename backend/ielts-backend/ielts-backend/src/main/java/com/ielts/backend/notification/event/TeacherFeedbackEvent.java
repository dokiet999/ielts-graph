package com.ielts.backend.notification.event;

import com.ielts.backend.enums.SkillType;

import java.math.BigDecimal;
import java.util.UUID;

public record TeacherFeedbackEvent(
        UUID submissionId,
        UUID studentId,
        UUID teacherId,
        String teacherName,
        UUID exerciseId,
        String exerciseTitle,
        SkillType skillType,
        BigDecimal teacherScore
) {
}
