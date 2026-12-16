package com.ielts.backend.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder
public class ConversationSessionDetailResponse {
    private UUID id;
    private String mode;
    private UUID scenarioId;
    private String scenarioTitle;
    private String topic;
    private String difficultyLevel;
    private String voiceAccent;
    private String voiceGender;
    private String status;
    private List<String> completedTaskIds;
    private List<Map<String, Object>> injectedFlashcards;
    private List<String> matchedFlashcardIds;
    private BigDecimal overallBand;
    private Map<String, Object> acousticSummary;
    private Map<String, Object> structuredFeedback;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private List<ScenarioDetailResponse.TaskItem> tasks;
    private List<TurnItem> turns;

    @Getter
    @Builder
    public static class TurnItem {
        private UUID id;
        private int turnIndex;
        private String speaker;
        private String transcript;
        private Map<String, Object> pronunciationScores;
        private Map<String, Object> acousticDetails;
        private Map<String, Object> grammarFeedback;
        private Integer firstAudioLatencyMs;
        private LocalDateTime createdAt;
    }
}
