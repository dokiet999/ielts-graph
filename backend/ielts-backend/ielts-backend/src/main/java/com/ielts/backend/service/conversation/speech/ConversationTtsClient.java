package com.ielts.backend.service.conversation.speech;

import com.ielts.backend.config.ConversationConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Calls Python {@code /synthesize} (Kokoro-ONNX / Piper) for each AI sentence.
 * Returns {@link Optional#empty()} cleanly if TTS weights are absent (HTTP 503) or disabled,
 * letting the browser fall back to Web Speech API without interrupting dialogue.
 */
@Slf4j
@Component
public class ConversationTtsClient {

    private final ConversationConfig config;
    private final RestClient restClient;

    @Autowired
    public ConversationTtsClient(ConversationConfig config) {
        this(config, defaultClient());
    }

    ConversationTtsClient(ConversationConfig config, RestClient restClient) {
        this.config = config;
        this.restClient = restClient;
    }

    private static RestClient defaultClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().requestFactory(factory).build();
    }

    public Optional<byte[]> synthesizeSentence(String text, String accent, String gender) {
        if (!config.getSpeech().isTtsEnabled() || config.getSpeech().isFake()) {
            return Optional.empty();
        }
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        try {
            byte[] wav = restClient.post()
                    .uri(config.getSpeech().getTtsUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "text", text.trim(),
                            "accent", accent != null ? accent : "US",
                            "gender", gender != null ? gender : "FEMALE",
                            "speed", 1.0
                    ))
                    .retrieve()
                    .body(byte[].class);
            if (wav == null || wav.length < 44) {
                return Optional.empty();
            }
            return Optional.of(wav);
        } catch (Exception ex) {
            log.debug("Local neural TTS unavailable ({}); frontend will use browser fallback", ex.getMessage());
            return Optional.empty();
        }
    }
}
