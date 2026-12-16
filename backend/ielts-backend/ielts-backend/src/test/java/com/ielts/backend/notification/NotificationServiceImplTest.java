package com.ielts.backend.notification;

import com.ielts.backend.entity.Users;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.notification.dto.MarkAllReadResponse;
import com.ielts.backend.notification.dto.NotificationResponse;
import com.ielts.backend.notification.dto.UnreadCountResponse;
import com.ielts.backend.notification.entity.Notification;
import com.ielts.backend.notification.enums.NotificationType;
import com.ielts.backend.notification.repository.NotificationRepository;
import com.ielts.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    NotificationRepository notificationRepository;

    @Mock
    UserRepository userRepository;

    @InjectMocks
    NotificationServiceImpl service;

    @Test
    void notify_truncatesLongTitleAndPersists() {
        UUID recipientId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        when(userRepository.getReferenceById(recipientId)).thenReturn(Users.builder().id(recipientId).build());
        when(userRepository.getReferenceById(actorId)).thenReturn(Users.builder().id(actorId).build());

        String longTitle = "A".repeat(300);
        service.notify(recipientId, NotificationType.SUBMISSION_CREATED, longTitle, "msg", "/link",
                Map.of("k", "v"), actorId);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getTitle()).hasSize(255).endsWith("…");
        assertThat(captor.getValue().getIsRead()).isFalse();
        assertThat(captor.getValue().getLink()).isEqualTo("/link");
    }

    @Test
    void notifyMany_deduplicatesRecipients() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        when(userRepository.getReferenceById(u1)).thenReturn(Users.builder().id(u1).build());
        when(userRepository.getReferenceById(u2)).thenReturn(Users.builder().id(u2).build());

        service.notifyMany(List.of(u1, u2, u1), NotificationType.COURSE_DEACTIVATED, "Title", "Body", "/courses", null, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
        verify(notificationRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
    }

    @Test
    void listAndUnreadCount_returnUserScopedData() {
        UUID userId = UUID.randomUUID();
        Users user = Users.builder().id(userId).username("student_new").fullName("Student").build();
        Users actor = Users.builder().id(UUID.randomUUID()).fullName("Teacher").build();
        Notification n = Notification.builder()
                .id(UUID.randomUUID())
                .recipient(user)
                .actor(actor)
                .type(NotificationType.TEACHER_FEEDBACK)
                .title("Feedback")
                .isRead(false)
                .createdAt(LocalDateTime.now())
                .build();
        when(userRepository.findByUsername("student_new")).thenReturn(Optional.of(user));
        when(notificationRepository.findByRecipientIdAndIsReadFalse(eq(userId), any()))
                .thenReturn(new PageImpl<>(List.of(n)));
        when(notificationRepository.countByRecipientIdAndIsReadFalse(userId)).thenReturn(4L);

        Page<NotificationResponse> page = service.list("student_new", true, PageRequest.of(0, 10));
        UnreadCountResponse count = service.getUnreadCount("student_new");

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getActorName()).isEqualTo("Teacher");
        assertThat(count.count()).isEqualTo(4L);
    }

    @Test
    void markAsRead_marksOwnedNotification_andRejectsOthers() {
        UUID userId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        Users user = Users.builder().id(userId).username("student_new").build();
        Notification n = Notification.builder()
                .id(notifId)
                .recipient(user)
                .type(NotificationType.SUBMISSION_GRADED)
                .title("Graded")
                .isRead(false)
                .build();
        when(userRepository.findByUsername("student_new")).thenReturn(Optional.of(user));
        when(notificationRepository.findByIdAndRecipientId(notifId, userId)).thenReturn(Optional.of(n));
        when(notificationRepository.saveAndFlush(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationResponse res = service.markAsRead(notifId, "student_new");
        assertThat(res.getIsRead()).isTrue();
        assertThat(res.getReadAt()).isNotNull();

        UUID otherNotif = UUID.randomUUID();
        when(notificationRepository.findByIdAndRecipientId(otherNotif, userId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.markAsRead(otherNotif, "student_new"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void markAllAsRead_andDelete_enforceOwnership() {
        UUID userId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        Users user = Users.builder().id(userId).username("student_new").build();
        when(userRepository.findByUsername("student_new")).thenReturn(Optional.of(user));
        when(notificationRepository.markAllAsRead(eq(userId), any(LocalDateTime.class))).thenReturn(3);

        MarkAllReadResponse res = service.markAllAsRead("student_new");
        assertThat(res.updated()).isEqualTo(3);

        when(notificationRepository.deleteByIdAndRecipientId(notifId, userId)).thenReturn(0L);
        assertThatThrownBy(() -> service.delete(notifId, "student_new"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
