package com.ielts.backend.job;

import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.SpeakingSubmissionService;
import com.ielts.backend.service.WritingSubmissionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Polls due {@code PENDING} Writing/Speaking submissions using {@code FOR UPDATE SKIP LOCKED}, transitions them to
 * {@code GRADING}, and grades them asynchronously with bounded concurrency and retry backoff.
 */
@Slf4j
@Component
public class AiGradingWorkerJob {

    public record ClaimedTask(UUID submissionId, SkillType skillType, int attemptNumber) {
    }

    private final UserSubmissionRepository userSubmissionRepository;
    private final WritingSubmissionService writingSubmissionService;
    private final SpeakingSubmissionService speakingSubmissionService;
    private final TransactionTemplate transactionTemplate;
    private final int maxConcurrency;
    private final int maxAttempts;

    public AiGradingWorkerJob(
            UserSubmissionRepository userSubmissionRepository,
            WritingSubmissionService writingSubmissionService,
            SpeakingSubmissionService speakingSubmissionService,
            TransactionTemplate transactionTemplate,
            @Value("${app.grading.max-concurrency:3}") int maxConcurrency,
            @Value("${app.grading.max-attempts:3}") int maxAttempts) {
        this.userSubmissionRepository = userSubmissionRepository;
        this.writingSubmissionService = writingSubmissionService;
        this.speakingSubmissionService = speakingSubmissionService;
        this.transactionTemplate = transactionTemplate;
        this.maxConcurrency = Math.max(1, maxConcurrency);
        this.maxAttempts = Math.max(1, maxAttempts);
    }

    @Scheduled(
            initialDelayString = "${app.grading.worker-initial-delay-ms:3000}",
            fixedDelayString = "${app.grading.worker-delay-ms:3000}")
    public int processPendingSubmissions() {
        return processDueSubmissions(LocalDateTime.now());
    }

    public int processDueSubmissions(LocalDateTime asOf) {
        List<ClaimedTask> claimed = transactionTemplate.execute(status -> claimBatch(asOf));
        if (claimed == null || claimed.isEmpty()) {
            return 0;
        }

        if (TransactionSynchronizationManager.isActualTransactionActive() || claimed.size() == 1) {
            for (ClaimedTask task : claimed) {
                runTask(task);
            }
            return claimed.size();
        }

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>(claimed.size());
            for (ClaimedTask task : claimed) {
                futures.add(executor.submit(() -> runTask(task)));
            }
            for (Future<?> future : futures) {
                try {
                    future.get();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    log.warn("AiGradingWorkerJob interrupted while waiting for batch");
                    break;
                } catch (ExecutionException ex) {
                    log.error("Unexpected failure in AiGradingWorkerJob batch", ex.getCause());
                }
            }
        }
        return claimed.size();
    }

    private List<ClaimedTask> claimBatch(LocalDateTime asOf) {
        List<UUID> ids = userSubmissionRepository.claimDuePendingIds(asOf, maxConcurrency);
        if (ids.isEmpty()) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        List<ClaimedTask> tasks = new ArrayList<>(ids.size());
        for (UUID id : ids) {
            UserSubmission submission = userSubmissionRepository.findByIdWithExerciseAndUser(id).orElse(null);
            if (submission == null || submission.getStatus() != SubmissionStatus.PENDING) {
                continue;
            }
            int nextAttempt = (submission.getGradingAttempts() != null ? submission.getGradingAttempts() : 0) + 1;
            submission.setStatus(SubmissionStatus.GRADING);
            submission.setGradingAttempts(nextAttempt);
            submission.setGradingStartedAt(now);
            submission.setNextGradeAt(null);
            userSubmissionRepository.saveAndFlush(submission);
            tasks.add(new ClaimedTask(submission.getId(), submission.getExercise().getSkillType(), nextAttempt));
        }
        return tasks;
    }

    private void runTask(ClaimedTask task) {
        try {
            if (task.skillType() == SkillType.WRITING) {
                writingSubmissionService.processQueuedSubmission(task.submissionId(), task.attemptNumber(), maxAttempts);
            } else if (task.skillType() == SkillType.SPEAKING) {
                speakingSubmissionService.processQueuedSubmission(task.submissionId(), task.attemptNumber(), maxAttempts);
            } else {
                log.warn("Unsupported skill type {} for queued submission {}", task.skillType(), task.submissionId());
            }
        } catch (Exception ex) {
            log.error("Unhandled error processing queued submission {}: {}", task.submissionId(), ex.getMessage(), ex);
        }
    }
}
