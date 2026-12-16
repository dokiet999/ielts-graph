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
import java.util.List;

/**
 * Low-level Neo4j client for the Knowledge Graph.
 * With {@link KgVectorClient} (the chunks of the chatbot knowledge base), the only classes that run Cypher queries.
 */
@Component
@RequiredArgsConstructor
public class KgGraphClient {

    private static final Duration QUERY_TIMEOUT = Duration.ofSeconds(5);

    private static final String QUERY_CLASSIFY_ERRORS = """
            MATCH (e:ErrorType) WHERE e.id IN $errors
            RETURN e.id AS id, e.name_vi AS nameVi, e.name_en AS nameEn,
                   EXISTS { (e)-[:AFFECTS]->(:SubSkill)<-[:HAS_SUBSKILL]-(:Criterion {skill: $skill}) } AS validForSkill
            """;

    // KG v1: lessons reach the error through TEACHES (they FIX it too); stretch tasks and model answers are left to
    // the band-up mode, and topic resources (ABOUT) to the topic mode. A Resource made for the other skill
    // (Resource.skill) is left out.
    private static final String QUERY_CANDIDATE_RESOURCES = """
            UNWIND $errors AS errId
            MATCH (e:ErrorType {id: errId})-[:AFFECTS]->(s:SubSkill)<-[:HAS_SUBSKILL]-(c:Criterion {skill: $skill})
            MATCH (r:Resource)
            WHERE EXISTS { (r)-[:PRACTICES|TEACHES]->(:SubSkill)<-[:HAS_SUBSKILL]-(:Criterion {skill: $skill}) }
              AND (EXISTS { (r)-[:FIXES]->(e) } OR EXISTS { (r)-[:PRACTICES]->(s) })
              AND NOT coalesce(r.kind, 'drill') IN ['stretch', 'model']
              AND (r.skill IS NULL OR r.skill = $skill)
            RETURN e.id AS errorId, e.name_vi AS errorNameVi, e.name_en AS errorNameEn,
                   s.id AS subSkillId, s.name_vi AS subSkillNameVi, s.name_en AS subSkillNameEn,
                   c.id AS criterionId, c.name_vi AS criterionNameVi, c.name_en AS criterionNameEn,
                   r.id AS resourceId, r.name_vi AS resourceNameVi, r.name_en AS resourceNameEn,
                   r.resource_type AS resourceType, r.sql_ref AS sqlRef,
                   EXISTS { (r)-[:FIXES]->(e) } AS fixes, EXISTS { (r)-[:PRACTICES|TEACHES]->(s) } AS practicesSubSkill,
                   [(r)-[:SUITABLE_FOR]->(b:BandLevel) | b.value] AS bands,
                   coalesce(r.kind, 'drill') AS kind, coalesce(e.remediable, true) AS remediable
            """;

    private static final String QUERY_AFFECTED_SUBSKILLS = """
            MATCH (e:ErrorType)-[:AFFECTS]->(s:SubSkill)<-[:HAS_SUBSKILL]-(:Criterion {skill: $skill})
            WHERE e.id IN $errors
            RETURN DISTINCT s.id AS id
            ORDER BY id
            """;

    private static final String QUERY_SUBSKILLS_BY_CRITERIA = """
            MATCH (c:Criterion)-[:HAS_SUBSKILL]->(s:SubSkill)
            WHERE c.id IN $criteria
            RETURN DISTINCT s.id AS id
            ORDER BY id
            """;

    private static final String QUERY_SKILL_STRUCTURE = """
            MATCH (c:Criterion {skill: $skill})-[:HAS_SUBSKILL]->(s:SubSkill)
            OPTIONAL MATCH (e:ErrorType)-[:AFFECTS]->(s)
            RETURN c.id AS criterionId, c.name_vi AS criterionNameVi, c.name_en AS criterionNameEn,
                   s.id AS subSkillId, s.name_vi AS subSkillNameVi, s.name_en AS subSkillNameEn,
                   e.id AS errorId, e.name_vi AS errorNameVi, e.name_en AS errorNameEn
            ORDER BY criterionId, subSkillId, errorId
            """;

    private static final String QUERY_SUBSKILL_RESOURCES = """
            MATCH (:Criterion {skill: $skill})-[:HAS_SUBSKILL]->(s:SubSkill)<-[:PRACTICES|TEACHES]-(r:Resource)
            WHERE r.skill IS NULL OR r.skill = $skill
            RETURN DISTINCT s.id AS subSkillId, r.id AS resourceId, r.name_vi AS nameVi, r.name_en AS nameEn,
                   r.sql_ref AS sqlRef,
                   [(r)-[:FIXES]->(e:ErrorType) | e.id] AS fixes,
                   [(r)-[:SUITABLE_FOR]->(b:BandLevel) | b.value] AS bands,
                   coalesce(r.kind, 'drill') AS kind,
                   [(r)-[:ABOUT]->(t:Topic) | t.id] AS topics
            ORDER BY subSkillId, resourceId
            """;

    private static final String QUERY_BAND_DESCRIPTORS = """
            MATCH (c:Criterion {skill: $skill})-[:HAS_DESCRIPTOR]->(d:BandDescriptor)
            RETURN c.id AS criterionId, d.id AS descriptorId, d.band AS band,
                   d.summary_vi AS summaryVi, d.summary_en AS summaryEn,
                   [(d)-[:REQUIRES]->(s:SubSkill) | s.id] AS required
            ORDER BY criterionId, band
            """;

    private static final String QUERY_ERROR_TYPES = """
            MATCH (e:ErrorType)
            RETURN e.id AS id, coalesce(e.remediable, true) AS remediable, e.category AS category
            ORDER BY id
            """;

    private static final String QUERY_TOPIC_RESOURCES = """
            MATCH (r:Resource)-[:ABOUT]->(t:Topic)
            RETURN t.id AS topicId, t.name_vi AS topicNameVi, t.name_en AS topicNameEn, t.category AS topicCategory,
                   r.id AS resourceId, r.name_vi AS nameVi, r.name_en AS nameEn, coalesce(r.kind, 'drill') AS kind,
                   r.sql_ref AS sqlRef, [(r)-[:SUITABLE_FOR]->(b:BandLevel) | b.value] AS bands
            ORDER BY topicId, resourceId
            """;

    private static final String QUERY_PREREQUISITES = """
            MATCH (p:SubSkill)-[:PREREQUISITE_OF]->(s:SubSkill)
            RETURN p.id AS prerequisiteId, s.id AS subSkillId
            ORDER BY subSkillId, prerequisiteId
            """;

    private static final String QUERY_RESOURCE = """
            MATCH (r:Resource {id: $id})
            RETURN r.id AS id, r.name_vi AS nameVi, r.name_en AS nameEn, coalesce(r.kind, 'drill') AS kind,
                   r.sql_ref AS sqlRef, r.skill AS skill, [(r)-[:FIXES]->(e:ErrorType) | e.id] AS fixes
            """;

    // Practice library: every Resource with what it trains. The criteria (and their skill) come from the SubSkills it
    // PRACTICES or TEACHES; a strategy also reaches its skill through the QuestionType it TARGETS.
    private static final String QUERY_LIBRARY = """
            MATCH (r:Resource)
            RETURN r.id AS id, r.name_vi AS nameVi, r.name_en AS nameEn, coalesce(r.kind, 'drill') AS kind,
                   r.sql_ref AS sqlRef, r.skill AS skill,
                   [(r)-[:PRACTICES|TEACHES]->(s:SubSkill) | {id: s.id, nameVi: s.name_vi, nameEn: s.name_en}]
                       AS subSkills,
                   [(r)-[:PRACTICES|TEACHES]->(:SubSkill)<-[:HAS_SUBSKILL]-(c:Criterion)
                       | {id: c.id, nameVi: c.name_vi, nameEn: c.name_en, skill: c.skill}] AS criteria,
                   [(r)-[:TARGETS]->(:QuestionType)<-[:HAS_QUESTION_TYPE]-(k:Skill) | k.id] AS targetSkills,
                   [(r)-[:SUITABLE_FOR]->(b:BandLevel) | b.value] AS bands,
                   [(r)-[:ABOUT]->(t:Topic) | {id: t.id, nameVi: t.name_vi, nameEn: t.name_en}] AS topics,
                   [(r)-[:FIXES]->(e:ErrorType) | {id: e.id, nameVi: e.name_vi, nameEn: e.name_en}] AS fixes
            ORDER BY id
            """;

    private final Driver driver;

    public record ErrorClassification(
            String id,
            String nameVi,
            String nameEn,
            boolean validForSkill
    ) {}

    public record CandidateResourceRow(
            String errorId,
            String errorNameVi,
            String errorNameEn,
            String subSkillId,
            String subSkillNameVi,
            String subSkillNameEn,
            String criterionId,
            String criterionNameVi,
            String criterionNameEn,
            String resourceId,
            String resourceNameVi,
            String resourceNameEn,
            String resourceType,
            String sqlRef,
            boolean fixes,
            boolean practicesSubSkill,
            List<Integer> bands,
            /* KG v1: Resource kind (lesson, drill, strategy, ...) and whether the error is remediable by a drill */
            String kind,
            boolean errorRemediable
    ) {
        /** A v0 row: a drill for a remediable error. */
        public CandidateResourceRow(String errorId, String errorNameVi, String errorNameEn, String subSkillId,
                                    String subSkillNameVi, String subSkillNameEn, String criterionId,
                                    String criterionNameVi, String criterionNameEn, String resourceId,
                                    String resourceNameVi, String resourceNameEn, String resourceType, String sqlRef,
                                    boolean fixes, boolean practicesSubSkill, List<Integer> bands) {
            this(errorId, errorNameVi, errorNameEn, subSkillId, subSkillNameVi, subSkillNameEn, criterionId,
                    criterionNameVi, criterionNameEn, resourceId, resourceNameVi, resourceNameEn, resourceType, sqlRef,
                    fixes, practicesSubSkill, bands, "drill", true);
        }
    }

    /** One Criterion - SubSkill - ErrorType path of a skill; the error fields are null for a SubSkill without ErrorType. */
    public record SkillStructureRow(
            String criterionId,
            String criterionNameVi,
            String criterionNameEn,
            String subSkillId,
            String subSkillNameVi,
            String subSkillNameEn,
            String errorId,
            String errorNameVi,
            String errorNameEn
    ) {}

    /**
     * A Resource that PRACTICES or TEACHES a SubSkill of the skill, with the ErrorTypes it FIXES, its bands, its kind
     * and its Topics (KG v1).
     */
    public record SubSkillResourceRow(
            String subSkillId,
            String resourceId,
            String nameVi,
            String nameEn,
            String sqlRef,
            List<String> fixes,
            List<Integer> bands,
            String kind,
            List<String> topics
    ) {
        /** A v0 row: a drill without topic. */
        public SubSkillResourceRow(String subSkillId, String resourceId, String nameVi, String nameEn, String sqlRef,
                                   List<String> fixes, List<Integer> bands) {
            this(subSkillId, resourceId, nameVi, nameEn, sqlRef, fixes, bands, "drill", List.of());
        }
    }

    /** {@code prerequisiteId} should be mastered before {@code subSkillId} (PREREQUISITE_OF). */
    public record PrerequisiteRow(String prerequisiteId, String subSkillId) {}

    /** KG v1: what a criterion needs at one band (BandDescriptor and the SubSkills it REQUIRES). */
    public record BandDescriptorRow(String criterionId, String descriptorId, int band, String summaryVi,
                                    String summaryEn, List<String> required) {}

    /** KG v1: properties of an ErrorType used by the recommender. */
    public record ErrorTypeRow(String id, boolean remediable, String category) {}

    /** KG v1: a Resource ABOUT a Topic. */
    public record TopicResourceRow(String topicId, String topicNameVi, String topicNameEn, String topicCategory,
                                   String resourceId, String nameVi, String nameEn, String kind, String sqlRef,
                                   List<Integer> bands) {}

    /** One Resource node, with the ErrorTypes it FIXES ({@code skill} is null for a Resource of both skills). */
    public record ResourceRow(String id, String nameVi, String nameEn, String kind, String sqlRef, String skill,
                              List<String> fixes) {}

    /** A node seen from a Resource (SubSkill, Topic, ErrorType). */
    public record NodeRow(String id, String nameVi, String nameEn) {}

    /** A Criterion with its skill (SKILL_W, SKILL_S). */
    public record CriterionRow(String id, String nameVi, String nameEn, String skill) {}

    /** Practice library: a Resource with what it trains (lists may repeat a node, callers deduplicate). */
    public record LibraryResourceRow(String id, String nameVi, String nameEn, String kind, String sqlRef, String skill,
                                     List<NodeRow> subSkills, List<CriterionRow> criteria, List<String> targetSkills,
                                     List<Integer> bands, List<NodeRow> topics, List<NodeRow> fixes) {}

    private static NodeRow nodeRow(Value v) {
        return new NodeRow(v.get("id").asString(), v.get("nameVi").asString(null), v.get("nameEn").asString(null));
    }

    /** Every Resource of the KG, for the practice library. */
    public List<LibraryResourceRow> findLibraryResources() {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(QUERY_LIBRARY).list(record -> new LibraryResourceRow(
                    record.get("id").asString(),
                    record.get("nameVi").asString(null),
                    record.get("nameEn").asString(null),
                    record.get("kind").asString("drill"),
                    record.get("sqlRef").asString(null),
                    record.get("skill").asString(null),
                    record.get("subSkills").asList(KgGraphClient::nodeRow),
                    record.get("criteria").asList(v -> new CriterionRow(v.get("id").asString(),
                            v.get("nameVi").asString(null), v.get("nameEn").asString(null),
                            v.get("skill").asString(null))),
                    record.get("targetSkills").asList(Value::asString),
                    record.get("bands").asList(Value::asInt),
                    record.get("topics").asList(KgGraphClient::nodeRow),
                    record.get("fixes").asList(KgGraphClient::nodeRow)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /** The Resource with this id, or null when the KG has no such Resource. */
    public ResourceRow findResource(String resourceId) {
        if (resourceId == null || resourceId.isBlank()) {
            return null;
        }
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            List<ResourceRow> rows = session.executeRead(tx -> tx.run(
                    QUERY_RESOURCE,
                    Values.parameters("id", resourceId)
            ).list(record -> new ResourceRow(
                    record.get("id").asString(),
                    record.get("nameVi").asString(null),
                    record.get("nameEn").asString(null),
                    record.get("kind").asString("drill"),
                    record.get("sqlRef").asString(null),
                    record.get("skill").asString(null),
                    record.get("fixes").asList(Value::asString)
            )), txConfig);
            return rows.isEmpty() ? null : rows.get(0);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    public List<ErrorClassification> classifyErrors(String skill, List<String> errors) {
        if (errors == null || errors.isEmpty()) {
            return List.of();
        }
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(
                    QUERY_CLASSIFY_ERRORS,
                    Values.parameters("skill", skill, "errors", errors)
            ).list(record -> new ErrorClassification(
                    record.get("id").asString(),
                    record.get("nameVi").asString(null),
                    record.get("nameEn").asString(null),
                    record.get("validForSkill").asBoolean(false)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    public List<CandidateResourceRow> findCandidateResources(String skill, List<String> errors) {
        if (errors == null || errors.isEmpty()) {
            return List.of();
        }
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(
                    QUERY_CANDIDATE_RESOURCES,
                    Values.parameters("skill", skill, "errors", errors)
            ).list(record -> new CandidateResourceRow(
                    record.get("errorId").asString(),
                    record.get("errorNameVi").asString(null),
                    record.get("errorNameEn").asString(null),
                    record.get("subSkillId").asString(),
                    record.get("subSkillNameVi").asString(null),
                    record.get("subSkillNameEn").asString(null),
                    record.get("criterionId").asString(),
                    record.get("criterionNameVi").asString(null),
                    record.get("criterionNameEn").asString(null),
                    record.get("resourceId").asString(),
                    record.get("resourceNameVi").asString(null),
                    record.get("resourceNameEn").asString(null),
                    record.get("resourceType").asString(null),
                    record.get("sqlRef").asString(null),
                    record.get("fixes").asBoolean(false),
                    record.get("practicesSubSkill").asBoolean(false),
                    record.get("bands").asList(Value::asInt),
                    record.get("kind").asString("drill"),
                    record.get("remediable").asBoolean(true)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * Query 1 (W6): SubSkills affected by the given ErrorTypes, restricted to the skill being graded.
     */
    public List<String> findAffectedSubSkills(String skill, List<String> errors) {
        if (skill == null || skill.isBlank() || errors == null || errors.isEmpty()) {
            return List.of();
        }
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(
                    QUERY_AFFECTED_SUBSKILLS,
                    Values.parameters("skill", skill, "errors", errors)
            ).list(record -> record.get("id").asString()), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * Query 2 (W6): SubSkills belonging to the given graded Criteria.
     */
    public List<String> findSubSkillsByCriteria(List<String> criteria) {
        if (criteria == null || criteria.isEmpty()) {
            return List.of();
        }
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(
                    QUERY_SUBSKILLS_BY_CRITERIA,
                    Values.parameters("criteria", criteria)
            ).list(record -> record.get("id").asString()), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * Personalization (W7): every Criterion, SubSkill and ErrorType of a skill (SKILL_W or SKILL_S).
     */
    public List<SkillStructureRow> findSkillStructure(String skill) {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(
                    QUERY_SKILL_STRUCTURE,
                    Values.parameters("skill", skill)
            ).list(record -> new SkillStructureRow(
                    record.get("criterionId").asString(),
                    record.get("criterionNameVi").asString(null),
                    record.get("criterionNameEn").asString(null),
                    record.get("subSkillId").asString(),
                    record.get("subSkillNameVi").asString(null),
                    record.get("subSkillNameEn").asString(null),
                    record.get("errorId").asString(null),
                    record.get("errorNameVi").asString(null),
                    record.get("errorNameEn").asString(null)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * Personalization (W7): the practice Resources of the SubSkills of a skill.
     */
    public List<SubSkillResourceRow> findSubSkillResources(String skill) {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(
                    QUERY_SUBSKILL_RESOURCES,
                    Values.parameters("skill", skill)
            ).list(record -> new SubSkillResourceRow(
                    record.get("subSkillId").asString(),
                    record.get("resourceId").asString(),
                    record.get("nameVi").asString(null),
                    record.get("nameEn").asString(null),
                    record.get("sqlRef").asString(null),
                    record.get("fixes").asList(Value::asString),
                    record.get("bands").asList(Value::asInt),
                    record.get("kind").asString("drill"),
                    record.get("topics").asList(Value::asString)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * KG v1: the BandDescriptors of the criteria of a skill, with the SubSkills each one REQUIRES.
     */
    public List<BandDescriptorRow> findBandDescriptors(String skill) {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(
                    QUERY_BAND_DESCRIPTORS,
                    Values.parameters("skill", skill)
            ).list(record -> new BandDescriptorRow(
                    record.get("criterionId").asString(),
                    record.get("descriptorId").asString(),
                    record.get("band").asInt(),
                    record.get("summaryVi").asString(null),
                    record.get("summaryEn").asString(null),
                    record.get("required").asList(Value::asString)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * KG v1: remediable and category of every ErrorType.
     */
    public List<ErrorTypeRow> findErrorTypes() {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(QUERY_ERROR_TYPES).list(record -> new ErrorTypeRow(
                    record.get("id").asString(),
                    record.get("remediable").asBoolean(true),
                    record.get("category").asString(null)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * KG v1: every Resource ABOUT a Topic (topic word lists, topic drills, model answers).
     */
    public List<TopicResourceRow> findTopicResources() {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(QUERY_TOPIC_RESOURCES).list(record -> new TopicResourceRow(
                    record.get("topicId").asString(),
                    record.get("topicNameVi").asString(null),
                    record.get("topicNameEn").asString(null),
                    record.get("topicCategory").asString(null),
                    record.get("resourceId").asString(),
                    record.get("nameVi").asString(null),
                    record.get("nameEn").asString(null),
                    record.get("kind").asString("drill"),
                    record.get("sqlRef").asString(null),
                    record.get("bands").asList(Value::asInt)
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }

    /**
     * Personalization (W7): all PREREQUISITE_OF relationships between SubSkills.
     */
    public List<PrerequisiteRow> findPrerequisites() {
        TransactionConfig txConfig = TransactionConfig.builder().withTimeout(QUERY_TIMEOUT).build();
        try (Session session = driver.session()) {
            return session.executeRead(tx -> tx.run(QUERY_PREREQUISITES).list(record -> new PrerequisiteRow(
                    record.get("prerequisiteId").asString(),
                    record.get("subSkillId").asString()
            )), txConfig);
        } catch (Exception e) {
            throw new KgUnavailableException("Knowledge graph query failed", e);
        }
    }
}
