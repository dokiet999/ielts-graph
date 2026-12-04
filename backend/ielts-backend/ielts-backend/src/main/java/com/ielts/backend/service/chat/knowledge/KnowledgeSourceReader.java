package com.ielts.backend.service.chat.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.BandDescriptorRow;
import com.ielts.backend.service.kg.KgGraphClient.LibraryResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.NodeRow;
import com.ielts.backend.service.kg.KgGraphClient.SkillStructureRow;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Reads the knowledge the chatbot may quote, as chunks linked to the KG nodes they describe:
 * <ul>
 *   <li>the explanations of the lesson Resources, the topic word lists and the model answers: the reading passage
 *       of their exercise ({@code exercises.content}: passageTitle + paragraphs), never the questions or answers;</li>
 *   <li>the KG BandDescriptors (what a criterion needs at band 5-8);</li>
 *   <li>the team rubrics {@code ai/rubric/*.json} (every band of every criterion).</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class KnowledgeSourceReader {

    static final List<String> RUBRICS = List.of("ai/rubric/writing_rubric.json", "ai/rubric/speaking_rubric.json");
    private static final Map<String, String> SKILL_LABEL = Map.of("SKILL_W", "Writing", "SKILL_S", "Speaking");

    private final KgGraphClient kgGraphClient;
    private final ExerciseRepository exerciseRepository;
    private final ObjectMapper objectMapper;

    public List<KnowledgeChunk> readAll() {
        List<KnowledgeChunk> chunks = new ArrayList<>(readPassages());
        chunks.addAll(readBandDescriptors());
        chunks.addAll(readRubrics());
        return chunks;
    }

    /** Lessons, topic word lists and model answers (stretch tasks are exercises, not explanations). */
    List<KnowledgeChunk> readPassages() {
        List<LibraryResourceRow> resources = kgGraphClient.findLibraryResources().stream()
                .filter(r -> "lesson".equals(r.kind()) || "model".equals(r.kind()))
                .toList();
        Map<String, UUID> exerciseByResource = new HashMap<>();
        for (LibraryResourceRow r : resources) {
            UUID id = exerciseIdOf(r.sqlRef());
            if (id != null) {
                exerciseByResource.put(r.id(), id);
            }
        }
        Map<UUID, Map<String, Object>> contentById = new HashMap<>();
        for (Exercise exercise : exerciseRepository.findAllById(new LinkedHashSet<>(exerciseByResource.values()))) {
            contentById.put(exercise.getId(), exercise.getContent());
        }

        List<KnowledgeChunk> chunks = new ArrayList<>();
        for (LibraryResourceRow r : resources) {
            Map<String, Object> content = contentById.get(exerciseByResource.get(r.id()));
            if (content == null) {
                continue;
            }
            List<String> paragraphs = paragraphsOf(content);
            List<String> texts = KnowledgeChunker.split(paragraphs);
            if (texts.isEmpty()) {
                continue;
            }
            String sourceType = "model".equals(r.kind())
                    ? KnowledgeChunk.MODEL_ANSWER
                    : r.topics().isEmpty() ? KnowledgeChunk.LESSON : KnowledgeChunk.TOPIC_LESSON;
            Object passageTitle = content.get("passageTitle");
            String title = passageTitle instanceof String s && !s.isBlank()
                    ? s
                    : r.nameVi() != null ? r.nameVi() : r.id();
            Set<String> links = new LinkedHashSet<>();
            links.add(r.id());
            r.subSkills().stream().map(NodeRow::id).forEach(links::add);
            r.fixes().stream().map(NodeRow::id).forEach(links::add);
            r.topics().stream().map(NodeRow::id).forEach(links::add);
            for (int i = 0; i < texts.size(); i++) {
                chunks.add(new KnowledgeChunk("lesson:" + r.id() + "#" + (i + 1), sourceType, r.id(), title,
                        texts.get(i), List.copyOf(links)));
            }
        }
        return chunks;
    }

    List<KnowledgeChunk> readBandDescriptors() {
        List<KnowledgeChunk> chunks = new ArrayList<>();
        for (String skill : List.of("SKILL_W", "SKILL_S")) {
            Map<String, String> criterionName = new HashMap<>();
            for (SkillStructureRow row : kgGraphClient.findSkillStructure(skill)) {
                criterionName.putIfAbsent(row.criterionId(),
                        row.criterionNameEn() != null ? row.criterionNameEn() : row.criterionId());
            }
            for (BandDescriptorRow d : kgGraphClient.findBandDescriptors(skill)) {
                StringBuilder text = new StringBuilder();
                if (d.summaryVi() != null && !d.summaryVi().isBlank()) {
                    text.append(d.summaryVi().strip());
                }
                if (d.summaryEn() != null && !d.summaryEn().isBlank()) {
                    if (!text.isEmpty()) {
                        text.append("\n");
                    }
                    text.append("(EN) ").append(d.summaryEn().strip());
                }
                if (text.isEmpty()) {
                    continue;
                }
                String title = SKILL_LABEL.get(skill) + " · "
                        + criterionName.getOrDefault(d.criterionId(), d.criterionId()) + " · band " + d.band();
                Set<String> links = new LinkedHashSet<>(List.of(d.descriptorId(), d.criterionId()));
                links.addAll(d.required());
                chunks.add(new KnowledgeChunk("band:" + d.descriptorId(), KnowledgeChunk.BAND_DESCRIPTOR,
                        d.descriptorId(), title, text.toString(), List.copyOf(links)));
            }
        }
        return chunks;
    }

    /** One chunk per band of every criterion, keyed by the criterion id of the KG (CRIT_W_GRA...). */
    List<KnowledgeChunk> readRubrics() {
        List<KnowledgeChunk> chunks = new ArrayList<>();
        for (String path : RUBRICS) {
            JsonNode root;
            try (InputStream in = new ClassPathResource(path).getInputStream()) {
                root = objectMapper.readTree(in);
            } catch (IOException e) {
                throw new IllegalStateException("Could not read the rubric " + path, e);
            }
            String skill = path.contains("speaking") ? "Speaking" : "Writing";
            Iterator<Map.Entry<String, JsonNode>> criteria = root.path("criteria").fields();
            while (criteria.hasNext()) {
                Map.Entry<String, JsonNode> criterion = criteria.next();
                String criterionId = criterion.getKey();
                JsonNode body = criterion.getValue();
                String name = body.path("name").asText(criterionId);
                String focus = body.path("focus").asText("");
                Iterator<Map.Entry<String, JsonNode>> bands = body.path("bands").fields();
                while (bands.hasNext()) {
                    Map.Entry<String, JsonNode> band = bands.next();
                    String description = band.getValue().asText("").strip();
                    if (description.isEmpty()) {
                        continue;
                    }
                    String text = (focus.isBlank() ? "" : focus.strip() + "\n") + "Band " + band.getKey() + ": "
                            + description;
                    chunks.add(new KnowledgeChunk("rubric:" + criterionId + ":" + band.getKey(),
                            KnowledgeChunk.RUBRIC, criterionId,
                            "Rubric " + skill + " · " + name + " · band " + band.getKey(), text,
                            List.of(criterionId)));
                }
            }
        }
        return chunks;
    }

    @SuppressWarnings("unchecked")
    static List<String> paragraphsOf(Map<String, Object> content) {
        List<String> paragraphs = new ArrayList<>();
        if (content.get("paragraphs") instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map && map.get("text") instanceof String text) {
                    paragraphs.add(text);
                } else if (item instanceof String text) {
                    paragraphs.add(text);
                }
            }
        }
        return paragraphs;
    }

    static UUID exerciseIdOf(String sqlRef) {
        if (sqlRef == null || !sqlRef.startsWith("exercises:")) {
            return null;
        }
        try {
            return UUID.fromString(sqlRef.substring("exercises:".length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
