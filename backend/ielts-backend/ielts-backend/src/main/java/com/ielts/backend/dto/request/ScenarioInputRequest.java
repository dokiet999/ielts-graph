package com.ielts.backend.dto.request;

import com.ielts.backend.enums.DifficultyLevel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Getter
@Setter
public class ScenarioInputRequest {

    @NotBlank
    @Size(max = 255)
    private String title;

    @NotBlank
    @Size(max = 120)
    private String topic;

    private DifficultyLevel difficultyLevel = DifficultyLevel.INTERMEDIATE;

    @DecimalMin("4.0")
    @DecimalMax("9.0")
    private BigDecimal targetBand = new BigDecimal("6.5");

    @NotBlank
    private String context;

    @NotBlank
    @Size(max = 255)
    private String aiPersona;

    @NotBlank
    private String aiOpeningLine;

    @NotBlank
    @Size(max = 255)
    private String userRole;

    @NotBlank
    private String systemPrompt;

    private String defaultAccent = "US";
    private String defaultGender = "FEMALE";
    private List<String> targetSubskills;
    private List<Map<String, Object>> suggestedVocab;

    @Valid
    private List<TaskInput> tasks;

    @Getter
    @Setter
    public static class TaskInput {
        @NotBlank
        @Size(max = 512)
        private String description;
        @Size(max = 512)
        private String hintEn;
        private List<String> keywords;
    }
}
