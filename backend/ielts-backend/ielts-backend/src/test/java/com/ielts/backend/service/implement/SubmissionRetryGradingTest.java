package com.ielts.backend.service.implement;

import com.ielts.backend.dto.response.ExerciseReviewResponse;
import com.ielts.backend.dto.response.SubmissionAudioResponse;
import com.ielts.backend.dto.response.SubmissionDetailResponse;
import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.FinalTestSession;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ConflictException;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.mapper.ExerciseMapper;
import com.ielts.backend.mapper.SubmissionMapper;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.FinalTestGrantRepository;
import com.ielts.backend.repository.FinalTestSessionRepository;
import com.ielts.backend.repository.QuestionAnswerRepository;
import com.ielts.backend.repository.QuestionGroupRepository;
import com.ielts.backend.repository.QuestionOptionRepository;
import com.ielts.backend.repository.QuestionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.CourseAccessService;
import com.ielts.backend.service.finaltest.FinalTestGuard;
import com.ielts.backend.service.grading.BandConverter;
import com.ielts.backend.service.storage.PresignedAudioUrl;
import com.ielts.backend.service.storage.SpeakingAudioArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubmissionRetryGradingTest {

    @Mock
    UserRepository userRepository;
    @Mock
    ExerciseRepository exerciseRepository;
    @Mock
    UserSubmissionRepository userSubmissionRepository;
    @Mock
    QuestionAnswerRepository questionAnswerRepository;
    @Mock
    QuestionRepository questionRepository;
    @Mock
    QuestionOptionRepository questionOptionRepository;
    @Mock
    QuestionGroupRepository questionGroupRepository;
    @Mock
    SubmissionMapper submissionMapper;
    @Mock
    ExerciseMapper exerciseMapper;
    @Mock
    BandConverter bandConverter;
    @Mock
    FinalTestGuard finalTestGuard;
    @Mock
    SpeakingAudioArchive speakingAudioArchive;

    @InjectMocks
    SubmissionServiceImpl service;

    @Test
    void retryGrading_requeuesFailedWritingSubmission() {
        UUID studentId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();
        Users student = Users.builder().id(studentId).username("student1").role(Role.STUDENT).build();
        Exercise exercise = Exercise.builder()
                .id(exerciseId)
                .skillType(SkillType.WRITING)
                .exerciseType(ExerciseType.PRACTICE)
                .maxAttempts(2)
                .build();
        UserSubmission sub = UserSubmission.builder()
                .id(subId)
                .user(student)
                .exercise(exercise)
                .status(SubmissionStatus.FAILED)
                .gradingAttempts(3)
                .gradingErrorCode("LLM_QUOTA_EXHAUSTED")
                .aiFeedback("LLM_QUOTA_EXHAUSTED")
                .build();

        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(student));
        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(subId)).thenReturn(Optional.of(sub));
        when(userSubmissionRepository.findByUserIdAndExerciseIdOrderByAttemptNumberDesc(studentId, exerciseId))
                .thenReturn(List.of(sub));
        when(questionGroupRepository.findByExerciseIdOrderByOrderingAsc(exerciseId)).thenReturn(List.of());
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(exerciseId)).thenReturn(List.of());
        when(questionOptionRepository.findByQuestionIdInOrderByOrderingAsc(anyList())).thenReturn(List.of());
        when(questionAnswerRepository.findBySubmissionIdOrderByCreatedAtAsc(subId)).thenReturn(List.of());
        when(submissionMapper.toDetail(any(), anyList(), any()))
                .thenReturn(SubmissionDetailResponse.builder().id(subId).status(SubmissionStatus.PENDING).build());

        SubmissionDetailResponse result = service.retryGrading(subId, "student1");

        assertThat(result.getStatus()).isEqualTo(SubmissionStatus.PENDING);
        assertThat(sub.getStatus()).isEqualTo(SubmissionStatus.PENDING);
        assertThat(sub.getGradingAttempts()).isZero();
        assertThat(sub.getNextGradeAt()).isNotNull();
        assertThat(sub.getGradingErrorCode()).isNull();
        assertThat(sub.getAiFeedback()).isNull();
        verify(userSubmissionRepository).saveAndFlush(sub);
    }

    @Test
    void retryGrading_rejectsAlreadyGradedAudioTooShortMaxAttemptsAndNonOwner() {
        UUID studentId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();
        Users owner = Users.builder().id(studentId).username("owner").role(Role.STUDENT).build();
        Users other = Users.builder().id(otherId).username("other").role(Role.STUDENT).build();
        Exercise exercise = Exercise.builder()
                .id(exerciseId)
                .skillType(SkillType.SPEAKING)
                .exerciseType(ExerciseType.PRACTICE)
                .maxAttempts(1)
                .build();
        UserSubmission sub = UserSubmission.builder()
                .id(subId)
                .user(owner)
                .exercise(exercise)
                .status(SubmissionStatus.GRADED)
                .build();

        when(userRepository.findByUsername("other")).thenReturn(Optional.of(other));
        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(subId)).thenReturn(Optional.of(sub));

        assertThatThrownBy(() -> service.retryGrading(subId, "other")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.retryGrading(subId, "owner")).isInstanceOf(ConflictException.class);

        sub.setStatus(SubmissionStatus.FAILED);
        sub.setGradingErrorCode("AUDIO_TOO_SHORT");
        assertThatThrownBy(() -> service.retryGrading(subId, "owner")).isInstanceOf(BadRequestException.class);

        sub.setGradingErrorCode("LLM_QUOTA_EXHAUSTED");
        UserSubmission gradedOther = UserSubmission.builder().id(UUID.randomUUID()).status(SubmissionStatus.GRADED).build();
        when(userSubmissionRepository.findByUserIdAndExerciseIdOrderByAttemptNumberDesc(studentId, exerciseId))
                .thenReturn(List.of(sub, gradedOther));
        assertThatThrownBy(() -> service.retryGrading(subId, "owner")).isInstanceOf(ConflictException.class);
    }

    @Test
    void retryGrading_finalTestAfterSessionExpired_allowsStudentAndTeacherWithoutRequireOpenSession() {
        UUID studentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();

        Users student = Users.builder().id(studentId).username("student1").role(Role.STUDENT).build();
        Users teacher = Users.builder().id(teacherId).username("teacher1").role(Role.TEACHER).build();
        Course course = Course.builder().id(UUID.randomUUID()).teacher(teacher).build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).build();
        Lesson lesson = Lesson.builder().id(UUID.randomUUID()).section(section).build();
        Exercise exercise = Exercise.builder()
                .id(exerciseId)
                .skillType(SkillType.SPEAKING)
                .exerciseType(ExerciseType.FINAL_TEST)
                .lesson(lesson)
                .maxAttempts(1)
                .build();
        UserSubmission sub = UserSubmission.builder()
                .id(subId)
                .user(student)
                .exercise(exercise)
                .status(SubmissionStatus.FAILED)
                .gradingAttempts(1)
                .gradingErrorCode("LLM_QUOTA_EXHAUSTED")
                .build();

        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(student));
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(teacher));
        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(subId)).thenReturn(Optional.of(sub));
        when(userSubmissionRepository.findByUserIdAndExerciseIdOrderByAttemptNumberDesc(studentId, exerciseId))
                .thenReturn(List.of(sub));
        when(questionGroupRepository.findByExerciseIdOrderByOrderingAsc(exerciseId)).thenReturn(List.of());
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(exerciseId)).thenReturn(List.of());
        when(questionOptionRepository.findByQuestionIdInOrderByOrderingAsc(anyList())).thenReturn(List.of());
        when(questionAnswerRepository.findBySubmissionIdOrderByCreatedAtAsc(subId)).thenReturn(List.of());
        when(submissionMapper.toDetail(any(), anyList(), any()))
                .thenReturn(SubmissionDetailResponse.builder().id(subId).status(SubmissionStatus.PENDING).build());

        SubmissionDetailResponse studentRetry = service.retryGrading(subId, "student1");
        assertThat(studentRetry.getStatus()).isEqualTo(SubmissionStatus.PENDING);
        assertThat(sub.getStatus()).isEqualTo(SubmissionStatus.PENDING);

        sub.setStatus(SubmissionStatus.FAILED);
        sub.setGradingErrorCode("LLM_QUOTA_EXHAUSTED");
        SubmissionDetailResponse teacherRetry = service.retryGrading(subId, "teacher1");
        assertThat(teacherRetry.getStatus()).isEqualTo(SubmissionStatus.PENDING);
        assertThat(sub.getStatus()).isEqualTo(SubmissionStatus.PENDING);

        verify(finalTestGuard, never()).requireOpenSession(any(), any());
        verify(finalTestGuard, times(2)).closeOpenSessionIfPresent(exercise, student, subId);
    }

    @Test
    void getSubmissionAudio_allowsOwnerCourseTeacherAndAdmin_andRejectsOutsiderOrUnavailableAudio() {
        UUID studentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID otherTeacherId = UUID.randomUUID();
        UUID otherStudentId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();
        String key = "final-tests/ex/u/sub.webm";
        Instant expiresAt = Instant.now().plusSeconds(900);

        Users owner = Users.builder().id(studentId).username("owner").role(Role.STUDENT).build();
        Users courseTeacher = Users.builder().id(teacherId).username("teacher").role(Role.TEACHER).build();
        Users otherTeacher = Users.builder().id(otherTeacherId).username("other_teacher").role(Role.TEACHER).build();
        Users outsider = Users.builder().id(otherStudentId).username("outsider").role(Role.STUDENT).build();
        Users admin = Users.builder().id(adminId).username("admin").role(Role.ADMIN).build();

        Course course = Course.builder().id(UUID.randomUUID()).teacher(courseTeacher).build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).build();
        Lesson lesson = Lesson.builder().id(UUID.randomUUID()).section(section).build();
        Exercise exercise = Exercise.builder()
                .id(UUID.randomUUID())
                .skillType(SkillType.SPEAKING)
                .exerciseType(ExerciseType.FINAL_TEST)
                .lesson(lesson)
                .build();
        UserSubmission sub = UserSubmission.builder()
                .id(subId)
                .user(owner)
                .exercise(exercise)
                .audioObjectKey(key)
                .build();

        when(userRepository.findByUsername("owner")).thenReturn(Optional.of(owner));
        when(userRepository.findByUsername("teacher")).thenReturn(Optional.of(courseTeacher));
        when(userRepository.findByUsername("other_teacher")).thenReturn(Optional.of(otherTeacher));
        when(userRepository.findByUsername("outsider")).thenReturn(Optional.of(outsider));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(userSubmissionRepository.findByIdWithFullCourseHierarchy(subId)).thenReturn(Optional.of(sub));
        when(speakingAudioArchive.isEnabled()).thenReturn(true);
        when(speakingAudioArchive.presignGet(key))
                .thenReturn(new PresignedAudioUrl("https://r2.example/signed-audio", expiresAt));

        SubmissionAudioResponse ownerResp = service.getSubmissionAudio(subId, "owner");
        SubmissionAudioResponse teacherResp = service.getSubmissionAudio(subId, "teacher");
        SubmissionAudioResponse adminResp = service.getSubmissionAudio(subId, "admin");

        assertThat(ownerResp.getUrl()).isEqualTo("https://r2.example/signed-audio");
        assertThat(ownerResp.getExpiresAt()).isEqualTo(expiresAt);
        assertThat(teacherResp.getUrl()).isEqualTo("https://r2.example/signed-audio");
        assertThat(adminResp.getUrl()).isEqualTo("https://r2.example/signed-audio");

        assertThatThrownBy(() -> service.getSubmissionAudio(subId, "outsider"))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.getSubmissionAudio(subId, "other_teacher"))
                .isInstanceOf(ForbiddenException.class);

        sub.setAudioObjectKey(null);
        assertThatThrownBy(() -> service.getSubmissionAudio(subId, "owner"))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(ex -> assertThat(((ResourceNotFoundException) ex).getCode())
                        .isEqualTo("AUDIO_NOT_AVAILABLE"));

        sub.setAudioObjectKey(key);
        when(speakingAudioArchive.isEnabled()).thenReturn(false);
        assertThatThrownBy(() -> service.getSubmissionAudio(subId, "owner"))
                .isInstanceOf(ResourceNotFoundException.class)
                .satisfies(ex -> assertThat(((ResourceNotFoundException) ex).getCode())
                        .isEqualTo("AUDIO_NOT_AVAILABLE"));
    }

    @Test
    void submissionMapper_toDetail_setsAudioAvailableOnlyWhenArchiveEnabledAndKeyPresent() {
        SubmissionMapper mapper = new SubmissionMapper(bandConverter, speakingAudioArchive);
        Users student = Users.builder().id(UUID.randomUUID()).fullName("Student").email("s@test.com").build();
        Exercise exercise = Exercise.builder()
                .id(UUID.randomUUID())
                .title("Speaking Final")
                .skillType(SkillType.SPEAKING)
                .exerciseType(ExerciseType.FINAL_TEST)
                .build();
        UserSubmission sub = UserSubmission.builder()
                .id(UUID.randomUUID())
                .user(student)
                .exercise(exercise)
                .audioObjectKey("final-tests/ex/u/sub.webm")
                .build();
        ExerciseReviewResponse review = ExerciseReviewResponse.builder().id(exercise.getId()).build();

        when(speakingAudioArchive.isEnabled()).thenReturn(true);
        assertThat(mapper.toDetail(sub, List.of(), review).isAudioAvailable()).isTrue();

        when(speakingAudioArchive.isEnabled()).thenReturn(false);
        assertThat(mapper.toDetail(sub, List.of(), review).isAudioAvailable()).isFalse();

        when(speakingAudioArchive.isEnabled()).thenReturn(true);
        sub.setAudioObjectKey("   ");
        assertThat(mapper.toDetail(sub, List.of(), review).isAudioAvailable()).isFalse();

        sub.setAudioObjectKey(null);
        assertThat(mapper.toDetail(sub, List.of(), review).isAudioAvailable()).isFalse();
    }

    @Test
    void finalTestGuard_closeOpenSessionIfPresent_closesWhenOpenAndNoOpsWhenNoneOrRegular() {
        FinalTestGrantRepository grantRepo = mock(FinalTestGrantRepository.class);
        FinalTestSessionRepository sessionRepo = mock(FinalTestSessionRepository.class);
        CourseAccessService accessService = mock(CourseAccessService.class);
        FinalTestGuard guard = new FinalTestGuard(grantRepo, sessionRepo, accessService);

        UUID learnerId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();
        UUID submissionId = UUID.randomUUID();
        Users learner = Users.builder().id(learnerId).username("student1").role(Role.STUDENT).build();
        Exercise practice = Exercise.builder().id(exerciseId).exerciseType(ExerciseType.PRACTICE).build();
        Exercise finalTest = Exercise.builder().id(exerciseId).exerciseType(ExerciseType.FINAL_TEST).build();

        guard.closeOpenSessionIfPresent(practice, learner, submissionId);
        verify(sessionRepo, never()).findOpenForUpdate(any(), any());

        when(sessionRepo.findOpenForUpdate(learnerId, exerciseId)).thenReturn(List.of());
        guard.closeOpenSessionIfPresent(finalTest, learner, submissionId);
        verify(sessionRepo, never()).save(any());

        FinalTestSession openSession = FinalTestSession.builder()
                .id(UUID.randomUUID())
                .userId(learnerId)
                .exerciseId(exerciseId)
                .expiresAt(LocalDateTime.now().minusHours(2))
                .build();
        when(sessionRepo.findOpenForUpdate(learnerId, exerciseId)).thenReturn(List.of(openSession));
        guard.closeOpenSessionIfPresent(finalTest, learner, submissionId);

        assertThat(openSession.getSubmittedAt()).isNotNull();
        assertThat(openSession.getSubmissionId()).isEqualTo(submissionId);
        verify(sessionRepo).save(openSession);
    }
}
