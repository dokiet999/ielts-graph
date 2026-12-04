package com.ielts.backend.service.chat.knowledge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.BandDescriptorRow;
import com.ielts.backend.service.kg.KgGraphClient.LibraryResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.NodeRow;
import com.ielts.backend.service.kg.KgGraphClient.SkillStructureRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KnowledgeSourceReaderTest {

    private static final UUID LESSON = UUID.fromString("87efc488-04e4-5ca0-a6ca-7da19ef1560b");
    private static final UUID MODEL = UUID.randomUUID();
    private static final UUID TOPIC = UUID.randomUUID();
    private static final UUID DRILL = UUID.randomUUID();

    private KgGraphClient kg;
    private ExerciseRepository exercises;
    private KnowledgeSourceReader reader;

    private static LibraryResourceRow resource(String id, String kind, UUID exercise, List<NodeRow> subSkills,
                                               List<NodeRow> fixes, List<NodeRow> topics) {
        return new LibraryResourceRow(id, id + " vi", id + " en", kind, "exercises:" + exercise, null, subSkills,
                List.of(), List.of(), List.of(5), topics, fixes);
    }

    private static Exercise exercise(UUID id, String title, String... paragraphs) {
        List<Map<String, Object>> items = java.util.Arrays.stream(paragraphs)
                .map(p -> Map.<String, Object>of("text", p))
                .toList();
        return Exercise.builder().id(id).content(Map.of("passageTitle", title, "paragraphs", items)).build();
    }

    @BeforeEach
    void setUp() {
        kg = mock(KgGraphClient.class);
        exercises = mock(ExerciseRepository.class);
        reader = new KnowledgeSourceReader(kg, exercises, new ObjectMapper());

        when(kg.findLibraryResources()).thenReturn(List.of(
                resource("RES_LESSON_ARTICLE_01", "lesson", LESSON,
                        List.of(new NodeRow("SUB_ARTICLE", "Mạo từ", null)),
                        List.of(new NodeRow("ERR_ARTICLE", "Lỗi mạo từ", null)), List.of()),
                resource("RES_MODEL_W2_OPINION_01", "model", MODEL, List.of(), List.of(), List.of()),
                resource("RES_TOPIC_EDUCATION_LESSON_01", "lesson", TOPIC, List.of(), List.of(),
                        List.of(new NodeRow("TOPIC_EDUCATION", "Giáo dục", "Education"))),
                resource("RES_W_ARTICLE_01", "drill", DRILL, List.of(), List.of(), List.of())));
        when(exercises.findAllById(any())).thenReturn(List.of(
                exercise(LESSON, "Mạo từ", "\"a / an\" dùng với danh từ đếm được số ít.", "  ", "\"the\" khi đã xác định."),
                exercise(MODEL, "Bài mẫu Task 2", "x".repeat(900), "y".repeat(900)),
                exercise(TOPIC, "Education: useful words", "tuition fees: học phí")));
        when(kg.findSkillStructure(anyString())).thenReturn(List.of());
        when(kg.findSkillStructure("SKILL_W")).thenReturn(List.of(new SkillStructureRow("CRIT_W_GRA", null,
                "Grammatical Range & Accuracy", "SUB_ARTICLE", null, null, "ERR_ARTICLE", null, null)));
        when(kg.findBandDescriptors(anyString())).thenReturn(List.of());
        when(kg.findBandDescriptors("SKILL_W")).thenReturn(List.of(new BandDescriptorRow("CRIT_W_GRA", "BD_W_GRA_6",
                6, "Kết hợp câu đơn và câu phức.", "Mix of simple and complex sentences.",
                List.of("SUB_GRAMMAR_RANGE"))));
    }

    @Test
    void passages_ofLessonsTopicListsAndModelAnswers_linkedToWhatTheyTeach() {
        List<KnowledgeChunk> chunks = reader.readPassages();

        assertThat(chunks).extracting(KnowledgeChunk::id).containsExactly(
                "lesson:RES_LESSON_ARTICLE_01#1",
                "lesson:RES_MODEL_W2_OPINION_01#1",
                "lesson:RES_MODEL_W2_OPINION_01#2",
                "lesson:RES_TOPIC_EDUCATION_LESSON_01#1");
        KnowledgeChunk article = chunks.get(0);
        assertThat(article.sourceType()).isEqualTo(KnowledgeChunk.LESSON);
        assertThat(article.title()).isEqualTo("Mạo từ");
        assertThat(article.text()).isEqualTo("\"a / an\" dùng với danh từ đếm được số ít.\n\n\"the\" khi đã xác định.");
        assertThat(article.links()).containsExactly("RES_LESSON_ARTICLE_01", "SUB_ARTICLE", "ERR_ARTICLE");
        assertThat(chunks.get(1).sourceType()).isEqualTo(KnowledgeChunk.MODEL_ANSWER);
        assertThat(chunks.get(3).sourceType()).isEqualTo(KnowledgeChunk.TOPIC_LESSON);
        assertThat(chunks.get(3).links()).containsExactly("RES_TOPIC_EDUCATION_LESSON_01", "TOPIC_EDUCATION");
    }

    @Test
    void bandDescriptors_withTheCriterionName_andTheSubSkillsTheyRequire() {
        List<KnowledgeChunk> chunks = reader.readBandDescriptors();

        assertThat(chunks).hasSize(1);
        KnowledgeChunk band = chunks.get(0);
        assertThat(band.id()).isEqualTo("band:BD_W_GRA_6");
        assertThat(band.title()).isEqualTo("Writing · Grammatical Range & Accuracy · band 6");
        assertThat(band.text()).isEqualTo("Kết hợp câu đơn và câu phức.\n(EN) Mix of simple and complex sentences.");
        assertThat(band.links()).containsExactly("BD_W_GRA_6", "CRIT_W_GRA", "SUB_GRAMMAR_RANGE");
    }

    @Test
    void rubrics_oneChunkPerBandOfEveryCriterion() {
        List<KnowledgeChunk> chunks = reader.readRubrics();

        assertThat(chunks).isNotEmpty();
        assertThat(chunks).extracting(KnowledgeChunk::sourceId).contains(
                "CRIT_W_TR", "CRIT_W_CC", "CRIT_W_LR", "CRIT_W_GRA", "CRIT_S_FC", "CRIT_S_LR", "CRIT_S_GRA", "CRIT_S_P");
        KnowledgeChunk gra6 = chunks.stream().filter(c -> c.id().equals("rubric:CRIT_W_GRA:6")).findFirst().orElseThrow();
        assertThat(gra6.title()).startsWith("Rubric Writing · ").endsWith(" · band 6");
        assertThat(gra6.text()).contains("Band 6: ");
        assertThat(gra6.links()).containsExactly("CRIT_W_GRA");
    }

    @Test
    void chunker_keepsWholeParagraphs_andTheHashChangesWithTheModel() {
        assertThat(KnowledgeChunker.split(List.of("a".repeat(700), "b".repeat(700), "c")))
                .containsExactly("a".repeat(700), "b".repeat(700) + "\n\nc");
        assertThat(KnowledgeChunker.split(List.of("", " "))).isEmpty();
        assertThat(KnowledgeChunker.hash("m", 768, "t", "x")).isEqualTo(KnowledgeChunker.hash("m", 768, "t", "x"))
                .isNotEqualTo(KnowledgeChunker.hash("m", 1536, "t", "x"));
    }
}
