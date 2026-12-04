package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** One chunk found by a vector search of the knowledge base (GET /api/admin/chat/search). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeSearchHitResponse {

    private String id;
    private String sourceType;
    private String sourceId;
    private String title;
    private String text;
    /** Cosine similarity scaled to 0-1 by Neo4j (1 = same direction). */
    private double score;
    /** KG nodes the chunk describes. */
    private List<String> links;
}
