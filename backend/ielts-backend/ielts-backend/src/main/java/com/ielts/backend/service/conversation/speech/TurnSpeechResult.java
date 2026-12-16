package com.ielts.backend.service.conversation.speech;

import java.util.List;
import java.util.Map;

public record TurnSpeechResult(
        String transcript,
        Map<String, Object> features,
        Map<String, Object> pronunciation,
        Map<String, Object> acousticDetails,
        int processingMs
) {
    @SuppressWarnings("unchecked")
    public List<String> detectedErrors() {
        if (acousticDetails == null) {
            return List.of();
        }
        Object raw = acousticDetails.get("detected_errors");
        if (raw instanceof List<?> list) {
            return list.stream().map(Object::toString).toList();
        }
        return List.of();
    }
}
