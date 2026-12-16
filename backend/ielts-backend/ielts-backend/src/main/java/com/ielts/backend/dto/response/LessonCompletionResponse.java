package com.ielts.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class LessonCompletionResponse {
    private UUID lessonId;
    private boolean completed;
    private LocalDateTime completedAt;
}
