package com.ielts.backend.notification.event;

import java.util.UUID;

public record AccountStatusEvent(
        UUID userId,
        String email,
        String fullName,
        Action action,
        String reason,
        String temporaryPassword
) {
    public enum Action {
        LOCKED,
        UNLOCKED,
        PASSWORD_RESET,
        TEACHER_APPROVED
    }
}
