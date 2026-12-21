package com.ielts.backend.service.implement;

import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Question;
import com.ielts.backend.entity.QuestionAnswer;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.LlmQuotaExhaustedException;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.QuestionAnswerRepository;
import com.ielts.backend.repository.QuestionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.CourseAccessService;
import com.ielts.backend.service.LearnerProfileService;
import com.ielts.backend.service.PracticeItemService;
import com.ielts.backend.service.finaltest.FinalTestGuard;
import com.ielts.backend.service.grading.SpeakingGrader;
import com.ielts.backend.service.grading.SpeakingGradingResult;
import com.ielts.backend.service.llm.LlmClient;
import com.ielts.backend.service.progress.EnrollmentProgressSyncService;
import com.ielts.backend.service.speaking.SpeakingAsrClient;
import com.ielts.backend.service.speaking.SpeakingAsrResult;
import com.ielts.backend.service.storage.SpeakingAudioArchive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SpeakingSubmissionServiceArchiveTest {

    private static final String VALID_TRANSCRIPT =
            "I recently visited Da Nang and really enjoyed walking along the river and trying local food with my friends.";

    @TempDir
    Path tempDir;

    @Mock
    ExerciseRepository exerciseRepository;
    @Mock
    QuestionRepository questionRepository;
    @Mock
    QuestionAnswerRepository questionAnswerRepository;
    @Mock
    UserSubmissionRepository userSubmissionRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    CourseAccessService courseAccessService;
    @Mock
    SpeakingAsrClient speakingAsrClient;
    @Mock
    SpeakingGrader speakingGrader;
    @Mock
    LlmClient llmClient;
    @Mock
    EnrollmentProgressSyncService enrollmentProgressSyncService;
    @Mock
    LearnerProfileService learnerProfileService;
    @Mock
    PracticeItemService practiceItemService;
    @Mock
    FinalTestGuard finalTestGuard;
    @Mock
    ApplicationEventPublisher eventPublisher;
    @Mock
    SpeakingAudioArchive speakingAudioArchive;

    private SpeakingSubmissionServiceImpl service;

    @BeforeEach
    void setUp() {
        TransactionTemplate tx = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(TransactionStatus.class));
            }
        };

        service = new SpeakingSubmissionServiceImpl(
                exerciseRepository,
                questionRepository,
                questionAnswerRepository,
                userSubmissionRepository,
                userRepository,
                courseAccessService,
                speakingAsrClient,
                speakingGrader,
                llmClient,
                tx,
                enrollmentProgressSyncService,
                learnerProfileService,
                practiceItemService,
                finalTestGuard,
                eventPublisher,
                speakingAudioArchive);
        ReflectionTestUtils.setField(service, "audioStorageDir", tempDir.toString());
    }

    @Test
    void finalTest_graded_uploadsToR2PersistsObjectKeyAndDeletesLocalFile() throws Exception {
        Fixture f = createFixture(ExerciseType.FINAL_TEST, null);
        Path localAudio = tempDir.resolve(f.audioFilename);
        Files.writeString(localAudio, "final-test-audio", StandardCharsets.UTF_8);

        when(speakingAudioArchive.isEnabled()).thenReturn(true);
        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(userSubmissionRepository.findById(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(f.exerciseId)).thenReturn(List.of(f.question));
        when(questionRepository.findById(f.question.getId())).thenReturn(Optional.of(f.question));
        when(speakingAsrClient.transcribe(localAudio, f.audioFilename)).thenReturn(sampleAsr());
        when(speakingGrader.grade(any(), any(), any())).thenReturn(sampleGrading());

        service.processQueuedSubmission(f.submissionId, 1, 3);

        String expectedKey = "final-tests/" + f.exerciseId + "/" + f.userId + "/" + f.submissionId + ".webm";
        verify(speakingAudioArchive).upload(expectedKey, localAudio, "audio/webm");
        assertThat(f.submission.getAudioObjectKey()).isEqualTo(expectedKey);
        assertThat(f.submission.getStatus()).isEqualTo(SubmissionStatus.GRADED);

        ArgumentCaptor<QuestionAnswer> qaCaptor = ArgumentCaptor.forClass(QuestionAnswer.class);
        verify(questionAnswerRepository).saveAndFlush(qaCaptor.capture());
        assertThat(qaCaptor.getValue().getMediaUrl()).isEqualTo(expectedKey);

        assertThat(Files.exists(localAudio)).isFalse();
    }

    @Test
    void regularExercise_graded_doesNotUploadToR2AndDeletesLocalFile() throws Exception {
        Fixture f = createFixture(ExerciseType.LESSON, null);
        Path localAudio = tempDir.resolve(f.audioFilename);
        Files.writeString(localAudio, "lesson-audio", StandardCharsets.UTF_8);

        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(userSubmissionRepository.findById(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(f.exerciseId)).thenReturn(List.of(f.question));
        when(questionRepository.findById(f.question.getId())).thenReturn(Optional.of(f.question));
        when(speakingAsrClient.transcribe(localAudio, f.audioFilename)).thenReturn(sampleAsr());
        when(speakingGrader.grade(any(), any(), any())).thenReturn(sampleGrading());

        service.processQueuedSubmission(f.submissionId, 1, 3);

        verify(speakingAudioArchive, never()).upload(any(), any(), any());
        assertThat(f.submission.getAudioObjectKey()).isNull();
        assertThat(f.submission.getStatus()).isEqualTo(SubmissionStatus.GRADED);
        assertThat(Files.exists(localAudio)).isFalse();
    }

    @Test
    void finalTest_terminalFailure_uploadsToR2AndDeletesLocalFile_whileRegularFailureKeepsLocalFile() throws Exception {
        // Case 1: FINAL_TEST fails with quota exhausted -> upload to R2, persist key, delete local file
        Fixture finalFix = createFixture(ExerciseType.FINAL_TEST, null);
        Path finalAudio = tempDir.resolve(finalFix.audioFilename);
        Files.writeString(finalAudio, "final-failed-audio", StandardCharsets.UTF_8);

        when(speakingAudioArchive.isEnabled()).thenReturn(true);
        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(finalFix.submissionId))
                .thenReturn(Optional.of(finalFix.submission));
        when(userSubmissionRepository.findById(finalFix.submissionId)).thenReturn(Optional.of(finalFix.submission));
        when(userSubmissionRepository.findByIdWithExerciseAndUser(finalFix.submissionId))
                .thenReturn(Optional.of(finalFix.submission));
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(finalFix.exerciseId))
                .thenReturn(List.of(finalFix.question));
        when(speakingAsrClient.transcribe(finalAudio, finalFix.audioFilename)).thenReturn(sampleAsr());
        when(speakingGrader.grade(any(), any(), any()))
                .thenThrow(new LlmQuotaExhaustedException(LlmQuotaExhaustedException.QUOTA_EXHAUSTED, "Quota out"));

        service.processQueuedSubmission(finalFix.submissionId, 1, 3);

        String expectedKey = "final-tests/" + finalFix.exerciseId + "/" + finalFix.userId + "/"
                + finalFix.submissionId + ".webm";
        verify(speakingAudioArchive).upload(expectedKey, finalAudio, "audio/webm");
        assertThat(finalFix.submission.getAudioObjectKey()).isEqualTo(expectedKey);
        assertThat(finalFix.submission.getStatus()).isEqualTo(SubmissionStatus.FAILED);
        assertThat(Files.exists(finalAudio)).isFalse();

        // Case 2: PRACTICE fails with quota exhausted -> do NOT upload, keep local file for retry
        Fixture practiceFix = createFixture(ExerciseType.PRACTICE, null);
        Path practiceAudio = tempDir.resolve(practiceFix.audioFilename);
        Files.writeString(practiceAudio, "practice-failed-audio", StandardCharsets.UTF_8);

        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(practiceFix.submissionId))
                .thenReturn(Optional.of(practiceFix.submission));
        when(userSubmissionRepository.findByIdWithExerciseAndUser(practiceFix.submissionId))
                .thenReturn(Optional.of(practiceFix.submission));
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(practiceFix.exerciseId))
                .thenReturn(List.of(practiceFix.question));
        when(speakingAsrClient.transcribe(practiceAudio, practiceFix.audioFilename)).thenReturn(sampleAsr());

        service.processQueuedSubmission(practiceFix.submissionId, 1, 3);

        verify(speakingAudioArchive, never()).upload(any(), eq(practiceAudio), any());
        assertThat(practiceFix.submission.getAudioObjectKey()).isNull();
        assertThat(practiceFix.submission.getStatus()).isEqualTo(SubmissionStatus.FAILED);
        assertThat(Files.exists(practiceAudio)).isTrue();
    }

    @Test
    void finalTest_retryWhenLocalFileMissing_restoresFromR2GradesAndCleansUpLocalFile() throws Exception {
        String existingKey = "final-tests/ex/user/sub.webm";
        Fixture f = createFixture(ExerciseType.FINAL_TEST, existingKey);
        Path localAudio = tempDir.resolve(f.audioFilename);
        assertThat(Files.exists(localAudio)).isFalse();

        when(speakingAudioArchive.isEnabled()).thenReturn(true);
        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(userSubmissionRepository.findById(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(f.exerciseId)).thenReturn(List.of(f.question));
        when(questionRepository.findById(f.question.getId())).thenReturn(Optional.of(f.question));

        doAnswer(invocation -> {
            Path target = invocation.getArgument(1);
            Files.writeString(target, "restored-from-r2", StandardCharsets.UTF_8);
            return null;
        }).when(speakingAudioArchive).download(existingKey, localAudio);

        when(speakingAsrClient.transcribe(localAudio, f.audioFilename)).thenReturn(sampleAsr());
        when(speakingGrader.grade(any(), any(), any())).thenReturn(sampleGrading());

        service.processQueuedSubmission(f.submissionId, 1, 3);

        verify(speakingAudioArchive).download(existingKey, localAudio);
        verify(speakingAudioArchive, never()).upload(any(), any(), any());
        verify(speakingAsrClient).transcribe(localAudio, f.audioFilename);
        assertThat(f.submission.getStatus()).isEqualTo(SubmissionStatus.GRADED);
        assertThat(f.submission.getAudioObjectKey()).isEqualTo(existingKey);
        assertThat(Files.exists(localAudio)).isFalse();
    }

    @Test
    void finalTest_r2UploadFailure_stillGradesAndKeepsLocalFile() throws Exception {
        Fixture f = createFixture(ExerciseType.FINAL_TEST, null);
        Path localAudio = tempDir.resolve(f.audioFilename);
        Files.writeString(localAudio, "final-r2-down", StandardCharsets.UTF_8);

        when(speakingAudioArchive.isEnabled()).thenReturn(true);
        doThrow(new RuntimeException("R2 down")).when(speakingAudioArchive).upload(any(), eq(localAudio), any());
        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(userSubmissionRepository.findById(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(f.exerciseId)).thenReturn(List.of(f.question));
        when(questionRepository.findById(f.question.getId())).thenReturn(Optional.of(f.question));
        when(speakingAsrClient.transcribe(localAudio, f.audioFilename)).thenReturn(sampleAsr());
        when(speakingGrader.grade(any(), any(), any())).thenReturn(sampleGrading());

        service.processQueuedSubmission(f.submissionId, 1, 3);

        verify(speakingAudioArchive).upload(any(), eq(localAudio), eq("audio/webm"));
        assertThat(f.submission.getStatus()).isEqualTo(SubmissionStatus.GRADED);
        assertThat(f.submission.getAudioObjectKey()).isNull();
        assertThat(Files.exists(localAudio)).isTrue();
    }

    @Test
    void practice_audioTooShortFailure_deletesLocalAudioImmediately() throws Exception {
        Fixture f = createFixture(ExerciseType.PRACTICE, null);
        Path practiceAudio = tempDir.resolve(f.audioFilename);
        Files.writeString(practiceAudio, "too-short-audio", StandardCharsets.UTF_8);

        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(userSubmissionRepository.findByIdWithExerciseAndUser(f.submissionId)).thenReturn(Optional.of(f.submission));
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(f.exerciseId)).thenReturn(List.of(f.question));
        when(speakingAsrClient.transcribe(practiceAudio, f.audioFilename)).thenReturn(
                new SpeakingAsrResult(
                        "1.0",
                        "whisper-small",
                        "en",
                        "hello there",
                        new SpeakingAsrResult.Features(1.0, 2, 120.0, 0, 0.0, 0.0),
                        null));

        service.processQueuedSubmission(f.submissionId, 1, 3);

        assertThat(f.submission.getStatus()).isEqualTo(SubmissionStatus.FAILED);
        assertThat(f.submission.getGradingErrorCode()).isEqualTo("AUDIO_TOO_SHORT");
        assertThat(Files.exists(practiceAudio)).isFalse();
    }

    private record Fixture(
            UUID submissionId, UUID userId, UUID exerciseId, String audioFilename,
            UserSubmission submission, Question question) {
    }

    private static Fixture createFixture(ExerciseType exerciseType, String existingObjectKey) {
        UUID userId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();
        UUID submissionId = UUID.randomUUID();
        String audioFilename = UUID.randomUUID() + ".webm";

        Users student = Users.builder().id(userId).username("student1").fullName("Student One").role(Role.STUDENT).build();
        Users teacher = Users.builder().id(teacherId).username("teacher1").fullName("Teacher One").role(Role.TEACHER).build();
        Course course = Course.builder().id(courseId).title("IELTS Course").teacher(teacher).build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).build();
        Lesson lesson = Lesson.builder().id(UUID.randomUUID()).section(section).build();
        Exercise exercise = Exercise.builder()
                .id(exerciseId)
                .title("Speaking Test")
                .skillType(SkillType.SPEAKING)
                .exerciseType(exerciseType)
                .lesson(lesson)
                .content(Map.of("part", "QT_S_PART2", "prompt", "Describe a city you visited."))
                .build();
        Question question = Question.builder()
                .id(UUID.randomUUID())
                .exercise(exercise)
                .questionText("Describe a city you visited.")
                .build();
        UserSubmission submission = UserSubmission.builder()
                .id(submissionId)
                .user(student)
                .exercise(exercise)
                .status(SubmissionStatus.GRADING)
                .answers(Map.of("audioFilename", audioFilename))
                .audioObjectKey(existingObjectKey)
                .timeSpent(45)
                .build();

        return new Fixture(submissionId, userId, exerciseId, audioFilename, submission, question);
    }

    private static SpeakingAsrResult sampleAsr() {
        return new SpeakingAsrResult(
                "1.0",
                "whisper-small",
                "en",
                VALID_TRANSCRIPT,
                new SpeakingAsrResult.Features(45.0, 20, 120.0, 2, 1.5, 0.9),
                null);
    }

    private static SpeakingGradingResult sampleGrading() {
        return SpeakingGradingResult.builder()
                .overallBand(BigDecimal.valueOf(6.5))
                .summary("Good response")
                .feedbackMap(Map.of("overall_band", 6.5))
                .build();
    }
}
