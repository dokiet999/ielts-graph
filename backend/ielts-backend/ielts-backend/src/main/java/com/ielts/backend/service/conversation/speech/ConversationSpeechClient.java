package com.ielts.backend.service.conversation.speech;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ConversationConfig;
import com.ielts.backend.exception.customException.SpeakingAsrException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Calls Python {@code /transcribe-turn} (faster-whisper + Praat/Wav2Vec2 acoustic pronunciation)
 * for a single realtime conversation turn.
 */
@Slf4j
@Component
public class ConversationSpeechClient {

    private final ConversationConfig config;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    @Autowired
    public ConversationSpeechClient(ConversationConfig config, ObjectMapper objectMapper) {
        this(config, objectMapper, defaultClient(config));
    }

    ConversationSpeechClient(ConversationConfig config, ObjectMapper objectMapper, RestClient restClient) {
        this.config = config;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
    }

    private static RestClient defaultClient(ConversationConfig config) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        int timeoutSec = Math.max(5, config.getSpeech().getTimeoutSeconds());
        factory.setReadTimeout(Duration.ofSeconds(timeoutSec));
        return RestClient.builder().requestFactory(factory).build();
    }

    public TurnSpeechResult transcribeTurn(byte[] audioBytes, String filename) {
        if (config.getSpeech().isFake()) {
            return fakeTurnResult();
        }
        if (audioBytes == null || audioBytes.length == 0) {
            throw new SpeakingAsrException("EMPTY_AUDIO", "Audio buffer is empty");
        }
        String safeName = (filename == null || filename.isBlank()) ? "turn.webm" : filename;
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("audio", new ByteArrayResource(audioBytes) {
            @Override
            public String getFilename() {
                return safeName;
            }
        });

        try {
            String raw = restClient.post()
                    .uri(config.getSpeech().getTurnUrl())
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            return parse(raw);
        } catch (ResourceAccessException e) {
            throw new SpeakingAsrException("ASR_UNAVAILABLE", "Speech service is unreachable", e);
        } catch (RestClientResponseException e) {
            log.warn("Speech turn endpoint returned HTTP {}", e.getStatusCode().value());
            throw new SpeakingAsrException("ASR_BAD_RESPONSE", "Speech service returned an error");
        }
    }

    @SuppressWarnings("unchecked")
    TurnSpeechResult parse(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            String transcript = root.path("transcript").asText("").trim();
            Map<String, Object> features = root.hasNonNull("features")
                    ? objectMapper.convertValue(root.get("features"), Map.class)
                    : Map.of();
            Map<String, Object> pronunciation = root.hasNonNull("pronunciation")
                    ? objectMapper.convertValue(root.get("pronunciation"), Map.class)
                    : null;
            Map<String, Object> acousticDetails = root.hasNonNull("acoustic_details")
                    ? objectMapper.convertValue(root.get("acoustic_details"), Map.class)
                    : null;
            int processingMs = root.path("processing_ms").asInt(0);
            return new TurnSpeechResult(transcript, features, pronunciation, acousticDetails, processingMs);
        } catch (Exception e) {
            throw new SpeakingAsrException("ASR_BAD_RESPONSE", "Invalid response from speech service", e);
        }
    }

    private static TurnSpeechResult fakeTurnResult() {
        Map<String, Object> features = new LinkedHashMap<>();
        features.put("duration_sec", 3.2);
        features.put("word_count", 9);
        features.put("speech_rate_wpm", 142.0);
        features.put("pause_count", 0);
        features.put("total_pause_sec", 0.0);
        features.put("longest_pause_sec", 0.2);

        return new TurnSpeechResult(
                "Yes, I have a reservation under Minh Nguyen.",
                features,
                null,
                null,
                180
        );
    }
}
