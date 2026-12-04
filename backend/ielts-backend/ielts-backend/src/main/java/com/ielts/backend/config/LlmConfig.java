package com.ielts.backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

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
    private String model = "gemini-3.5-flash-lite";
    private Double temperature = 0.3;
    private Integer maxTokens = 8192;
    private Integer timeoutSeconds = 60;
    private Integer thinkingBudget = 1024;
    /** Gemini embedding model of the chatbot knowledge base (RAG). */
    private String embeddingModel = "gemini-embedding-001";
    /** Size of the embedding vectors; must match the Neo4j vector index (it is rebuilt when it changes). */
    private Integer embeddingDimensions = 768;
}
