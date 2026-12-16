package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/** Result of indexing the chatbot knowledge base (POST /api/admin/chat/reindex). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeIngestResponse {

    private String embeddingModel;
    private int dimensions;
    /** Chunks read from the sources. */
    private int total;
    /** New or changed chunks, embedded in this run. */
    private int embedded;
    /** Chunks whose text did not change: kept without calling the embedding API. */
    private int unchanged;
    /** Chunks whose source is gone, deleted from Neo4j. */
    private int deleted;
    /** True when the vector index was created or rebuilt (first run, or a new vector size). */
    private boolean indexRebuilt;
    /** Chunks per source type (LESSON, TOPIC_LESSON, MODEL_ANSWER, BAND_DESCRIPTOR, RUBRIC). */
    private Map<String, Integer> bySource;
    private long durationMs;
}
