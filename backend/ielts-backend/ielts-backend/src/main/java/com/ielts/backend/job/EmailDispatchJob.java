package com.ielts.backend.job;

import com.ielts.backend.notification.email.EmailSender;
import com.ielts.backend.notification.email.EmailTemplateRenderer;
import com.ielts.backend.notification.entity.EmailOutbox;
import com.ielts.backend.notification.enums.EmailStatus;
import com.ielts.backend.notification.repository.EmailOutboxRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Claims pending rows from {@code email_outbox} using {@code FOR UPDATE SKIP LOCKED}, renders HTML via Thymeleaf,
 * and sends via {@link EmailSender}. Failures are retried with exponential-style backoff (1m, 5m, 30m, 2h) up to
 * {@code app.notification.email-max-attempts} before marking the row {@code FAILED}.
 */
@Slf4j
@Component
public class EmailDispatchJob {

    private static final List<Duration> BACKOFF_STEPS = List.of(
            Duration.ofMinutes(1),
            Duration.ofMinutes(5),
            Duration.ofMinutes(30),
            Duration.ofHours(2)
    );

    private final EmailOutboxRepository emailOutboxRepository;
    private final EmailTemplateRenderer templateRenderer;
    private final EmailSender emailSender;
    private final int batchSize;
    private final int maxAttempts;

    public EmailDispatchJob(
            EmailOutboxRepository emailOutboxRepository,
            EmailTemplateRenderer templateRenderer,
            EmailSender emailSender,
            @Value("${app.notification.email-batch-size:20}") int batchSize,
            @Value("${app.notification.email-max-attempts:5}") int maxAttempts) {
        this.emailOutboxRepository = emailOutboxRepository;
        this.templateRenderer = templateRenderer;
        this.emailSender = emailSender;
        this.batchSize = Math.max(1, batchSize);
        this.maxAttempts = Math.max(1, maxAttempts);
    }

    @Scheduled(
            initialDelayString = "${app.notification.email-dispatch-initial-delay-ms:15000}",
            fixedDelayString = "${app.notification.email-dispatch-delay-ms:30000}")
    @Transactional
    public int dispatchPendingEmails() {
        LocalDateTime now = LocalDateTime.now();
        List<EmailOutbox> batch = emailOutboxRepository.claimDueBatch(now, batchSize);
        if (batch.isEmpty()) {
            return 0;
        }
        int sentCount = 0;
        for (EmailOutbox entry : batch) {
            if (processOne(entry, LocalDateTime.now())) {
                sentCount++;
            }
        }
        emailOutboxRepository.saveAll(batch);
        return sentCount;
    }

    private boolean processOne(EmailOutbox entry, LocalDateTime attemptTime) {
        int nextAttemptNumber = (entry.getAttempts() != null ? entry.getAttempts() : 0) + 1;
        entry.setAttempts(nextAttemptNumber);
        try {
            String html = templateRenderer.render(entry.getTemplate(), entry.getPayload());
            emailSender.sendHtml(entry.getToEmail(), entry.getSubject(), html);
            entry.setStatus(EmailStatus.SENT);
            entry.setSentAt(attemptTime);
            entry.setLastError(null);
            return true;
        } catch (Exception ex) {
            String errorMsg = ex.getClass().getSimpleName() + ": "
                    + (ex.getMessage() != null ? ex.getMessage() : "Unknown error");
            entry.setLastError(errorMsg);
            if (nextAttemptNumber >= maxAttempts) {
                entry.setStatus(EmailStatus.FAILED);
                log.error("Email outbox {} permanently FAILED after {} attempt(s) to {}: {}",
                        entry.getId(), nextAttemptNumber, entry.getToEmail(), errorMsg);
            } else {
                Duration delay = backoffDelayForAttempt(nextAttemptNumber);
                entry.setNextAttemptAt(attemptTime.plus(delay));
                log.warn("Email outbox {} attempt {}/{} to {} failed ({}); retrying in {}",
                        entry.getId(), nextAttemptNumber, maxAttempts, entry.getToEmail(), errorMsg, delay);
            }
            return false;
        }
    }

    static Duration backoffDelayForAttempt(int failedAttemptNumber) {
        int idx = Math.clamp(failedAttemptNumber - 1, 0, BACKOFF_STEPS.size() - 1);
        return BACKOFF_STEPS.get(idx);
    }
}
