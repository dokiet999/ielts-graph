package com.ielts.backend.service.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.LlmConfig;
import com.ielts.backend.exception.customException.LlmQuotaExhaustedException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiLlmClientKeyRotationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static String okEnvelope(String text) {
        return """
                {"candidates":[{"content":{"parts":[{"text":"%s"}]}}]}
                """.formatted(text);
    }

    private LlmConfig config(List<String> keys, String model, List<String> fallbacks) {
        LlmConfig cfg = new LlmConfig();
        cfg.setApiKeys(keys);
        cfg.setModel(model);
        cfg.setFallbackModels(fallbacks);
        cfg.setTimeoutSeconds(10);
        return cfg;
    }

    @Test
    void rotatesToBackupKeyWhenPrimaryKeyExhaustsQuota() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiLlmClient client = new GeminiLlmClient(
                config(List.of("key-one-1111", "key-two-2222"), "gemini-3.5-flash-lite", List.of()),
                objectMapper,
                builder);

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "key-one-1111"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"GenerateRequestsPerDayPerProjectPerModel exceeded\"}}"));

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "key-two-2222"))
                .andRespond(withSuccess(okEnvelope("graded-by-key-2"), MediaType.APPLICATION_JSON));

        String result = client.chat("sys", "essay");
        assertThat(result).isEqualTo("graded-by-key-2");
        server.verify();
    }

    @Test
    void skipsCooledDownInvalidKeyOnSubsequentCalls() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiLlmClient client = new GeminiLlmClient(
                config(List.of("bad-key-0000", "good-key-9999"), "gemini-3.5-flash-lite", List.of()),
                objectMapper,
                builder);

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(header("x-goog-api-key", "bad-key-0000"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"API key not valid. Please pass a valid API key.\",\"details\":[{\"reason\":\"API_KEY_INVALID\"}]}}"));

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(header("x-goog-api-key", "good-key-9999"))
                .andRespond(withSuccess(okEnvelope("ok-1"), MediaType.APPLICATION_JSON));

        // Second call: bad-key-0000 is in cooldown so only good-key-9999 is called
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(header("x-goog-api-key", "good-key-9999"))
                .andRespond(withSuccess(okEnvelope("ok-2"), MediaType.APPLICATION_JSON));

        assertThat(client.chat("sys", "u1")).isEqualTo("ok-1");
        assertThat(client.chat("sys", "u2")).isEqualTo("ok-2");
        server.verify();
    }

    @Test
    void fallsBackToSecondaryModelWhenPrimaryModelExhaustedAcrossAllKeys() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiLlmClient client = new GeminiLlmClient(
                config(List.of("key-one-1111"), "gemini-3.5-flash-lite", List.of("gemini-2.5-flash")),
                objectMapper,
                builder);

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(header("x-goog-api-key", "key-one-1111"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"Quota exceeded perDay\"}}"));

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andExpect(header("x-goog-api-key", "key-one-1111"))
                .andRespond(withSuccess(okEnvelope("fallback-model-ok"), MediaType.APPLICATION_JSON));

        assertThat(client.chat("sys", "essay")).isEqualTo("fallback-model-ok");
        server.verify();
    }

    @Test
    void throwsQuotaExhaustedExceptionWhenAllKeysAndModelsFail_withoutLeakingRawKeys() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String secretKey = "AIzaSySecretKey123456";
        GeminiLlmClient client = new GeminiLlmClient(
                config(List.of(secretKey), "gemini-3.5-flash-lite", List.of("gemini-2.5-flash")),
                objectMapper,
                builder);

        server.expect(times(1), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"Quota exceeded\"}}"));

        server.expect(times(1), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"Quota exceeded\"}}"));

        assertThatThrownBy(() -> client.chat("sys", "essay"))
                .isInstanceOf(LlmQuotaExhaustedException.class)
                .satisfies(ex -> {
                    LlmQuotaExhaustedException qex = (LlmQuotaExhaustedException) ex;
                    assertThat(qex.getCode()).isEqualTo(LlmQuotaExhaustedException.QUOTA_EXHAUSTED);
                    assertThat(qex.getMessage()).doesNotContain(secretKey);
                });
        server.verify();
    }
}
