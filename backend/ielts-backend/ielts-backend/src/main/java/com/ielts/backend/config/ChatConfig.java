package com.ielts.backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Chatbot (GraphRAG): retrieval sizes and the message rate limit ({@code app.chat.*}). */
@Configuration
@ConfigurationProperties(prefix = "app.chat")
@Getter
@Setter
public class ChatConfig {

    /** Chunks asked from the vector index. */
    private int topK = 8;
    /** Chunks put in the prompt, after the graph expansion and the ranking. */
    private int contextChunks = 5;
    /** Lowest vector score kept (cosine scaled to 0-1 by Neo4j: 0.5 is unrelated). */
    private double minScore = 0.70;
    /** Bonus of a chunk reached through the learner's errors in the graph. */
    private double graphBonus = 0.05;
    /** Earlier question/answer pairs sent with the question. */
    private int historyTurns = 4;
    private int maxQuestionChars = 1000;
    /** Messages a learner may send per window (saves Gemini calls). */
    private int rateLimitMessages = 20;
    private Duration rateLimitWindow = Duration.ofMinutes(10);
    /** Model of the answers; blank: the grading model ({@code app.llm.model}). */
    private String model;
    /** Tried in order when the model is busy (429/503), so the chat does not stop when one model is overloaded. */
    private List<String> fallbackModels = new ArrayList<>();
    /** Wait before asking a busy model again (once), before the next model. */
    private Duration busyRetryDelay = Duration.ofSeconds(2);
    /**
     * Longest time one message may take, retrieval included. A model call (retry or fallback) is started only when
     * the LLM timeout ({@code app.llm.timeout-seconds}) still fits before it, so the answer comes (or fails) before
     * the frontend gives up (100 s): must stay above the LLM timeout and below the frontend timeout.
     */
    private Duration answerDeadline = Duration.ofSeconds(80);
}
