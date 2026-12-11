package com.ielts.backend.service.implement;

import com.ielts.backend.dto.response.SubmissionDetailResponse;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ConflictException;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.mapper.ExerciseMapper;
import com.ielts.backend.mapper.SubmissionMapper;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.QuestionAnswerRepository;
import com.ielts.backend.repository.QuestionGroupRepository;
import com.ielts.backend.repository.QuestionOptionRepository;
import com.ielts.backend.repository.QuestionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.finaltest.FinalTestGuard;
import com.ielts.backend.service.grading.BandConverter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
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
}
