package com.ielts.backend.job;

import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.SpeakingSubmissionService;
import com.ielts.backend.service.WritingSubmissionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiGradingWorkerJobTest {

    @Mock
    UserSubmissionRepository userSubmissionRepository;

    @Mock
    WritingSubmissionService writingSubmissionService;

    @Mock
    SpeakingSubmissionService speakingSubmissionService;

    @Test
    void claimsPendingWritingAndSpeakingSubmissions_andDispatchesToServices() {
        TransactionTemplate tx = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(TransactionStatus.class));
            }
        };

        UUID wId = UUID.randomUUID();
        UUID sId = UUID.randomUUID();
        UserSubmission wSub = UserSubmission.builder()
                .id(wId)
                .user(Users.builder().id(UUID.randomUUID()).build())
                .exercise(Exercise.builder().id(UUID.randomUUID()).skillType(SkillType.WRITING).build())
                .status(SubmissionStatus.PENDING)
                .gradingAttempts(0)
                .nextGradeAt(LocalDateTime.now().minusSeconds(5))
                .build();
        UserSubmission sSub = UserSubmission.builder()
                .id(sId)
                .user(Users.builder().id(UUID.randomUUID()).build())
                .exercise(Exercise.builder().id(UUID.randomUUID()).skillType(SkillType.SPEAKING).build())
                .status(SubmissionStatus.PENDING)
                .gradingAttempts(1)
                .nextGradeAt(LocalDateTime.now().minusSeconds(2))
                .build();

        when(userSubmissionRepository.claimDuePendingIds(any(LocalDateTime.class), eq(3)))
                .thenReturn(List.of(wId, sId));
        when(userSubmissionRepository.findByIdWithExerciseAndUser(wId)).thenReturn(Optional.of(wSub));
        when(userSubmissionRepository.findByIdWithExerciseAndUser(sId)).thenReturn(Optional.of(sSub));

        AiGradingWorkerJob job = new AiGradingWorkerJob(
                userSubmissionRepository, writingSubmissionService, speakingSubmissionService, tx, 3, 3);
        int processed = job.processDueSubmissions(LocalDateTime.now());

        assertThat(processed).isEqualTo(2);
        assertThat(wSub.getStatus()).isEqualTo(SubmissionStatus.GRADING);
        assertThat(wSub.getGradingAttempts()).isEqualTo(1);
        assertThat(wSub.getGradingStartedAt()).isNotNull();
        assertThat(wSub.getNextGradeAt()).isNull();

        assertThat(sSub.getStatus()).isEqualTo(SubmissionStatus.GRADING);
        assertThat(sSub.getGradingAttempts()).isEqualTo(2);

        verify(writingSubmissionService).processQueuedSubmission(wId, 1, 3);
        verify(speakingSubmissionService).processQueuedSubmission(sId, 2, 3);
    }

    @Test
    void returnsZeroWhenQueueEmpty() {
        TransactionTemplate tx = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(TransactionStatus.class));
            }
        };
        when(userSubmissionRepository.claimDuePendingIds(any(LocalDateTime.class), eq(3))).thenReturn(List.of());

        AiGradingWorkerJob job = new AiGradingWorkerJob(
                userSubmissionRepository, writingSubmissionService, speakingSubmissionService, tx, 3, 3);
        int processed = job.processDueSubmissions(LocalDateTime.now());

        assertThat(processed).isZero();
        verifyNoInteractions(writingSubmissionService, speakingSubmissionService);
    }
}
