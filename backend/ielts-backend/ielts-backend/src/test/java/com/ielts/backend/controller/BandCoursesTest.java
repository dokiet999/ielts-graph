package com.ielts.backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ielts.backend.job.AiGradingWorkerJob;
import com.ielts.backend.service.grading.WritingEssayGrader;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.grading.WritingFeatureScorer;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Courses by band (V25, V26): band sections, the section that fits the learner, Writing Task 1 and the targets. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BandCoursesTest {

    private static final String PASSWORD = "Demo@123";
    private static final String WRITING_COURSE = "10000000-0000-0000-0000-000000000009";
    private static final String ESSAY = """
            The bar chart shows the favourite sports of one hundred students at a school. Overall, football is the
            most popular sport, while tennis is the least popular one. Forty students chose football, which is more
            than any other sport. Swimming was chosen by twenty-five students and basketball by twenty students.
            Only fifteen students said that tennis is their favourite sport, so it is much less popular than
            football. In conclusion, team sports are popular at this school.
            """;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    AiGradingWorkerJob aiGradingWorkerJob;

    @MockitoBean
    LlmClient llmClient;

    /** Gives no rule bands, so the bands of the feedback call are used (the rules have their own tests). */
    @MockitoBean
    WritingFeatureScorer featureScorer;

    @MockitoBean
    KgGraphClient kgGraphClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void model() {
        when(llmClient.getModelName()).thenReturn("gemini-test");
    }

    @Test
    void everyBandSectionHasPrompts_andEveryWritingSpeakingPromptHasATopic() {
        List<Map<String, Object>> sections = jdbcTemplate.queryForList("""
                SELECT c.skill_focus::text AS skill, s.band_min, count(e.id) AS n,
                       count(e.id) FILTER (WHERE e.content ->> 'topic' IS NULL) AS without_topic
                FROM sections s JOIN courses c ON c.id = s.course_id
                JOIN lessons l ON l.section_id = s.id
                JOIN exercises e ON e.lesson_id = l.id AND e.exercise_type = 'PRACTICE'
                WHERE s.band_min IS NOT NULL
                GROUP BY c.skill_focus, s.band_min
                """);
        assertThat(sections).hasSize(20);   // 4 skills x 5 tiers
        assertThat(sections).allSatisfy(r -> assertThat(((Number) r.get("n")).intValue()).isPositive());
        assertThat(sections).filteredOn(r -> List.of("WRITING", "SPEAKING").contains(r.get("skill")))
                .allSatisfy(r -> assertThat(((Number) r.get("without_topic")).intValue()).isZero());

        // Task 1 prompts keep their chart and its text for the grader
        Integer task1WithoutChart = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM exercises WHERE content ->> 'task' LIKE 'QT_W1_%'
                  AND (content -> 'chart' IS NULL OR content ->> 'chartText' IS NULL)
                """, Integer.class);
        Integer task1 = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM exercises WHERE content ->> 'task' LIKE 'QT_W1_%'", Integer.class);
        assertThat(task1).isEqualTo(15);
        assertThat(task1WithoutChart).isZero();
    }

    @Test
    void courseDetail_pointsAtTheSectionOfTheLearnersBand() throws Exception {
        String body = mockMvc.perform(get("/api/courses/{id}", WRITING_COURSE)
                        .with(httpBasic("student_profile", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.course.title").value("IELTS Writing"))
                .andExpect(jsonPath("$.data.sections", hasSize(6)))
                .andExpect(jsonPath("$.data.sections[5].title").value("Đề thi thử"))
                .andExpect(jsonPath("$.data.learnerBand").value(notNullValue()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        var data = objectMapper.readTree(body).path("data");
        double band = Math.round(data.path("learnerBand").asDouble() * 2) / 2.0;
        String recommended = data.path("recommendedSectionId").asText();
        var section = jdbcTemplate.queryForMap("SELECT band_min, band_max FROM sections WHERE id = ?::uuid", recommended);
        assertThat(((Number) section.get("band_min")).doubleValue()).isLessThanOrEqualTo(band);
        assertThat(((Number) section.get("band_max")).doubleValue()).isGreaterThanOrEqualTo(band);

        // Without graded attempts there is no recommendation
        mockMvc.perform(get("/api/courses/{id}", WRITING_COURSE).with(httpBasic("student_new", PASSWORD)))
                .andExpect(jsonPath("$.data.learnerBand").doesNotExist())
                .andExpect(jsonPath("$.data.recommendedSectionId").doesNotExist());
    }

    @Test
    void readingBand_aPerfectScoreOnAnEasyPassageIsCappedByItsSection() throws Exception {
        String exerciseId = jdbcTemplate.queryForObject(
                "SELECT id::text FROM exercises WHERE title = 'Reading - The Rise of Electric Scooters'", String.class);
        Map<String, Object> answers = new java.util.LinkedHashMap<>();
        jdbcTemplate.query("""
                SELECT q.id::text AS qid, q.question_type::text AS type, o.id::text AS oid, o.option_text
                FROM questions q JOIN question_options o ON o.question_id = q.id
                WHERE q.exercise_id = ?::uuid AND o.is_correct ORDER BY q.ordering, o.ordering
                """, rs -> {
            answers.putIfAbsent(rs.getString("qid"),
                    "FILL_BLANK".equals(rs.getString("type")) ? rs.getString("option_text") : rs.getString("oid"));
        }, exerciseId);
        jdbcTemplate.update("""
                INSERT INTO enrollments (user_id, course_id) VALUES ('00000000-0000-0000-0000-000000000012'::uuid,
                        '10000000-0000-0000-0000-000000000001'::uuid) ON CONFLICT (user_id, course_id) DO NOTHING
                """);

        mockMvc.perform(post("/api/exercises/{id}/submit", exerciseId)
                        .with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", answers, "timeSpent", 300))))
                .andExpect(status().isOk());

        // 10/10 on a 4.0-5.0 passage: 5.5 at most, not the 9.0 of a full test
        mockMvc.perform(get("/api/courses/{id}", "10000000-0000-0000-0000-000000000001")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(jsonPath("$.data.learnerBand").value(5.5));
    }

    @Test
    void courseDetail_countsTheMockTestsOfASection() throws Exception {
        // The Writing mock tests (V15) are in the last section, which has no practice exercise
        mockMvc.perform(get("/api/courses/{id}", WRITING_COURSE))
                .andExpect(jsonPath("$.data.sections[5].title").value("Đề thi thử"))
                .andExpect(jsonPath("$.data.sections[5].exerciseCount").value(0))
                .andExpect(jsonPath("$.data.sections[5].mockTestCount").value(2))
                .andExpect(jsonPath("$.data.sections[0].mockTestCount").value(0));
    }

    @Test
    void writingTask1_isGradedWithTheTask1PromptAndTheChartData() throws Exception {
        String exerciseId = jdbcTemplate.queryForObject(
                "SELECT id::text FROM exercises WHERE title = 'Writing Task 1 - Favourite Sports'", String.class);
        when(llmClient.chat(any(), any())).thenReturn(task1Feedback());

        String submitBody = mockMvc.perform(post("/api/exercises/{id}/submit/writing", exerciseId)
                        .with(httpBasic("student_profile", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("essayText", ESSAY, "timeSpent", 600))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        String submissionId = objectMapper.readTree(submitBody).at("/data/submissionId").asText();
        aiGradingWorkerJob.processPendingSubmissions();

        mockMvc.perform(get("/api/submissions/{id}/detail", submissionId)
                        .with(httpBasic("student_profile", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("GRADED"))
                .andExpect(jsonPath("$.data.aiStructuredFeedback.task").value("QT_W1_BAR"))
                .andExpect(jsonPath("$.data.aiStructuredFeedback.criteria.CRIT_W_TA.band").value(6));

        ArgumentCaptor<String> system = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(llmClient).chat(system.capture(), user.capture());
        assertThat(system.getValue()).contains("Task Achievement (CRIT_W_TA)");
        assertThat(user.getValue()).contains("Task: QT_W1_BAR").contains("Chart data:")
                .contains("Football: 40").contains("Tennis: 15");
    }

    @Test
    void targets_overallTargetIsSplitIntoSkillTargets() throws Exception {
        mockMvc.perform(put("/api/personalization/target-band")
                        .with(httpBasic("student_profile", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skill\": \"OVERALL\", \"targetBand\": 7.0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targets.overallTarget").value(7.0))
                .andExpect(jsonPath("$.data.targets.skills[*].skill")
                        .value(org.hamcrest.Matchers.contains("READING", "LISTENING", "WRITING", "SPEAKING")))
                .andExpect(jsonPath("$.data.targets.skills[2].currentBand").value(notNullValue()))
                .andExpect(jsonPath("$.data.targets.skills[2].targetBand").value(7.0))   // V19
                .andExpect(jsonPath("$.data.targets.skills[*].suggestedBand", hasSize(4)));

        mockMvc.perform(put("/api/personalization/target-band")
                        .with(httpBasic("student_profile", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skill\": \"READING\", \"targetBand\": 7.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targets.skills[0].targetBand").value(7.5));

        mockMvc.perform(put("/api/personalization/target-band")
                        .with(httpBasic("student_profile", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skill\": \"COOKING\", \"targetBand\": 7.0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SKILL"));
    }

    /** The sample feedback as a Task 1 one. */
    private String task1Feedback() throws Exception {
        ClassPathResource sample = new ClassPathResource("ai/schema/writing_feedback.sample.json");
        try (InputStream is = sample.getInputStream()) {
            ObjectNode root = (ObjectNode) objectMapper.readTree(new String(is.readAllBytes(), StandardCharsets.UTF_8));
            ObjectNode criteria = (ObjectNode) root.path("criteria");
            ObjectNode ta = (ObjectNode) criteria.remove("CRIT_W_TR");
            ta.put("band", 6);
            ta.putArray("evidence");
            criteria.set("CRIT_W_TA", ta);
            for (String c : List.of("CRIT_W_CC", "CRIT_W_LR", "CRIT_W_GRA")) {
                ((ObjectNode) criteria.path(c)).putArray("evidence");
            }
            root.put("task", "QT_W1_BAR");
            return objectMapper.writeValueAsString(root);
        }
    }
}
