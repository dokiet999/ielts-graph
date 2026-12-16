package com.ielts.backend.service.grading;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import com.ielts.backend.service.llm.LlmClient;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * First step of Writing grading: the LLM records features of the text with a prompt that gives no band, and
 * {@link WritingBandRules} computes the 4 criterion bands from them. One retry when the answer cannot be used;
 * when it still cannot, no bands are returned and the grader keeps the bands of its own feedback call.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WritingFeatureScorer {

    static final String PROMPT_PATH = "ai/prompts/writing_features_v1.system.txt";
    private static final int MAX_RETRIES = 1;
    private static final Pattern CODE_BLOCK_PATTERN = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)\\s*```");

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    @Getter
    private String featurePrompt;

    @PostConstruct
    public void init() {
        try (InputStream is = new ClassPathResource(PROMPT_PATH).getInputStream()) {
            featurePrompt = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load the Writing features prompt " + PROMPT_PATH, e);
        }
    }

    /**
     * The rule bands for the text in {@code userPrompt} (the same user message as the feedback call), or empty
     * when the features could not be read. A timeout or an unavailable LLM is not caught: the feedback call would
     * fail the same way.
     */
    public Optional<int[]> score(boolean task1, String userPrompt, int wordCount) {
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                String raw = llmClient.chat(featurePrompt, userPrompt);
                JsonNode features = objectMapper.readTree(extractJson(raw == null ? "" : raw));
                return Optional.of(WritingBandRules.bands(features, task1, wordCount));
            } catch (LlmTimeoutException | LlmUnavailableException e) {
                throw e;
            } catch (Exception e) {
                log.warn("Writing features attempt {} unusable: {}", attempt + 1, e.getMessage());
            }
        }
        log.warn("Writing features could not be read; the bands of the feedback call are kept");
        return Optional.empty();
    }

    private static String extractJson(String text) {
        String trimmed = text.trim();
        Matcher matcher = CODE_BLOCK_PATTERN.matcher(trimmed);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        return start >= 0 && end > start ? trimmed.substring(start, end + 1) : trimmed;
    }
}
