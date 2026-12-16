package com.ielts.backend.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter
@Builder
public class ScenarioSummaryResponse {
    private UUID id;
    private String title;
    private String topic;
    private String difficultyLevel;
    private BigDecimal targetBand;
    private String context;
    private String aiPersona;
    private String userRole;
    private String defaultAccent;
    private String defaultGender;
    private List<String> targetSubskills;
    private boolean recommended;
    private List<String> matchedWeakSubskills;
    private int taskCount;
}
