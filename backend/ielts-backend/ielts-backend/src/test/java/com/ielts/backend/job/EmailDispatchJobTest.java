package com.ielts.backend.job;

import com.ielts.backend.notification.email.EmailSender;
import com.ielts.backend.notification.email.EmailTemplateRenderer;
import com.ielts.backend.notification.entity.EmailOutbox;
import com.ielts.backend.notification.enums.EmailStatus;
import com.ielts.backend.notification.repository.EmailOutboxRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailDispatchJobTest {

    @Mock
    EmailOutboxRepository emailOutboxRepository;

    @Mock
    EmailTemplateRenderer templateRenderer;

    @Mock
    EmailSender emailSender;

    @Test
    void dispatchPendingEmails_marksSentOnSuccess() throws Exception {
        EmailOutbox row = EmailOutbox.builder()
                .id(UUID.randomUUID())
                .toEmail("student@ielts.local")
                .template("teacher-feedback")
                .subject("Feedback")
                .payload(Map.of("teacherName", "Ms. Lan"))
                .status(EmailStatus.PENDING)
                .attempts(0)
                .nextAttemptAt(LocalDateTime.now().minusSeconds(5))
                .build();
        when(emailOutboxRepository.claimDueBatch(any(LocalDateTime.class), eq(20))).thenReturn(List.of(row));
        when(templateRenderer.render(eq("teacher-feedback"), anyMap())).thenReturn("<html>ok</html>");

        EmailDispatchJob job = new EmailDispatchJob(emailOutboxRepository, templateRenderer, emailSender, 20, 5);
        int sent = job.dispatchPendingEmails();

        assertThat(sent).isEqualTo(1);
        assertThat(row.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(row.getAttempts()).isEqualTo(1);
        assertThat(row.getSentAt()).isNotNull();
        assertThat(row.getLastError()).isNull();
        verify(emailSender).sendHtml("student@ielts.local", "Feedback", "<html>ok</html>");
    }

    @Test
    void dispatchPendingEmails_retriesWithBackoff_andFailsAtMaxAttempts() throws Exception {
        LocalDateTime before = LocalDateTime.now();
        EmailOutbox retryRow = EmailOutbox.builder()
                .id(UUID.randomUUID())
                .toEmail("retry@ielts.local")
                .template("deadline-reminder")
                .subject("Due soon")
                .payload(Map.of())
                .status(EmailStatus.PENDING)
                .attempts(0)
                .nextAttemptAt(before.minusSeconds(10))
                .build();
        EmailOutbox lastTryRow = EmailOutbox.builder()
                .id(UUID.randomUUID())
                .toEmail("fail@ielts.local")
                .template("deadline-reminder")
                .subject("Final try")
                .payload(Map.of())
                .status(EmailStatus.PENDING)
                .attempts(4)
                .nextAttemptAt(before.minusSeconds(10))
                .build();
        when(emailOutboxRepository.claimDueBatch(any(LocalDateTime.class), anyInt()))
                .thenReturn(List.of(retryRow, lastTryRow));
        when(templateRenderer.render(anyString(), anyMap())).thenReturn("<html>body</html>");
        doThrow(new RuntimeException("SMTP timeout")).when(emailSender).sendHtml(anyString(), anyString(), anyString());

        EmailDispatchJob job = new EmailDispatchJob(emailOutboxRepository, templateRenderer, emailSender, 20, 5);
        int sent = job.dispatchPendingEmails();

        assertThat(sent).isZero();
        assertThat(retryRow.getStatus()).isEqualTo(EmailStatus.PENDING);
        assertThat(retryRow.getAttempts()).isEqualTo(1);
        assertThat(retryRow.getNextAttemptAt()).isAfter(before.plusSeconds(50));
        assertThat(retryRow.getLastError()).contains("SMTP timeout");

        assertThat(lastTryRow.getStatus()).isEqualTo(EmailStatus.FAILED);
        assertThat(lastTryRow.getAttempts()).isEqualTo(5);
        assertThat(lastTryRow.getLastError()).contains("SMTP timeout");

        assertThat(EmailDispatchJob.backoffDelayForAttempt(1)).isEqualTo(Duration.ofMinutes(1));
        assertThat(EmailDispatchJob.backoffDelayForAttempt(2)).isEqualTo(Duration.ofMinutes(5));
        assertThat(EmailDispatchJob.backoffDelayForAttempt(3)).isEqualTo(Duration.ofMinutes(30));
        assertThat(EmailDispatchJob.backoffDelayForAttempt(4)).isEqualTo(Duration.ofHours(2));
    }
}
