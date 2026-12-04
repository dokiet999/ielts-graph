package com.ielts.backend.service.kg;

import com.ielts.backend.exception.customException.KgUnavailableException;
import lombok.RequiredArgsConstructor;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;
import org.neo4j.driver.TransactionConfig;
import org.neo4j.driver.Value;
import org.neo4j.driver.Values;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cypher of the chatbot knowledge base (RAG): {@code (:Chunk)} nodes with an embedding in the vector index
 * {@value #INDEX}, linked to the KG nodes they describe by {@code [:DESCRIBES]}. The rest of the graph is read by
 * {@link KgGraphClient}.
 */
@Component
@RequiredArgsConstructor
public class KgVectorClient {

    public static final String INDEX = "chunk_embedding";
    private static final Duration QUERY_TIMEOUT = Duration.ofSeconds(10);
    /** Lowest number of candidates asked from the vector index for a search. */
    static final int MIN_CANDIDATES = 100;
    private static final Duration WRITE_TIMEOUT = Duration.ofSeconds(60);

    private static final String QUERY_INDEX_DIMENSIONS = """
            SHOW VECTOR INDEXES YIELD name, options WHERE name = $name
            RETURN options.indexConfig['vector.dimensions'] AS dims
            """;

    private static final String CREATE_CONSTRAINT =
            "CREATE CONSTRAINT chunk_id IF NOT EXISTS FOR (c:Chunk) REQUIRE c.id IS UNIQUE";

    private static final String QUERY_HASHES = "MATCH (c:Chunk) RETURN c.id AS id, c.hash AS hash";

    private static final String UPSERT = """
            UNWIND $rows AS row
            MERGE (c:Chunk {id: row.id})
            SET c.title = row.title, c.text = row.text, c.source_type = row.sourceType,
                c.source_id = row.sourceId, c.hash = row.hash, c.model = row.model, c.updated_at = datetime()
            WITH c, row
            CALL db.create.setNodeVectorProperty(c, 'embedding', row.embedding)
            """;

    // The links are written again on every run: the KG edges can change without the text changing
    private static final String RELINK = """
            UNWIND $rows AS row
            MATCH (c:Chunk {id: row.id})
            OPTIONAL MATCH (c)-[old:DESCRIBES]->()
            DELETE old
            WITH DISTINCT c, row
            UNWIND row.links AS link
            MATCH (n {id: link}) WHERE NOT n:Chunk
            MERGE (c)-[:DESCRIBES]->(n)
            """;

    private static final String DELETE_STALE = """
            MATCH (c:Chunk) WHERE NOT c.id IN $ids
            DETACH DELETE c
            RETURN count(*) AS deleted
            """;

    // The vector index is approximate (HNSW): asked for only k nodes it can miss the best one (seen with k=5 on
    // 144 chunks). It is asked for many candidates, then the exact top k is kept.
    private static final String SEARCH = """
            CALL db.index.vector.queryNodes($index, $candidates, $vector) YIELD node, score
            WITH node, score ORDER BY score DESC LIMIT $k
            RETURN node.id AS id, node.title AS title, node.text AS text, node.source_type AS sourceType,
                   node.source_id AS sourceId, score, [(node)-[:DESCRIBES]->(n) | n.id] AS links
            """;

    // GraphRAG: the chunks linked to the learner's errors and SubSkills (or named), scored against the question
    private static final String SEARCH_LINKED = """
            MATCH (c:Chunk)
            WHERE c.id IN $chunkIds OR EXISTS { MATCH (c)-[:DESCRIBES]->(n) WHERE n.id IN $nodeIds }
            WITH c, vector.similarity.cosine(c.embedding, $vector) AS score
            ORDER BY score DESC
            LIMIT $limit
            RETURN c.id AS id, c.title AS title, c.text AS text, c.source_type AS sourceType,
                   c.source_id AS sourceId, score, [(c)-[:DESCRIBES]->(n) | n.id] AS links
            """;

    private final Driver driver;

    /** A chunk to write, with its embedding. */
    public record ChunkWrite(String id, String title, String text, String sourceType, String sourceId, String hash,
                             String model, float[] embedding) {}

    /** The KG node ids a chunk describes. */
    public record ChunkLinks(String id, List<String> links) {}

    /** A chunk found by vector search; {@code score} is the cosine similarity scaled to 0-1 by Neo4j. */
    public record ChunkHit(String id, String title, String text, String sourceType, String sourceId, double score,
                           List<String> links) {}

    /**
     * The unique id constraint and the vector index. An index of another size (a new embedding model) is dropped
     * and created again; the chunks are then embedded again because their hash includes the size.
     *
     * @return true when the index was created or rebuilt
     */
    public boolean ensureSchema(int dimensions) {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            session.run(CREATE_CONSTRAINT, txConfig).consume();
            List<Integer> existing = session.run(QUERY_INDEX_DIMENSIONS, Map.<String, Object>of("name", INDEX), txConfig)
                    .list(r -> r.get("dims").isNull() ? -1 : r.get("dims").asInt());
            if (!existing.isEmpty() && existing.get(0) == dimensions) {
                return false;
            }
            if (!existing.isEmpty()) {
                session.run("DROP INDEX " + INDEX, txConfig).consume();
            }
            // Index options do not take parameters: the size is an int, so formatting it is safe
            session.run(String.format("""
                    CREATE VECTOR INDEX %s IF NOT EXISTS FOR (c:Chunk) ON (c.embedding)
                    OPTIONS {indexConfig: {`vector.dimensions`: %d, `vector.similarity_function`: 'cosine'}}
                    """, INDEX, dimensions), txConfig).consume();
            session.run("CALL db.awaitIndexes(60)", txConfig).consume();
            return true;
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /** Content hash of every stored chunk, by id. */
    public Map<String, String> chunkHashes() {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            Map<String, String> hashes = new HashMap<>();
            session.executeRead(tx -> tx.run(QUERY_HASHES).list(r -> r), txConfig)
                    .forEach(r -> hashes.put(r.get("id").asString(), r.get("hash").asString(null)));
            return hashes;
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    public void upsertChunks(List<ChunkWrite> chunks) {
        if (chunks.isEmpty()) {
            return;
        }
        List<Map<String, Object>> rows = new ArrayList<>(chunks.size());
        for (ChunkWrite c : chunks) {
            Map<String, Object> row = new HashMap<>();
            row.put("id", c.id());
            row.put("title", c.title());
            row.put("text", c.text());
            row.put("sourceType", c.sourceType());
            row.put("sourceId", c.sourceId());
            row.put("hash", c.hash());
            row.put("model", c.model());
            row.put("embedding", toList(c.embedding()));
            rows.add(row);
        }
        write(UPSERT, Values.parameters("rows", rows));
    }

    public void relink(List<ChunkLinks> chunks) {
        if (chunks.isEmpty()) {
            return;
        }
        List<Map<String, Object>> rows = chunks.stream()
                .map(c -> Map.<String, Object>of("id", c.id(), "links", c.links()))
                .toList();
        write(RELINK, Values.parameters("rows", rows));
    }

    /** Deletes the chunks whose source is gone; returns how many. */
    public int deleteChunksExcept(Collection<String> ids) {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(WRITE_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeWrite(tx -> tx.run(DELETE_STALE, Values.parameters("ids", List.copyOf(ids)))
                    .single().get("deleted").asInt(), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /** The {@code k} chunks closest to the vector, best first. */
    public List<ChunkHit> search(float[] vector, int k) {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(SEARCH,
                    Values.parameters("index", INDEX, "k", k, "candidates", Math.max(MIN_CANDIDATES, k * 10),
                            "vector", toList(vector))
            ).list(r -> new ChunkHit(
                    r.get("id").asString(),
                    r.get("title").asString(null),
                    r.get("text").asString(null),
                    r.get("sourceType").asString(null),
                    r.get("sourceId").asString(null),
                    r.get("score").asDouble(),
                    r.get("links").asList(Value::asString)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * Graph expansion of a search: the chunks that describe one of {@code nodeIds} (an error, a SubSkill...) or
     * whose id is in {@code chunkIds} (the descriptor of the band aimed at), best match to the question first.
     */
    public List<ChunkHit> searchLinked(float[] vector, Collection<String> nodeIds, Collection<String> chunkIds,
                                       int limit) {
        if ((nodeIds == null || nodeIds.isEmpty()) && (chunkIds == null || chunkIds.isEmpty())) {
            return List.of();
        }
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(SEARCH_LINKED, Values.parameters(
                    "vector", toList(vector),
                    "nodeIds", nodeIds == null ? List.of() : List.copyOf(nodeIds),
                    "chunkIds", chunkIds == null ? List.of() : List.copyOf(chunkIds),
                    "limit", limit)
            ).list(r -> new ChunkHit(
                    r.get("id").asString(),
                    r.get("title").asString(null),
                    r.get("text").asString(null),
                    r.get("sourceType").asString(null),
                    r.get("sourceId").asString(null),
                    r.get("score").asDouble(),
                    r.get("links").asList(Value::asString)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    private void write(String query, Value parameters) {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(WRITE_TIMEOUT).build();
        try (Session session = driver.session()) {
            session.executeWriteWithoutResult(tx -> tx.run(query, parameters).consume(), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    private static List<Double> toList(float[] vector) {
        List<Double> values = new ArrayList<>(vector.length);
        for (float v : vector) {
            values.add((double) v);
        }
        return values;
    }
}
