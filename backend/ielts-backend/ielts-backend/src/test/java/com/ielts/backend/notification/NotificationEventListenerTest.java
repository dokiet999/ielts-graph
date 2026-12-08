package com.ielts.backend.notification;

import com.ielts.backend.entity.Enrollment;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.UserStatus;
import com.ielts.backend.notification.enums.NotificationType;
import com.ielts.backend.notification.event.ContentReviewEvent;
import com.ielts.backend.notification.event.CourseDeactivatedEvent;
import com.ielts.backend.notification.event.EnrollmentCreatedEvent;
import com.ielts.backend.notification.event.FinalTestAccessEvent;
import com.ielts.backend.notification.event.GradingFailedEvent;
import com.ielts.backend.notification.event.SubmissionCreatedEvent;
import com.ielts.backend.notification.event.SubmissionGradedEvent;
import com.ielts.backend.notification.event.TeacherFeedbackEvent;
import com.ielts.backend.notification.event.TeacherRegisteredEvent;
import com.ielts.backend.repository.EnrollmentRepository;
import com.ielts.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    NotificationService notificationService;

    @Mock
    UserRepository userRepository;

    @Mock
    EnrollmentRepository enrollmentRepository;

    @InjectMocks
    NotificationEventListener listener;

    @Test
    void onSubmissionCreated_notifiesTeacherWithTeacherSubmissionLink() {
        UUID subId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        listener.onSubmissionCreated(new SubmissionCreatedEvent(
                subId, studentId, "Nguyen Van A", exerciseId, "Task 2 Essay",
                SkillType.WRITING, courseId, "IELTS Writing Pro", teacherId));

        verify(notificationService).notify(
                eq(teacherId),
                eq(NotificationType.SUBMISSION_CREATED),
                contains("Nguyen Van A"),
                contains("Task 2 Essay"),
                eq("/teacher/submissions/" + subId),
                anyMap(),
                eq(studentId));
    }

    @Test
    void onSubmissionCreated_skipsWhenNoTeacher() {
        listener.onSubmissionCreated(new SubmissionCreatedEvent(
                UUID.randomUUID(), UUID.randomUUID(), "Student", UUID.randomUUID(), "Standalone Drill",
                SkillType.WRITING, null, null, null));

        verifyNoInteractions(notificationService);
    }

    @Test
    void onSubmissionGraded_notifiesStudentWithBandScore() {
        UUID subId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();

        listener.onSubmissionGraded(new SubmissionGradedEvent(
                subId, studentId, exerciseId, "Speaking Part 2", SkillType.SPEAKING, new BigDecimal("7.50")));

        verify(notificationService).notify(
                eq(studentId),
                eq(NotificationType.SUBMISSION_GRADED),
                contains("7.5"),
                contains("Speaking Part 2"),
                eq("/submissions/" + subId),
                anyMap(),
                isNull());
    }

    @Test
    void onGradingFailed_notifiesStudent() {
        UUID subId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();

        listener.onGradingFailed(new GradingFailedEvent(
                subId, studentId, exerciseId, "Essay 1", SkillType.WRITING, "GRADING_TIMEOUT"));

        verify(notificationService).notify(
                eq(studentId),
                eq(NotificationType.GRADING_FAILED),
                contains("Writing"),
                contains("Essay 1"),
                eq("/history"),
                anyMap(),
                isNull());
    }

    @Test
    void onTeacherFeedback_notifiesStudent() {
        UUID subId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID exerciseId = UUID.randomUUID();

        listener.onTeacherFeedback(new TeacherFeedbackEvent(
                subId, studentId, teacherId, "Ms. Lan", exerciseId, "Task 1", SkillType.WRITING, new BigDecimal("6.50")));

        verify(notificationService).notify(
                eq(studentId),
                eq(NotificationType.TEACHER_FEEDBACK),
                contains("6.5"),
                contains("Ms. Lan"),
                eq("/submissions/" + subId),
                anyMap(),
                eq(teacherId));
    }

    @Test
    void onFinalTestAccess_handlesUnlockAndLock() {
        UUID courseId = UUID.randomUUID();
        UUID sectionId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        listener.onFinalTestAccess(new FinalTestAccessEvent(
                courseId, "Reading 6.0", sectionId, "Stage 1", studentId, teacherId, "Teacher", true, 5));

        verify(notificationService).notify(
                eq(studentId),
                eq(NotificationType.FINAL_TEST_UNLOCKED),
                contains("mở khóa"),
                contains("5 ngày"),
                eq("/learn/" + courseId + "/" + sectionId + "/final-test"),
                anyMap(),
                eq(teacherId));

        listener.onFinalTestAccess(new FinalTestAccessEvent(
                courseId, "Reading 6.0", sectionId, "Stage 1", studentId, teacherId, "Teacher", false, null));

        verify(notificationService).notify(
                eq(studentId),
                eq(NotificationType.FINAL_TEST_LOCKED),
                contains("khóa lại"),
                contains("Stage 1"),
                eq("/learn/" + courseId + "/" + sectionId + "/final-test"),
                anyMap(),
                eq(teacherId));
    }

    @Test
    void onEnrollmentCreated_notifiesBothStudentAndTeacher() {
        UUID courseId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();

        listener.onEnrollmentCreated(new EnrollmentCreatedEvent(
                courseId, "IELTS Listening", studentId, "Minh", teacherId));

        verify(notificationService).notify(
                eq(studentId),
                eq(NotificationType.ENROLLMENT_CONFIRMED),
                contains("thành công"),
                contains("IELTS Listening"),
                eq("/courses/" + courseId),
                anyMap(),
                isNull());
        verify(notificationService).notify(
                eq(teacherId),
                eq(NotificationType.NEW_ENROLLMENT),
                contains("Minh"),
                contains("IELTS Listening"),
                eq("/teacher/courses/" + courseId + "/students"),
                anyMap(),
                eq(studentId));
    }

    @Test
    void onContentReview_submittedNotifiesAdmins_decisionNotifiesTeacher() {
        UUID adminId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        Users admin = Users.builder().id(adminId).role(Role.ADMIN).status(UserStatus.ACTIVE).isActive(true).build();
        when(userRepository.findByRoleAndStatusAndIsActiveTrue(Role.ADMIN, UserStatus.ACTIVE))
                .thenReturn(List.of(admin));

        listener.onContentReview(new ContentReviewEvent(
                ContentReviewEvent.TargetType.COURSE, ContentReviewEvent.Action.SUBMITTED,
                courseId, "Writing 7.0", null, null, teacherId, "Teacher A", teacherId, "Teacher A", null));

        verify(notificationService).notifyMany(
                eq(List.of(adminId)),
                eq(NotificationType.COURSE_SUBMITTED),
                contains("khóa học"),
                contains("Writing 7.0"),
                eq("/admin/courses/" + courseId),
                anyMap(),
                eq(teacherId));

        listener.onContentReview(new ContentReviewEvent(
                ContentReviewEvent.TargetType.COURSE, ContentReviewEvent.Action.REJECTED,
                courseId, "Writing 7.0", null, null, teacherId, "Teacher A", adminId, "Admin", "Thiếu đề bài"));

        verify(notificationService).notify(
                eq(teacherId),
                eq(NotificationType.COURSE_REJECTED),
                contains("chưa được phê duyệt"),
                contains("Thiếu đề bài"),
                eq("/teacher/courses/" + courseId),
                anyMap(),
                eq(adminId));
    }

    @Test
    void onCourseDeactivated_notifiesTeacherAndEnrolledStudents() {
        UUID courseId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        Enrollment enrollment = Enrollment.builder()
                .user(Users.builder().id(studentId).build())
                .build();
        when(enrollmentRepository.findActiveWithUserByCourseId(courseId)).thenReturn(List.of(enrollment));

        listener.onCourseDeactivated(new CourseDeactivatedEvent(courseId, "Speaking 6.5", teacherId, "Bảo trì nội dung"));

        verify(notificationService).notify(
                eq(teacherId),
                eq(NotificationType.COURSE_DEACTIVATED),
                contains("tạm dừng"),
                contains("Bảo trì nội dung"),
                eq("/teacher/courses/" + courseId),
                anyMap(),
                isNull());
        verify(notificationService).notifyMany(
                eq(List.of(studentId)),
                eq(NotificationType.COURSE_DEACTIVATED),
                contains("tạm ngừng"),
                contains("Bảo trì nội dung"),
                eq("/courses"),
                anyMap(),
                isNull());
    }

    @Test
    void onTeacherRegistered_notifiesAllActiveAdmins() {
        UUID adminId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        Users admin = Users.builder().id(adminId).role(Role.ADMIN).status(UserStatus.ACTIVE).isActive(true).build();
        when(userRepository.findByRoleAndStatusAndIsActiveTrue(Role.ADMIN, UserStatus.ACTIVE))
                .thenReturn(List.of(admin));

        listener.onTeacherRegistered(new TeacherRegisteredEvent(
                teacherId, "New Teacher", "new_teacher", "new@ielts.local"));

        verify(notificationService).notifyMany(
                eq(List.of(adminId)),
                eq(NotificationType.TEACHER_PENDING_APPROVAL),
                contains("giảng viên mới"),
                contains("new@ielts.local"),
                eq("/admin/teachers"),
                anyMap(),
                eq(teacherId));
    }
}
