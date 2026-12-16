package com.ielts.backend.service.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.LlmConfig;
import com.ielts.backend.service.llm.LlmClient.ChatMessage;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GeminiLlmClientStreamTest {

    @SuppressWarnings("unchecked")
    @Test
    void buildNormalizedStreamPayload_foldsOpeningModelTurn_andMergesConsecutiveUserTurns() {
        LlmConfig cfg = new LlmConfig();
        cfg.setModel("gemini-3.5-flash-lite");
        GeminiLlmClient client = new GeminiLlmClient(cfg, new ObjectMapper());

        List<ChatMessage> history = List.of(
                new ChatMessage("model", "Welcome to Kensington Garden Hotel!"),
                new ChatMessage("user", "Hi, I have a reservation."),
                new ChatMessage("user", "Under the name Minh.")
        );

        Map<String, Object> payload = client.buildNormalizedStreamPayload(
                "gemini-3.5-flash-lite",
                "You are Emma.",
                history
        );

        Map<String, Object> sys = (Map<String, Object>) payload.get("systemInstruction");
        List<Map<String, Object>> sysParts = (List<Map<String, Object>>) sys.get("parts");
        assertThat((String) sysParts.get(0).get("text"))
                .contains("You are Emma.")
                .contains("Welcome to Kensington Garden Hotel!");

        List<Map<String, Object>> contents = (List<Map<String, Object>>) payload.get("contents");
        assertThat(contents).hasSize(1);
        assertThat(contents.get(0).get("role")).isEqualTo("user");
        List<Map<String, Object>> userParts = (List<Map<String, Object>>) contents.get(0).get("parts");
        assertThat((String) userParts.get(0).get("text"))
                .isEqualTo("Hi, I have a reservation.\nUnder the name Minh.");

        Map<String, Object> genCfg = (Map<String, Object>) payload.get("generationConfig");
        assertThat(genCfg).doesNotContainKey("thinkingConfig");
    }

    @SuppressWarnings("unchecked")
    @Test
    void buildNormalizedStreamPayload_setsZeroThinkingBudgetOnlyOnGemini25Flash() {
        GeminiLlmClient client = new GeminiLlmClient(new LlmConfig(), new ObjectMapper());
        Map<String, Object> payload = client.buildNormalizedStreamPayload(
                "gemini-2.5-flash",
                "System",
                List.of(new ChatMessage("user", "Hello"))
        );
        Map<String, Object> genCfg = (Map<String, Object>) payload.get("generationConfig");
        assertThat(genCfg.get("thinkingConfig")).isEqualTo(Map.of("thinkingBudget", 0));
    }
}
