package com.ielts.backend.notification.email;

import com.ielts.backend.entity.Users;
import com.ielts.backend.notification.entity.EmailOutbox;
import com.ielts.backend.notification.enums.EmailStatus;
import com.ielts.backend.notification.repository.EmailOutboxRepository;
import com.ielts.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailOutboxServiceTest {

    @Mock
    EmailOutboxRepository emailOutboxRepository;

    @Mock
    UserRepository userRepository;

    @InjectMocks
    EmailOutboxService service;

    @Test
    void enqueue_savesPendingEntry() {
        UUID userId = UUID.randomUUID();
        when(emailOutboxRepository.existsByDedupKey("KEY-1")).thenReturn(false);

        boolean ok = service.enqueue(userId, "student@ielts.local", "teacher-feedback",
                "Subject", Map.of("scoreText", "7.0"), "KEY-1");

        assertThat(ok).isTrue();
        ArgumentCaptor<EmailOutbox> captor = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(emailOutboxRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(EmailStatus.PENDING);
        assertThat(captor.getValue().getAttempts()).isEqualTo(0);
        assertThat(captor.getValue().getDedupKey()).isEqualTo("KEY-1");
    }

    @Test
    void enqueue_skipsDuplicateDedupKeyAndBlankEmail() {
        when(emailOutboxRepository.existsByDedupKey("DUP-1")).thenReturn(true);

        assertThat(service.enqueue(UUID.randomUUID(), "a@b.com", "tpl", "sub", Map.of(), "DUP-1")).isFalse();
        assertThat(service.enqueue(UUID.randomUUID(), "   ", "tpl", "sub", Map.of(), null)).isFalse();
        verify(emailOutboxRepository, never()).save(any());
    }

    @Test
    void enqueueForUserId_enrichesRecipientName() {
        UUID userId = UUID.randomUUID();
        Users user = Users.builder().id(userId).email("st@ielts.local").fullName("Tran B").build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        boolean ok = service.enqueueForUserId(userId, "enrollment-confirmed", "Welcome", Map.of("courseTitle", "C1"), null);

        assertThat(ok).isTrue();
        ArgumentCaptor<EmailOutbox> captor = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(emailOutboxRepository).save(captor.capture());
        assertThat(captor.getValue().getPayload()).containsEntry("recipientName", "Tran B");
        assertThat(captor.getValue().getToEmail()).isEqualTo("st@ielts.local");
    }
}
