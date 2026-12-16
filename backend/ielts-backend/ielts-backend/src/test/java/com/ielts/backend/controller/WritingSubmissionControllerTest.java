package com.ielts.backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.dto.request.WritingSubmissionRequest;
import com.ielts.backend.exception.customException.LlmQuotaExhaustedException;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import com.ielts.backend.job.AiGradingWorkerJob;
import com.ielts.backend.service.grading.WritingFeatureScorer;
import com.ielts.backend.service.llm.LlmClient;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WritingSubmissionControllerTest {

    private static final UUID WRITING_EXERCISE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final String READING_EXERCISE_ID = "d9f52c7a-9133-51eb-ad99-e9fef11162b4";
    private static final String STUDENT_NEW = "00000000-0000-0000-0000-000000000012";
    private static final String PASSWORD = "Demo@123";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    AiGradingWorkerJob aiGradingWorkerJob;

    /** The test transaction spans every request: flush JPA changes before reading rows with JDBC. */
    @PersistenceContext
    EntityManager entityManager;

    @MockitoBean
    LlmClient llmClient;

    /** Gives no rule bands, so the bands of the feedback call are used (the rules have their own tests). */
    @MockitoBean
    WritingFeatureScorer featureScorer;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private String sampleJson;

    private final String sampleEssay = """
            In modern society, many people argue that governments should invest more in renewable energy
            because this is a very important issue in today society.
            Furthermore, renewable power protects nature. Moreover, green energy creates jobs. In addition, it reduces bills.
            However, fossil fuel reliance remains a very important important factor in industrial progress.
            Some factories make the environment polluted due to lack of regulation.
            Therefore, The governments are responsible for provide clean energy to citizens.
            In conclusion, environment is important resource that needs preservation.
            """;

    @BeforeEach
    void setUp() throws Exception {
        ClassPathResource sampleResource = new ClassPathResource("ai/schema/writing_feedback.sample.json");
        try (InputStream is = sampleResource.getInputStream()) {
            sampleJson = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        when(llmClient.getModelName()).thenReturn("gemini-2.5-flash");

        // Clean up and set up a stand-alone Writing exercise
        jdbcTemplate.update("DELETE FROM user_submissions WHERE exercise_id = ?::uuid", WRITING_EXERCISE_ID.toString());
        jdbcTemplate.update("DELETE FROM questions WHERE exercise_id = ?::uuid", WRITING_EXERCISE_ID.toString());
        jdbcTemplate.update("DELETE FROM exercises WHERE id = ?::uuid", WRITING_EXERCISE_ID.toString());

        jdbcTemplate.update("""
                INSERT INTO exercises (id, title, instruction, exercise_type, skill_type, max_attempts)
                VALUES (?::uuid, 'Writing Task 2 Sample', 'Discuss renewable energy.', 'LESSON', 'WRITING', 2)
                """, WRITING_EXERCISE_ID.toString());

        jdbcTemplate.update("""
                INSERT INTO questions (id, exercise_id, question_text, question_type, ordering)
                VALUES ('33333333-3333-3333-3333-333333333333'::uuid, ?::uuid,
                        'Discuss renewable energy investment.', 'ESSAY', 1)
                """, WRITING_EXERCISE_ID.toString());
    }

    private ResultActions submitWriting(String exerciseId, String username, String password, WritingSubmissionRequest request) throws Exception {
        var req = post("/api/exercises/{id}/submit/writing", exerciseId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request));
        if (username != null) {
            req.with(httpBasic(username, password));
        }
        return mockMvc.perform(req);
    }

    private void runWorkerToCompletion() {
        for (int i = 0; i < 3; i++) {
            int processed = aiGradingWorkerJob.processDueSubmissions(LocalDateTime.now().plusMinutes(5));
            if (processed == 0) {
                break;
            }
        }
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void submit_validEssay_returns202AndWorkerGradesWithStructuredFeedback() throws Exception {
        when(llmClient.chat(any(), any())).thenReturn(sampleJson);

        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(1500)
                .build();

        String body = submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.submissionId").isNotEmpty())
                .andExpect(jsonPath("$.data.exerciseId").value(WRITING_EXERCISE_ID.toString()))
                .andExpect(jsonPath("$.data.attemptNumber").value(1))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.gradingMethod").value("AI"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        String submissionId = objectMapper.readTree(body).at("/data/submissionId").asText();
        runWorkerToCompletion();

        // Verify saved to database
        Integer submissionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM user_submissions WHERE exercise_id = ?::uuid AND status = 'GRADED'",
                Integer.class, WRITING_EXERCISE_ID.toString());
        assertThat(submissionCount).isEqualTo(1);

        mockMvc.perform(get("/api/submissions/{id}/detail", submissionId).with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("GRADED"))
                .andExpect(jsonPath("$.data.aiStructuredFeedback.criteria.CRIT_W_TR.band").value(6))
                .andExpect(jsonPath("$.data.aiStructuredFeedback.overall_band").value(6.5))
                .andExpect(jsonPath("$.data.aiStructuredFeedback.task").value("QT_W2_OPINION"))
                .andExpect(jsonPath("$.data.aiFeedback").isNotEmpty());
    }

    @Test
    void getSubmission_afterGrading_returnsStoredStructuredFeedback() throws Exception {
        when(llmClient.chat(any(), any())).thenReturn(sampleJson);

        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(1500)
                .build();
        String body = submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String submissionId = objectMapper.readTree(body).at("/data/submissionId").asText();
        runWorkerToCompletion();

        // Reopening a graded essay must still show the structured feedback
        mockMvc.perform(get("/api/submissions/{id}/detail", submissionId).with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("GRADED"))
                .andExpect(jsonPath("$.data.aiStructuredFeedback.criteria.CRIT_W_TR.band").value(6))
                .andExpect(jsonPath("$.data.aiStructuredFeedback.overall_band").value(6.5))
                .andExpect(jsonPath("$.data.aiFeedback").isNotEmpty());
    }

    @Test
    void submit_tooShortEssay_returns400() throws Exception {
        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText("Too short essay.")
                .timeSpent(60)
                .build();

        submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ESSAY_TOO_SHORT"));

        // Rejected before anything is saved and before the LLM is called
        Integer saved = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM user_submissions WHERE exercise_id = ?::uuid",
                Integer.class, WRITING_EXERCISE_ID.toString());
        assertThat(saved).isZero();
        verify(llmClient, never()).chat(any(), any());
    }

    @Test
    void submit_nonWritingExercise_returns400InvalidExercise() throws Exception {
        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(600)
                .build();

        submitWriting(READING_EXERCISE_ID, "student_new", PASSWORD, request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_EXERCISE"));
    }

    @Test
    void submit_unauthenticated_returns401() throws Exception {
        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(600)
                .build();

        submitWriting(WRITING_EXERCISE_ID.toString(), null, null, request)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void submit_teacherRole_returns403() throws Exception {
        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(600)
                .build();

        submitWriting(WRITING_EXERCISE_ID.toString(), "teacher_demo", PASSWORD, request)
                .andExpect(status().isForbidden());
    }

    @Test
    void submit_maxAttemptsReached_returns409() throws Exception {
        when(llmClient.chat(any(), any())).thenReturn(sampleJson);

        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(1200)
                .build();

        // 1st attempt -> 202 Accepted (PENDING counts toward attempts)
        submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted());
        runWorkerToCompletion();

        // 2nd attempt -> 202 Accepted (max_attempts = 2)
        submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted());
        runWorkerToCompletion();

        // 3rd attempt -> 409
        submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAX_ATTEMPTS_REACHED"));
    }

    @Test
    void submit_llmTimeout_workerRetriesAndRecordsFailedSubmission() throws Exception {
        when(llmClient.chat(any(), any())).thenThrow(new LlmTimeoutException("LLM API timed out after 30s"));

        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(1200)
                .build();

        submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        runWorkerToCompletion();

        // Verify failed status and error code saved after retries
        Integer failedCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM user_submissions WHERE exercise_id = ?::uuid AND status = 'FAILED' AND grading_error_code = 'LLM_TIMEOUT'",
                Integer.class, WRITING_EXERCISE_ID.toString());
        assertThat(failedCount).isEqualTo(1);
    }

    @Test
    void submit_failedAttempts_doNotCountTowardsMaxAttempts() throws Exception {
        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(1200)
                .build();

        // Two failed attempts (max_attempts = 2) ...
        when(llmClient.chat(any(), any())).thenThrow(new LlmTimeoutException("timeout"));
        for (int i = 0; i < 2; i++) {
            submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                    .andExpect(status().isAccepted());
            runWorkerToCompletion();
        }

        // ... still leave both attempts available, and numbering continues after the failed ones
        doReturn(sampleJson).when(llmClient).chat(any(), any());   // when(...) would call the throwing stub
        String body = submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.attemptNumber").value(3))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String submissionId = objectMapper.readTree(body).at("/data/submissionId").asText();
        runWorkerToCompletion();

        mockMvc.perform(get("/api/submissions/{id}/detail", submissionId).with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("GRADED"));
    }

    @Test
    void submit_finalTest_retryAfterAiFailure_worksInTheSameSession() throws Exception {
        // Writing Final Test (V17) of the Writing course, which student_enrolled has joined
        String finalTest = "40000000-0000-0000-0000-000000006003";
        String section = "20000000-0000-0000-0000-000000000091";
        String studentEnrolled = "00000000-0000-0000-0000-000000000011";
        jdbcTemplate.update("DELETE FROM final_test_sessions WHERE user_id = ?::uuid", studentEnrolled);
        jdbcTemplate.update("DELETE FROM final_test_grants WHERE user_id = ?::uuid", studentEnrolled);
        jdbcTemplate.update("DELETE FROM user_submissions WHERE user_id = ?::uuid AND exercise_id = ?::uuid",
                studentEnrolled, finalTest);
        jdbcTemplate.update("""
                INSERT INTO final_test_grants (user_id, section_id, deadline_days, unlocked_at, expires_at)
                VALUES (?::uuid, ?::uuid, 7, NOW(), NOW() + INTERVAL '7 days')
                """, studentEnrolled, section);
        mockMvc.perform(post("/api/sections/{id}/final-test/start", section).with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isOk());
        WritingSubmissionRequest request = WritingSubmissionRequest.builder().essayText(sampleEssay).timeSpent(600).build();

        // The AI is down: the attempt fails in worker and leaves the final test session open
        when(llmClient.chat(any(), any())).thenThrow(new LlmUnavailableException("down"));
        submitWriting(finalTest, "student_enrolled", PASSWORD, request).andExpect(status().isAccepted());
        runWorkerToCompletion();
        String openSessions = """
                SELECT count(*) FROM final_test_sessions
                WHERE user_id = ?::uuid AND exercise_id = ?::uuid AND submitted_at IS NULL
                """;
        assertThat(jdbcTemplate.queryForObject(openSessions, Integer.class, studentEnrolled, finalTest)).isEqualTo(1);

        // Trying again in the same session works, and then closes the session once graded
        doReturn(sampleJson).when(llmClient).chat(any(), any());
        submitWriting(finalTest, "student_enrolled", PASSWORD, request).andExpect(status().isAccepted());
        runWorkerToCompletion();
        assertThat(jdbcTemplate.queryForObject(openSessions, Integer.class, studentEnrolled, finalTest)).isZero();
    }

    @Test
    void submit_failedSubmission_keepsOnlyErrorCodeNotDetails() throws Exception {
        when(llmClient.chat(any(), any())).thenThrow(new LlmUnavailableException("secret detail https://x?key=SECRET"));

        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(1200)
                .build();

        String body = submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String submissionId = objectMapper.readTree(body).at("/data/submissionId").asText();
        runWorkerToCompletion();

        String stored = jdbcTemplate.queryForObject(
                "SELECT ai_feedback FROM user_submissions WHERE id = ?::uuid AND status = 'FAILED'",
                String.class, submissionId);
        assertThat(stored).isEqualTo("LLM_UNAVAILABLE");

        mockMvc.perform(get("/api/submissions/{id}/detail", submissionId).with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.gradingErrorCode").value("LLM_UNAVAILABLE"))
                .andExpect(jsonPath("$.data.aiFeedback").value(not(containsString("SECRET"))));
    }

    @Test
    void submit_llmQuotaExhausted_failsFastAndCanRetryGrading() throws Exception {
        when(llmClient.chat(any(), any())).thenThrow(
                new LlmQuotaExhaustedException(LlmQuotaExhaustedException.QUOTA_EXHAUSTED, "Daily quota exhausted"));

        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(1200)
                .build();

        String body = submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String submissionId = objectMapper.readTree(body).at("/data/submissionId").asText();

        // Fail fast on the 1st worker pass without waiting for retry backoff
        aiGradingWorkerJob.processDueSubmissions(LocalDateTime.now().plusSeconds(1));
        entityManager.flush();
        entityManager.clear();

        String statusAfterQuotaError = jdbcTemplate.queryForObject(
                "SELECT status::text FROM user_submissions WHERE id = ?::uuid",
                String.class, submissionId);
        String errorCode = jdbcTemplate.queryForObject(
                "SELECT grading_error_code FROM user_submissions WHERE id = ?::uuid",
                String.class, submissionId);
        Integer attempts = jdbcTemplate.queryForObject(
                "SELECT grading_attempts FROM user_submissions WHERE id = ?::uuid",
                Integer.class, submissionId);
        assertThat(statusAfterQuotaError).isEqualTo("FAILED");
        assertThat(errorCode).isEqualTo("LLM_QUOTA_EXHAUSTED");
        assertThat(attempts).isEqualTo(1);

        // Admin adds new keys -> learner clicks "Chấm lại bài này"
        doReturn(sampleJson).when(llmClient).chat(any(), any());
        mockMvc.perform(post("/api/submissions/{id}/retry-grading", submissionId)
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        runWorkerToCompletion();

        mockMvc.perform(get("/api/submissions/{id}/detail", submissionId)
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("GRADED"))
                .andExpect(jsonPath("$.data.aiStructuredFeedback.overall_band").value(6.5));
    }

    @Test
    void submit_llmInvalidResponse_marksFailedAfterRetries() throws Exception {
        when(llmClient.chat(any(), any())).thenReturn("Invalid non-json response from LLM");

        WritingSubmissionRequest request = WritingSubmissionRequest.builder()
                .essayText(sampleEssay)
                .timeSpent(1200)
                .build();

        submitWriting(WRITING_EXERCISE_ID.toString(), "student_new", PASSWORD, request)
                .andExpect(status().isAccepted());
        runWorkerToCompletion();

        Integer failedCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM user_submissions WHERE exercise_id = ?::uuid AND status = 'FAILED' AND grading_error_code = 'MALFORMED_JSON'",
                Integer.class, WRITING_EXERCISE_ID.toString());
        assertThat(failedCount).isEqualTo(1);
    }
}
