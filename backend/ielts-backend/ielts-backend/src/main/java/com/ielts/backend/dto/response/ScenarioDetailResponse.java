package com.ielts.backend.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder
public class ScenarioDetailResponse {
    private UUID id;
    private String title;
    private String topic;
    private String difficultyLevel;
    private BigDecimal targetBand;
    private String context;
    private String aiPersona;
    private String aiOpeningLine;
    private String userRole;
    private String systemPrompt;
    private String defaultAccent;
    private String defaultGender;
    private List<String> targetSubskills;
    private List<Map<String, Object>> suggestedVocab;
    private List<TaskItem> tasks;

    @Getter
    @Builder
    public static class TaskItem {
        private UUID id;
        private String description;
        private String hintEn;
        private List<String> keywords;
        private int ordering;
    }
}
