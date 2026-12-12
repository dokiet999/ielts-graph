package com.ielts.backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Configuration properties for LLM integration (Gemini, etc.).
 */
@Configuration
@ConfigurationProperties(prefix = "app.llm")
@Getter
@Setter
public class LlmConfig {

    private String provider = "gemini";
    private String apiKey;
    private List<String> apiKeys = new ArrayList<>();
    private String model = "gemini-3.5-flash-lite";
    private List<String> fallbackModels = new ArrayList<>();
    private Double temperature = 0.3;
    private Integer maxTokens = 8192;
    private Integer timeoutSeconds = 60;
    private Integer thinkingBudget = 1024;
    /** Gemini embedding model of the chatbot knowledge base (RAG). */
    private String embeddingModel = "gemini-embedding-001";
    /** Size of the embedding vectors; must match the Neo4j vector index (it is rebuilt when it changes). */
    private Integer embeddingDimensions = 768;

    /**
     * Merges {@code app.llm.api-keys} and {@code app.llm.api-key} (splitting comma-separated entries),
     * preserving order and removing blanks/duplicates.
     */
    public List<String> resolvedApiKeys() {
        LinkedHashSet<String> resolved = new LinkedHashSet<>();
        addSplitKeys(resolved, apiKey);
        if (apiKeys != null) {
            for (String entry : apiKeys) {
                addSplitKeys(resolved, entry);
            }
        }
        return List.copyOf(resolved);
    }

    /** Primary model followed by configured fallback models, deduplicated in order. */
    public List<String> resolvedGradingModels() {
        LinkedHashSet<String> resolved = new LinkedHashSet<>();
        if (model != null && !model.isBlank()) {
            resolved.add(model.trim());
        }
        if (fallbackModels != null) {
            for (String entry : fallbackModels) {
                if (entry == null) {
                    continue;
                }
                for (String part : entry.split(",")) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) {
                        resolved.add(trimmed);
                    }
                }
            }
        }
        return List.copyOf(resolved);
    }

    private static void addSplitKeys(LinkedHashSet<String> target, String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                target.add(trimmed);
            }
        }
    }
}
