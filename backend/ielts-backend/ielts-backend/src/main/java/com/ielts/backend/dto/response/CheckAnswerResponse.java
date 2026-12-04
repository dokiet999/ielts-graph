package com.ielts.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class CheckAnswerResponse {
    private boolean correct;
    private List<UUID> correctOptionIds;
    private List<String> acceptedAnswers;
    private String explanation;
}
