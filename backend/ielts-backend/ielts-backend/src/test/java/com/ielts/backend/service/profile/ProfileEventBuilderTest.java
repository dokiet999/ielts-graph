package com.ielts.backend.service.profile;

import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Users;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.service.kg.KgGraphClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileEventBuilderTest {

    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID EXERCISE_ID = UUID.fromString("60000000-0000-0000-0000-000000000001");

    @Mock
    private KgGraphClient kgGraphClient;

    private ProfileEventBuilder builder;
    private Users users;

    @BeforeEach
    void setUp() {
        builder = new ProfileEventBuilder(kgGraphClient);
        users = Users.builder().id(USER_ID).email("student@test.local").fullName("Student").build();
    }

    @Test
    void buildEvents_writingTask2_createsOneErrorPerAffectedSubSkill_andCleanOnlyForGradedCriteria() {
        Exercise exercise = Exercise.builder()
                .id(EXERCISE_ID)
                .skillType(SkillType.WRITING)
                .exerciseType(ExerciseType.PRACTICE)
                .build();

        // Writing Task 2 grades TR, CC, LR, GRA (does NOT grade CRIT_W_TA)
        Map<String, Object> criteria = new LinkedHashMap<>();
        criteria.put("CRIT_W_TR", Map.of("band", 6, "evidence", List.of()));
        criteria.put("CRIT_W_CC", Map.of("band", 6, "evidence", List.of()));
        criteria.put("CRIT_W_LR", Map.of("band", 7, "evidence", List.of()));
        criteria.put("CRIT_W_GRA", Map.of(
                "band", 6,
                "evidence", List.of(
                        Map.of("quote", "Student can learn", "error_type", "ERR_ARTICLE"),
                        Map.of("quote", "Teacher can teach", "error_type", "ERR_ARTICLE")
                )
        ));

        UserSubmission submission = UserSubmission.builder()
                .id(UUID.randomUUID())
                .user(users)
                .exercise(exercise)
                .status(SubmissionStatus.GRADED)
                .gradedAt(LocalDateTime.of(2026, 10, 20, 14, 30))
                .aiStructuredFeedback(Map.of("criteria", criteria))
                .build();

        when(kgGraphClient.findAffectedSubSkills(eq("SKILL_W"), eq(List.of("ERR_ARTICLE"))))
                .thenReturn(List.of("SUB_ARTICLE"));
        when(kgGraphClient.findSubSkillsByCriteria(List.of("CRIT_W_TR"))).thenReturn(List.of("SUB_POSITION"));
        when(kgGraphClient.findSubSkillsByCriteria(List.of("CRIT_W_CC"))).thenReturn(List.of("SUB_LINKING"));
        when(kgGraphClient.findSubSkillsByCriteria(List.of("CRIT_W_LR", "CRIT_W_GRA")))
                .thenReturn(List.of("SUB_ARTICLE", "SUB_VERB_TENSE"));

        List<ProfileEvent> events = builder.buildEvents(submission);

        // Even though ERR_ARTICLE appeared twice in evidence, SUB_ARTICLE gets exactly ONE event (ERROR).
        // SUB_VERB_TENSE (GRA, no error) gets CLEAN; the SubSkills of TR and CC follow their band 6 (outcome 0.5).
        // CRIT_W_TA subskills (e.g. SUB_OVERVIEW) are not queried.
        assertThat(events).extracting(ProfileEvent::subskillId)
                .containsExactly("SUB_ARTICLE", "SUB_LINKING", "SUB_POSITION", "SUB_VERB_TENSE");
        assertThat(events).extracting(ProfileEvent::type)
                .containsExactly(EventType.ERROR, EventType.BAND, EventType.BAND, EventType.CLEAN);
        assertThat(events).extracting(ProfileEvent::outcome)
                .containsExactly(0.0, 0.5, 0.5, 1.0);
    }

    @Test
    void buildEvents_wholeAnswerCriterion_followsItsBand_unlessAnErrorIsReported() {
        Exercise exercise = Exercise.builder()
                .id(EXERCISE_ID)
                .skillType(SkillType.WRITING)
                .exerciseType(ExerciseType.PRACTICE)
                .build();

        // Band 4 TR: the grader keeps its error codes, so ERR_UNDERDEVELOPED becomes an ERROR on SUB_IDEA_DEV
        Map<String, Object> criteria = new LinkedHashMap<>();
        criteria.put("CRIT_W_TR", Map.of("band", 4,
                "evidence", List.of(Map.of("quote", "x", "error_type", "ERR_UNDERDEVELOPED"))));
        criteria.put("CRIT_W_CC", Map.of("band", 8, "evidence", List.of()));

        UserSubmission submission = UserSubmission.builder()
                .id(UUID.randomUUID())
                .user(users)
                .exercise(exercise)
                .status(SubmissionStatus.GRADED)
                .gradedAt(LocalDateTime.of(2026, 10, 20, 14, 30))
                .aiStructuredFeedback(Map.of("criteria", criteria))
                .build();

        when(kgGraphClient.findAffectedSubSkills(eq("SKILL_W"), eq(List.of("ERR_UNDERDEVELOPED"))))
                .thenReturn(List.of("SUB_IDEA_DEV"));
        when(kgGraphClient.findSubSkillsByCriteria(List.of("CRIT_W_TR")))
                .thenReturn(List.of("SUB_IDEA_DEV", "SUB_POSITION"));
        when(kgGraphClient.findSubSkillsByCriteria(List.of("CRIT_W_CC"))).thenReturn(List.of("SUB_LINKING"));

        List<ProfileEvent> events = builder.buildEvents(submission);

        assertThat(events).extracting(ProfileEvent::subskillId)
                .containsExactly("SUB_IDEA_DEV", "SUB_LINKING", "SUB_POSITION");
        assertThat(events).extracting(ProfileEvent::type)
                .containsExactly(EventType.ERROR, EventType.BAND, EventType.BAND);
        // band 8 -> 0.9, band 4 -> 0.1: a low band no longer counts as "no error found"
        assertThat(events).extracting(ProfileEvent::outcome)
                .containsExactly(0.0, 0.9, 0.1);
    }

    @Test
    void bandOutcome_mapsTheBandOntoMastery() {
        assertThat(ProfileEventBuilder.bandOutcome(3.0)).isEqualTo(0.0);
        assertThat(ProfileEventBuilder.bandOutcome(6.0)).isEqualTo(0.5);
        assertThat(ProfileEventBuilder.bandOutcome(9.0)).isEqualTo(1.0);
    }

    @Test
    void buildEvents_practiceDrill_returnsNoEventsWithoutQueryingKg() {
        Exercise drill = Exercise.builder()
                .id(EXERCISE_ID)
                .skillType(SkillType.READING)
                .exerciseType(ExerciseType.LESSON)
                .build();

        UserSubmission submission = UserSubmission.builder()
                .id(UUID.randomUUID())
                .user(users)
                .exercise(drill)
                .status(SubmissionStatus.GRADED)
                .score(BigDecimal.valueOf(5))
                .maxScore(BigDecimal.valueOf(6))
                .submittedAt(LocalDateTime.of(2026, 10, 21, 9, 0))
                .build();

        // Drills are practice only: the profile is measured by AI-graded Writing and Speaking attempts
        assertThat(builder.buildEvents(submission)).isEmpty();
        verifyNoInteractions(kgGraphClient);
    }

    @Test
    void buildEvents_speakingWithoutPronunciationScores_skipsPronunciationCriterion() {
        Exercise exercise = Exercise.builder()
                .id(EXERCISE_ID)
                .skillType(SkillType.SPEAKING)
                .exerciseType(ExerciseType.PRACTICE)
                .build();

        Map<String, Object> criteria = new LinkedHashMap<>();
        criteria.put("CRIT_S_FC", Map.of("band", 6, "evidence", List.of()));
        criteria.put("CRIT_S_P", Map.of("band", 6, "evidence", List.of()));
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("transcript", "I like reading");
        answers.put("pronunciation", null);

        UserSubmission submission = UserSubmission.builder()
                .id(UUID.randomUUID())
                .user(users)
                .exercise(exercise)
                .status(SubmissionStatus.GRADED)
                .answers(answers)
                .gradedAt(LocalDateTime.of(2026, 10, 22, 9, 0))
                .aiStructuredFeedback(Map.of("criteria", criteria))
                .build();

        when(kgGraphClient.findSubSkillsByCriteria(List.of("CRIT_S_FC"))).thenReturn(List.of("SUB_FLUENCY"));

        List<ProfileEvent> events = builder.buildEvents(submission);

        assertThat(events).extracting(ProfileEvent::subskillId).containsExactly("SUB_FLUENCY");
        assertThat(events).extracting(ProfileEvent::type).containsExactly(EventType.BAND);
        assertThat(events).extracting(ProfileEvent::outcome).containsExactly(0.5);
    }

    @Test
    void buildEvents_regularReadingExerciseNotInKg_returnsEmptyList() {
        Exercise readingEx = Exercise.builder()
                .id(EXERCISE_ID)
                .skillType(SkillType.READING)
                .exerciseType(ExerciseType.PRACTICE)
                .build();

        UserSubmission submission = UserSubmission.builder()
                .id(UUID.randomUUID())
                .user(users)
                .exercise(readingEx)
                .status(SubmissionStatus.GRADED)
                .score(BigDecimal.valueOf(8))
                .maxScore(BigDecimal.valueOf(10))
                .build();

        assertThat(builder.buildEvents(submission)).isEmpty();
        verifyNoInteractions(kgGraphClient);
    }

    @Test
    void buildEvents_failedOrGradingSubmission_returnsEmptyListWithoutQueryingKg() {
        Exercise exercise = Exercise.builder()
                .id(EXERCISE_ID)
                .skillType(SkillType.SPEAKING)
                .build();

        UserSubmission failed = UserSubmission.builder()
                .id(UUID.randomUUID())
                .user(users)
                .exercise(exercise)
                .status(SubmissionStatus.FAILED)
                .build();

        assertThat(builder.buildEvents(failed)).isEmpty();
        verifyNoInteractions(kgGraphClient);
    }
}

