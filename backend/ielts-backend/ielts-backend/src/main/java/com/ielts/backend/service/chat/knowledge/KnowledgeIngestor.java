package com.ielts.backend.service.chat.knowledge;

import com.ielts.backend.dto.response.KnowledgeIngestResponse;
import com.ielts.backend.dto.response.KnowledgeSearchHitResponse;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.service.kg.KgVectorClient;
import com.ielts.backend.service.kg.KgVectorClient.ChunkLinks;
import com.ielts.backend.service.kg.KgVectorClient.ChunkWrite;
import com.ielts.backend.service.llm.EmbeddingClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Builds the chatbot knowledge base in Neo4j (RAG, phase 1): reads the chunks, embeds the new or changed ones,
 * links every chunk to the KG nodes it describes and deletes the chunks whose source is gone. Safe to run again:
 * an unchanged chunk costs no embedding call.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeIngestor {

    /** Chunks embedded and stored together (about 6,000 tokens, under a free key's per-minute limit). */
    static final int EMBED_BATCH = 20;
    static final int MAX_QUERY_CHARS = 500;
    static final int MAX_K = 20;

    private final KnowledgeSourceReader sourceReader;
    private final EmbeddingClient embeddingClient;
    private final KgVectorClient vectorClient;

    /** One run at a time: two runs would embed the same chunks twice. */
    public synchronized KnowledgeIngestResponse reindex() {
        long start = System.currentTimeMillis();
        String model = embeddingClient.getModelName();
        int dimensions = embeddingClient.dimensions();

        List<KnowledgeChunk> chunks = sourceReader.readAll();
        boolean rebuilt = vectorClient.ensureSchema(dimensions);
        Map<String, String> stored = vectorClient.chunkHashes();

        List<KnowledgeChunk> changed = new ArrayList<>();
        List<String> hashes = new ArrayList<>();
        for (KnowledgeChunk chunk : chunks) {
            String hash = KnowledgeChunker.hash(model, dimensions, chunk.title(), chunk.text());
            if (!Objects.equals(stored.get(chunk.id()), hash)) {
                changed.add(chunk);
                hashes.add(hash);
            }
        }

        // Stored batch by batch: if the embedding API stops (rate limit), the next run only does the rest
        for (int from = 0; from < changed.size(); from += EMBED_BATCH) {
            int to = Math.min(from + EMBED_BATCH, changed.size());
            List<KnowledgeChunk> batch = changed.subList(from, to);
            List<float[]> vectors = embeddingClient.embedDocuments(batch.stream()
                    .map(c -> new EmbeddingClient.Document(c.title(), c.text()))
                    .toList());
            List<ChunkWrite> writes = new ArrayList<>(batch.size());
            for (int i = 0; i < batch.size(); i++) {
                KnowledgeChunk c = batch.get(i);
                writes.add(new ChunkWrite(c.id(), c.title(), c.text(), c.sourceType(), c.sourceId(),
                        hashes.get(from + i), model, vectors.get(i)));
            }
            vectorClient.upsertChunks(writes);
            log.info("Knowledge base: embedded {}/{} changed chunks", to, changed.size());
        }
        vectorClient.relink(chunks.stream().map(c -> new ChunkLinks(c.id(), c.links())).toList());
        int deleted = vectorClient.deleteChunksExcept(chunks.stream().map(KnowledgeChunk::id).toList());

        Map<String, Integer> bySource = new TreeMap<>();
        chunks.forEach(c -> bySource.merge(c.sourceType(), 1, Integer::sum));
        KnowledgeIngestResponse report = KnowledgeIngestResponse.builder()
                .embeddingModel(model)
                .dimensions(dimensions)
                .total(chunks.size())
                .embedded(changed.size())
                .unchanged(chunks.size() - changed.size())
                .deleted(deleted)
                .indexRebuilt(rebuilt)
                .bySource(bySource)
                .durationMs(System.currentTimeMillis() - start)
                .build();
        log.info("Knowledge base indexed: {} chunks, {} embedded, {} unchanged, {} deleted", report.getTotal(),
                report.getEmbedded(), report.getUnchanged(), report.getDeleted());
        return report;
    }

    /** Vector search only (no graph expansion yet): to check the index from the admin API. */
    public List<KnowledgeSearchHitResponse> search(String query, Integer k) {
        if (query == null || query.isBlank()) {
            throw new BadRequestException("CHAT_INVALID_QUERY", "Parameter 'q' must not be blank");
        }
        if (query.length() > MAX_QUERY_CHARS) {
            throw new BadRequestException("CHAT_INVALID_QUERY",
                    "Parameter 'q' must be at most " + MAX_QUERY_CHARS + " characters");
        }
        int limit = k == null ? 5 : k;
        if (limit < 1 || limit > MAX_K) {
            throw new BadRequestException("CHAT_INVALID_QUERY", "Parameter 'k' must be between 1 and " + MAX_K);
        }
        float[] vector = embeddingClient.embedQuery(query.strip());
        return vectorClient.search(vector, limit).stream()
                .map(hit -> KnowledgeSearchHitResponse.builder()
                        .id(hit.id())
                        .sourceType(hit.sourceType())
                        .sourceId(hit.sourceId())
                        .title(hit.title())
                        .text(hit.text())
                        .score(hit.score())
                        .links(hit.links())
                        .build())
                .toList();
    }
}
