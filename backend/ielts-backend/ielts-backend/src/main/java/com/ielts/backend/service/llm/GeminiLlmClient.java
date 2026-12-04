package com.ielts.backend.service.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.LlmConfig;
import com.ielts.backend.exception.customException.LlmBusyException;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import com.ielts.backend.exception.customException.WritingGradingException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Gemini implementation of {@link LlmClient} using Google Generative Language REST API.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "gemini", matchIfMissing = true)
public class GeminiLlmClient implements LlmClient {

    private static final String GEMINI_API_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";
    private static final String GEMINI_STREAM_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:streamGenerateContent?alt=sse";

    private final LlmConfig config;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final HttpClient streamingHttpClient;

    public GeminiLlmClient(LlmConfig config, ObjectMapper objectMapper, RestClient.Builder restClientBuilder) {
        this.config = config;
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        int timeoutSec = config.getTimeoutSeconds() != null ? config.getTimeoutSeconds() : 30;
        requestFactory.setReadTimeout(Duration.ofSeconds(timeoutSec));

        this.restClient = restClientBuilder.requestFactory(requestFactory).build();
        this.streamingHttpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Autowired
    public GeminiLlmClient(LlmConfig config, ObjectMapper objectMapper) {
        this(config, objectMapper, RestClient.builder());
    }

    @Override
    public String chat(String prompt) {
        return chat(null, prompt);
    }

    @Override
    public String chat(String systemInstruction, String userPrompt) {
        return chat(systemInstruction, userPrompt, getModelName());
    }

    @Override
    public String chat(String systemInstruction, String userPrompt, String requestedModel) {
        if (config.getApiKey() == null || config.getApiKey().isBlank()) {
            throw new LlmUnavailableException("Gemini API key is not configured (check GEMINI_API_KEY environment variable)");
        }

        String model = requestedModel != null && !requestedModel.isBlank() ? requestedModel : getModelName();
        // The key goes in a header, never in the URL: Spring puts the request URL into I/O error messages
        String url = String.format(GEMINI_API_URL_TEMPLATE, model);

        Map<String, Object> requestPayload = new HashMap<>();

        if (systemInstruction != null && !systemInstruction.isBlank()) {
            requestPayload.put("systemInstruction", Map.of(
                    "parts", List.of(Map.of("text", systemInstruction))
            ));
        }

        List<Map<String, Object>> contents = new ArrayList<>();
        contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", userPrompt))
        ));
        requestPayload.put("contents", contents);

        Map<String, Object> generationConfig = new HashMap<>();
        generationConfig.put("temperature", config.getTemperature() != null ? config.getTemperature() : 0.3);
        generationConfig.put("maxOutputTokens", config.getMaxTokens() != null ? config.getMaxTokens() : 8192);
        generationConfig.put("responseMimeType", "application/json");

        if (config.getThinkingBudget() != null) {
            generationConfig.put("thinkingConfig", Map.of("thinkingBudget", config.getThinkingBudget()));
        } else if (model.contains("2.5") || model.contains("thinking")) {
            generationConfig.put("thinkingConfig", Map.of("thinkingBudget", 1024));
        }

        requestPayload.put("generationConfig", generationConfig);

        try {
            log.debug("Calling Gemini API with model: {}", model);
            String responseBody = restClient.post()
                    .uri(url)
                    .header("x-goog-api-key", config.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestPayload)
                    .retrieve()
                    .body(String.class);

            return extractCandidateText(responseBody);
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden ex) {
            log.error("Gemini API authentication failed: {}", ex.getMessage());
            throw new LlmUnavailableException("Gemini API key is invalid or unauthorized", ex);
        } catch (HttpClientErrorException.TooManyRequests | HttpServerErrorException.ServiceUnavailable ex) {
            // Rate limit or "model is experiencing high demand": a caller may try again or use another model
            log.warn("Gemini model {} busy ({}): {}", model, ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new LlmBusyException("Gemini API error: " + ex.getStatusCode() + " (" + model + ")", ex);
        } catch (HttpClientErrorException | HttpServerErrorException ex) {
            log.error("Gemini API error ({}): {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new LlmUnavailableException("Gemini API error: " + ex.getStatusCode(), ex);
        } catch (ResourceAccessException ex) {
            log.error("Gemini API connection error: {}", ex.getMessage());
            if (ex.getCause() instanceof java.net.SocketTimeoutException
                    || ex.getCause() instanceof java.util.concurrent.TimeoutException
                    || (ex.getMessage() != null && ex.getMessage().toLowerCase().contains("timeout"))) {
                throw new LlmTimeoutException("Gemini API request timed out after " + config.getTimeoutSeconds() + "s", ex);
            }
            throw new LlmUnavailableException("Cannot connect to Gemini API", ex);
        } catch (Exception ex) {
            if (ex instanceof WritingGradingException || ex instanceof LlmTimeoutException || ex instanceof LlmUnavailableException) {
                throw ex;
            }
            log.error("Unexpected error calling Gemini API", ex);
            throw new WritingGradingException("LLM_COMMUNICATION_ERROR", "Unexpected error communicating with Gemini API", ex);
        }
    }

    private String extractCandidateText(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            throw new WritingGradingException("LLM_EMPTY_RESPONSE", "Gemini returned empty response body");
        }

        try {
            JsonNode rootNode = objectMapper.readTree(responseBody);
            JsonNode candidates = rootNode.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                JsonNode promptFeedback = rootNode.path("promptFeedback");
                if (promptFeedback.has("blockReason")) {
                    throw new WritingGradingException("PROMPT_BLOCKED",
                            "Prompt was blocked by Gemini: " + promptFeedback.path("blockReason").asText());
                }
                throw new WritingGradingException("LLM_EMPTY_RESPONSE", "No candidates returned by Gemini");
            }

            JsonNode candidate = candidates.get(0);
            String finishReason = candidate.path("finishReason").asText("");
            if ("MAX_TOKENS".equalsIgnoreCase(finishReason)) {
                log.warn("Gemini output was truncated because maxOutputTokens was reached (finishReason=MAX_TOKENS).");
            }

            JsonNode parts = candidate.path("content").path("parts");
            if (!parts.isArray() || parts.isEmpty()) {
                throw new WritingGradingException("LLM_EMPTY_RESPONSE", "No parts returned in Gemini candidate");
            }

            String text = parts.get(0).path("text").asText();
            if (text == null || text.isBlank()) {
                throw new WritingGradingException("LLM_EMPTY_RESPONSE", "Empty text part returned by Gemini");
            }
            return text;
        } catch (WritingGradingException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to parse Gemini response: {}", responseBody, e);
            throw new WritingGradingException("LLM_MALFORMED_RESPONSE", "Failed to parse Gemini response envelope", e);
        }
    }

    @Override
    public String streamChat(
            String systemInstruction,
            List<ChatMessage> history,
            Consumer<String> onDelta,
            BooleanSupplier cancelled
    ) {
        if (config.getApiKey() == null || config.getApiKey().isBlank()) {
            throw new LlmUnavailableException("Gemini API key is not configured (check GEMINI_API_KEY environment variable)");
        }
        String model = getModelName();
        String url = String.format(GEMINI_STREAM_URL_TEMPLATE, model);

        Map<String, Object> requestPayload = buildNormalizedStreamPayload(model, systemInstruction, history);

        StringBuilder fullReply = new StringBuilder();
        try {
            String bodyJson = objectMapper.writeValueAsString(requestPayload);
            int timeoutSec = config.getTimeoutSeconds() != null ? config.getTimeoutSeconds() : 30;
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(timeoutSec))
                    .header("x-goog-api-key", config.getApiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<InputStream> response = streamingHttpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                try (InputStream errStream = response.body()) {
                    String errBody = new String(errStream.readAllBytes(), StandardCharsets.UTF_8);
                    log.error("Gemini SSE error ({}): {}", response.statusCode(), errBody);
                }
                throw new LlmUnavailableException("Gemini streaming error: HTTP " + response.statusCode());
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (cancelled.getAsBoolean()) {
                        break;
                    }
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String json = line.substring(5).trim();
                    if (json.isEmpty() || "[DONE]".equals(json)) {
                        continue;
                    }
                    String delta = extractStreamDelta(json);
                    if (delta != null && !delta.isEmpty()) {
                        fullReply.append(delta);
                        onDelta.accept(delta);
                    }
                }
            }
            return fullReply.toString();
        } catch (LlmUnavailableException ex) {
            throw ex;
        } catch (Exception ex) {
            if (cancelled.getAsBoolean()) {
                return fullReply.toString();
            }
            log.error("Gemini streaming failed: {}", ex.getMessage());
            throw new LlmUnavailableException("Gemini streaming failed", ex);
        }
    }

    /**
     * Gemini requires {@code contents[0].role == "user"} and strictly alternating {@code user} / {@code model} turns.
     * Leading model messages (e.g. the AI opening greeting) are folded into {@code systemInstruction}, and
     * consecutive turns with the same role (e.g. after barge-in) are merged.
     */
    Map<String, Object> buildNormalizedStreamPayload(
            String model,
            String systemInstruction,
            List<ChatMessage> history
    ) {
        StringBuilder sysBuf = new StringBuilder(systemInstruction != null ? systemInstruction.trim() : "");
        List<ChatMessage> merged = new ArrayList<>();

        if (history != null) {
            for (ChatMessage msg : history) {
                if (msg == null || msg.text() == null || msg.text().isBlank()) {
                    continue;
                }
                String role = ("model".equalsIgnoreCase(msg.role()) || "ai".equalsIgnoreCase(msg.role()))
                        ? "model"
                        : "user";
                String text = msg.text().trim();

                if (merged.isEmpty() && "model".equals(role)) {
                    if (!sysBuf.isEmpty()) {
                        sysBuf.append('\n');
                    }
                    sysBuf.append("Context — you already opened the conversation by saying: ").append(text);
                    continue;
                }
                if (!merged.isEmpty() && merged.get(merged.size() - 1).role().equals(role)) {
                    ChatMessage prev = merged.remove(merged.size() - 1);
                    merged.add(new ChatMessage(role, prev.text() + "\n" + text));
                } else {
                    merged.add(new ChatMessage(role, text));
                }
            }
        }

        if (merged.isEmpty() || !"user".equals(merged.get(merged.size() - 1).role())) {
            merged.add(new ChatMessage("user", "Please continue."));
        }

        List<Map<String, Object>> contents = new ArrayList<>(merged.size());
        for (ChatMessage m : merged) {
            contents.add(Map.of(
                    "role", m.role(),
                    "parts", List.of(Map.of("text", m.text()))
            ));
        }

        Map<String, Object> payload = new HashMap<>();
        if (!sysBuf.isEmpty()) {
            payload.put("systemInstruction", Map.of(
                    "parts", List.of(Map.of("text", sysBuf.toString()))
            ));
        }
        payload.put("contents", contents);

        Map<String, Object> generationConfig = new HashMap<>();
        generationConfig.put("temperature", 0.6);
        generationConfig.put("maxOutputTokens", 450);
        if (model != null && model.contains("2.5-flash")) {
            generationConfig.put("thinkingConfig", Map.of("thinkingBudget", 0));
        }
        payload.put("generationConfig", generationConfig);
        return payload;
    }

    private String extractStreamDelta(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            if (!parts.isArray()) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            for (JsonNode part : parts) {
                if (part.path("thought").asBoolean(false)) {
                    continue;
                }
                String text = part.path("text").asText("");
                if (!text.isEmpty()) {
                    sb.append(text);
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public String getModelName() {
        return config.getModel() != null && !config.getModel().isBlank()
                ? config.getModel()
                : "gemini-3.5-flash-lite";
    }
}
