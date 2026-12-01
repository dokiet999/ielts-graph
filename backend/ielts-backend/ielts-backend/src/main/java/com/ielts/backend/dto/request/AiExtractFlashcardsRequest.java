package com.ielts.backend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiExtractFlashcardsRequest {

    public enum SourceMode {
        LESSON_CONTENT,
        CUSTOM_TOPIC,
        HYBRID
    }

    private SourceMode sourceMode = SourceMode.HYBRID;

    @Size(max = 200)
    private String topic;

    @Size(max = 8000)
    private String sourceText;

    @Size(max = 20)
    private String targetBand = "6.5";

    @Min(1)
    @Max(25)
    private Integer cardCount = 10;
}

