package com.ielts.backend.controller;

import com.ielts.backend.entity.Category;
import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Flashcard;
import com.ielts.backend.entity.FlashcardDeck;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Question;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.DifficultyLevel;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.FlashcardDeckType;
import com.ielts.backend.enums.QuestionType;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.repository.CategoryRepository;
import com.ielts.backend.repository.CourseRepository;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.FlashcardDeckRepository;
import com.ielts.backend.repository.FlashcardRepository;
import com.ielts.backend.repository.LessonRepository;
import com.ielts.backend.repository.QuestionRepository;
import com.ielts.backend.repository.SectionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FlashcardControllerTest {

    private static final String PASSWORD = "Demo@123";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    UserRepository userRepository;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    CourseRepository courseRepository;

    @Autowired
    SectionRepository sectionRepository;

    @Autowired
    LessonRepository lessonRepository;

    @Autowired
    ExerciseRepository exerciseRepository;

    @Autowired
    QuestionRepository questionRepository;

    @Autowired
    FlashcardDeckRepository deckRepository;

    @Autowired
    FlashcardRepository cardRepository;

    @MockitoBean
    LlmClient llmClient;

    @Test
    void teacherAiExtractAndCrud_respectsOwnershipAndPendingLock() throws Exception {
        Users teacher = userRepository.findByUsername("teacher_demo").orElseThrow();
        Category category = categoryRepository.findAll().stream().findFirst().orElseThrow();

        Course course = courseRepository.saveAndFlush(Course.builder()
                .teacher(teacher)
                .category(category)
                .title("AI Flashcard Reading Course")
                .skillFocus(SkillType.READING)
                .difficultyLevel(DifficultyLevel.INTERMEDIATE)
                .status(ContentStatus.APPROVED)
                .publishedAt(LocalDateTime.now().minusDays(1))
                .isActive(true)
                .build());
        Section section = sectionRepository.saveAndFlush(Section.builder()
                .course(course)
                .title("Section 1")
                .ordering(1)
                .build());
        Lesson lesson = lessonRepository.saveAndFlush(Lesson.builder()
                .section(section)
                .title("Urban Biodiversity")
                .lessonType("TEXT")
                .ordering(1)
                .status(ContentStatus.APPROVED)
                .build());

        when(llmClient.chat(anyString(), anyString())).thenReturn("""
                {
                  "deckTitle": "Urban Biodiversity Lexis",
                  "topicTag": "Ecology",
                  "cards": [
                    {
                      "term": "biodiversity",
                      "phonetic": "/ˌbaɪ.əʊ.daɪˈvɜː.sə.ti/",
                      "partOfSpeech": "noun",
                      "definitionVi": "đa dạng sinh học",
                      "definitionEn": "variety of plant and animal life",
                      "exampleSentence": "Parks protect urban biodiversity.",
                      "collocations": ["protect biodiversity"],
                      "synonyms": ["ecological variety"],
                      "bandLevel": "6.5"
                    }
                  ]
                }
                """);

        // Student cannot call teacher AI extraction -> 403
        mockMvc.perform(post("/api/teacher/lessons/{lessonId}/flashcard-decks/ai-extract", lesson.getId())
                        .with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceMode\":\"CUSTOM_TOPIC\",\"topic\":\"Ecology\"}"))
                .andExpect(status().isForbidden());

        // Owning teacher extracts draft cards -> 200
        mockMvc.perform(post("/api/teacher/lessons/{lessonId}/flashcard-decks/ai-extract", lesson.getId())
                        .with(httpBasic("teacher_demo", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceMode\":\"CUSTOM_TOPIC\",\"topic\":\"Ecology\",\"cardCount\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deckTitle").value("Urban Biodiversity Lexis"))
                .andExpect(jsonPath("$.data.cards", hasSize(1)))
                .andExpect(jsonPath("$.data.cards[0].term").value("biodiversity"));

        // Teacher saves deck with cards -> 201
        mockMvc.perform(post("/api/teacher/lessons/{lessonId}/flashcard-decks", lesson.getId())
                        .with(httpBasic("teacher_demo", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Urban Biodiversity Lexis",
                                "topicTag", "Ecology",
                                "targetBand", "6.5",
                                "aiGenerated", true,
                                "cards", List.of(Map.of(
                                        "term", "biodiversity",
                                        "definitionVi", "đa dạng sinh học"
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.cards", hasSize(1)));

        // When lesson is PENDING_REVIEW, teacher modifications are blocked -> 409
        lesson.setStatus(ContentStatus.PENDING_REVIEW);
        lessonRepository.saveAndFlush(lesson);

        mockMvc.perform(post("/api/teacher/lessons/{lessonId}/flashcard-decks/ai-extract", lesson.getId())
                        .with(httpBasic("teacher_demo", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceMode\":\"CUSTOM_TOPIC\",\"topic\":\"Ecology\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONTENT_PENDING_REVIEW"));
    }

    @Test
    void studentReviewFlow_80PercentCompletesDeckAndSyncsCourseProgressEqually() throws Exception {
        Users teacher = userRepository.findByUsername("teacher_demo").orElseThrow();
        Users student = userRepository.findByUsername("student_new").orElseThrow();
        Category category = categoryRepository.findAll().stream().findFirst().orElseThrow();

        Course course = courseRepository.saveAndFlush(Course.builder()
                .teacher(teacher)
                .category(category)
                .title("Combined Progress Course")
                .skillFocus(SkillType.READING)
                .difficultyLevel(DifficultyLevel.INTERMEDIATE)
                .status(ContentStatus.APPROVED)
                .publishedAt(LocalDateTime.now().minusDays(1))
                .isActive(true)
                .build());
        Section section = sectionRepository.saveAndFlush(Section.builder()
                .course(course)
                .title("Stage 1")
                .ordering(1)
                .build());
        Lesson lesson = lessonRepository.saveAndFlush(Lesson.builder()
                .section(section)
                .title("Lesson 1")
                .lessonType("TEXT")
                .ordering(1)
                .status(ContentStatus.APPROVED)
                .build());

        // 1 countable exercise (with 1 question) + 1 countable flashcard deck (with 5 cards) => 2 total items
        Exercise exercise = exerciseRepository.saveAndFlush(Exercise.builder()
                .lesson(lesson)
                .title("Reading Practice")
                .exerciseType(ExerciseType.PRACTICE)
                .skillType(SkillType.READING)
                .passingScore(BigDecimal.ZERO)
                .ordering(1)
                .build());
        questionRepository.saveAndFlush(Question.builder()
                .exercise(exercise)
                .questionText("Q1")
                .questionType(QuestionType.FILL_BLANK)
                .points(BigDecimal.ONE)
                .ordering(1)
                .build());

        FlashcardDeck deck = deckRepository.saveAndFlush(FlashcardDeck.builder()
                .lesson(lesson)
                .deckType(FlashcardDeckType.COURSE)
                .title("Lesson 1 Vocabulary")
                .ordering(1)
                .isActive(true)
                .build());
        List<Flashcard> cards = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            cards.add(cardRepository.saveAndFlush(Flashcard.builder()
                    .deck(deck)
                    .term("term" + i)
                    .definitionVi("nghia " + i)
                    .ordering(i)
                    .build()));
        }

        // Enroll student_new
        mockMvc.perform(post("/api/courses/{id}/enroll", course.getId())
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isCreated());

        // Review 3/5 cards (60%) -> deck NOT completed, courseProgress = 0.00%
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/flashcards/cards/{cardId}/review", cards.get(i).getId())
                            .with(httpBasic("student_new", PASSWORD))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"rating\":\"GOOD\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.deckJustCompleted").value(false))
                    .andExpect(jsonPath("$.data.deck.completed").value(false))
                    .andExpect(jsonPath("$.data.courseProgressPercent").value(0.0));
        }

        // Review 4th card (4/5 = 80%) -> deck completed! 1/2 items done = 50.00%
        mockMvc.perform(post("/api/flashcards/cards/{cardId}/review", cards.get(3).getId())
                        .with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"EASY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deckJustCompleted").value(true))
                .andExpect(jsonPath("$.data.deck.completed").value(true))
                .andExpect(jsonPath("$.data.deck.learnedCards").value(4))
                .andExpect(jsonPath("$.data.courseProgressPercent").value(50.0));

        // Lapse on card 0 (AGAIN) -> completed stays true and course progress stays 50.00%
        mockMvc.perform(post("/api/flashcards/cards/{cardId}/review", cards.get(0).getId())
                        .with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":\"AGAIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deck.completed").value(true))
                .andExpect(jsonPath("$.data.courseProgressPercent").value(50.0));

        // Course detail & Teacher student detail both reflect 1/1 flashcard deck completed and 50% progress
        mockMvc.perform(get("/api/courses/{id}", course.getId())
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.exerciseCount").value(1))
                .andExpect(jsonPath("$.data.flashcardDeckCount").value(1))
                .andExpect(jsonPath("$.data.completedFlashcardDeckCount").value(1));

        mockMvc.perform(get("/api/teacher/courses/{courseId}/students/{studentId}", course.getId(), student.getId())
                        .with(httpBasic("teacher_demo", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExercises").value(1))
                .andExpect(jsonPath("$.data.totalFlashcardDecks").value(1))
                .andExpect(jsonPath("$.data.completedFlashcardDecks").value(1))
                .andExpect(jsonPath("$.data.progressPercent").value(50.0));

        // Quick-save personal card does not affect course progress
        mockMvc.perform(post("/api/flashcards/personal/quick-save")
                        .with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"term\":\"sustainable\",\"definitionVi\":\"bền vững\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.term").value("sustainable"));
    }
}

