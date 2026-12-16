package com.ielts.backend.controller;

import com.ielts.backend.entity.Question;
import com.ielts.backend.entity.QuestionOption;
import com.ielts.backend.repository.QuestionOptionRepository;
import com.ielts.backend.repository.QuestionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LessonQuizAndCompletionControllerTest {

    private static final String READING_COURSE = "10000000-0000-0000-0000-000000000001";
    private static final String SKIMMING_LESSON = "30000000-0000-0000-0000-000000000112";
    private static final String READING_EXERCISE = "d9f52c7a-9133-51eb-ad99-e9fef11162b4";
    private static final String READING_MOCK_TEST = "40000000-0000-0000-0000-000000005001";
    private static final String PASSWORD = "Demo@123";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    QuestionRepository questionRepository;

    @Autowired
    QuestionOptionRepository questionOptionRepository;

    @Test
    void lessonCompletionAndCourseCurriculumExercises_roundTripForEnrolledStudent() throws Exception {
        // 1. Course detail exposes lesson.completed = false and attached exercises under Skimming lesson
        mockMvc.perform(get("/api/courses/{id}", READING_COURSE)
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sections[0].lessons[1].id").value(SKIMMING_LESSON))
                .andExpect(jsonPath("$.data.sections[0].lessons[1].completed").value(false))
                .andExpect(jsonPath("$.data.sections[0].lessons[1].exercises", hasSize(greaterThanOrEqualTo(1))));

        // 2. Mark lesson completed -> reflected in both GET /api/lessons/{id} and GET /api/courses/{id}
        mockMvc.perform(post("/api/lessons/{id}/complete", SKIMMING_LESSON)
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lessonId").value(SKIMMING_LESSON))
                .andExpect(jsonPath("$.data.completed").value(true));

        mockMvc.perform(get("/api/lessons/{id}", SKIMMING_LESSON)
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lesson.completed").value(true));

        mockMvc.perform(get("/api/courses/{id}", READING_COURSE)
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sections[0].lessons[1].completed").value(true));

        // 3. Unmark lesson completion -> resets to false
        mockMvc.perform(delete("/api/lessons/{id}/complete", SKIMMING_LESSON)
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completed").value(false));
    }

    @Test
    void checkAnswer_gradesSingleQuestionInQuizModeAndBlocksMockTests() throws Exception {
        List<Question> questions = questionRepository.findByExerciseIdOrderByOrderingAsc(UUID.fromString(READING_EXERCISE));
        Question firstQuestion = questions.get(0);
        List<QuestionOption> options = questionOptionRepository.findByQuestionIdInOrderByOrderingAsc(List.of(firstQuestion.getId()));
        QuestionOption correctOpt = options.stream().filter(o -> Boolean.TRUE.equals(o.getIsCorrect())).findFirst().orElseThrow();
        QuestionOption wrongOpt = options.stream().filter(o -> !Boolean.TRUE.equals(o.getIsCorrect())).findFirst().orElseThrow();

        // Anonymous -> 401 Unauthorized
        mockMvc.perform(post("/api/exercises/{id}/check", READING_EXERCISE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "questionId", firstQuestion.getId(),
                                "answer", List.of(correctOpt.getId().toString())
                        ))))
                .andExpect(status().isUnauthorized());

        // Correct choice (array of option IDs, matching QuizRunner payload)
        mockMvc.perform(post("/api/exercises/{id}/check", READING_EXERCISE)
                        .with(httpBasic("student_enrolled", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "questionId", firstQuestion.getId(),
                                "answer", List.of(correctOpt.getId().toString())
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.correct").value(true))
                .andExpect(jsonPath("$.data.correctOptionIds[0]").value(correctOpt.getId().toString()))
                .andExpect(jsonPath("$.data.acceptedAnswers[0]").value(correctOpt.getOptionText()));

        // Wrong choice -> correct = false
        mockMvc.perform(post("/api/exercises/{id}/check", READING_EXERCISE)
                        .with(httpBasic("student_enrolled", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "questionId", firstQuestion.getId(),
                                "answer", wrongOpt.getId().toString()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.correct").value(false));

        // Mock / Final tests -> 403 Forbidden (prevents probing exam answers)
        mockMvc.perform(post("/api/exercises/{id}/check", READING_MOCK_TEST)
                        .with(httpBasic("student_enrolled", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "questionId", firstQuestion.getId(),
                                "answer", correctOpt.getId().toString()
                        ))))
                .andExpect(status().isForbidden());
    }
}
