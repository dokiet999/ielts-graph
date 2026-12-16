package com.ielts.backend.job;

import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Enrollment;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.notification.event.CourseStartingSoonEvent;
import com.ielts.backend.notification.event.DeadlineReminderEvent;
import com.ielts.backend.repository.CourseRepository;
import com.ielts.backend.repository.EnrollmentRepository;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeadlineReminderJobTest {

    @Mock
    ExerciseRepository exerciseRepository;

    @Mock
    CourseRepository courseRepository;

    @Mock
    EnrollmentRepository enrollmentRepository;

    @Mock
    UserSubmissionRepository userSubmissionRepository;

    @Mock
    ApplicationEventPublisher eventPublisher;

    @InjectMocks
    DeadlineReminderJob job;

    @Test
    void sendUpcomingReminders_skipsSubmittedStudents_andEmitsCourseStartEvents() {
        UUID courseId = UUID.randomUUID();
        UUID exId = UUID.randomUUID();
        UUID submittedStudentId = UUID.randomUUID();
        UUID pendingStudentId = UUID.randomUUID();

        Course course = Course.builder()
                .id(courseId)
                .title("IELTS Writing 6.5")
                .startDate(LocalDateTime.now().plusHours(12))
                .build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).build();
        Lesson lesson = Lesson.builder().id(UUID.randomUUID()).section(section).build();
        Exercise exercise = Exercise.builder()
                .id(exId)
                .title("Task 2 Essay")
                .lesson(lesson)
                .dueAt(LocalDateTime.now().plusHours(10))
                .build();

        Users submittedUser = Users.builder().id(submittedStudentId).email("done@ielts.local").fullName("Done").build();
        Users pendingUser = Users.builder().id(pendingStudentId).email("todo@ielts.local").fullName("Todo").build();
        List<Enrollment> enrollments = List.of(
                Enrollment.builder().user(submittedUser).build(),
                Enrollment.builder().user(pendingUser).build()
        );

        // First call is 24h window -> returns exercise; second call is 1h window -> empty
        when(exerciseRepository.findDueInWindow(any(), any(), eq(ContentStatus.APPROVED)))
                .thenReturn(List.of(exercise))
                .thenReturn(List.of());
        when(courseRepository.findStartingInWindow(any(), any(), eq(ContentStatus.APPROVED)))
                .thenReturn(List.of(course));
        when(enrollmentRepository.findActiveWithUserByCourseId(courseId)).thenReturn(enrollments);
        when(userSubmissionRepository.findUserIdsSubmittedNonFailed(exId, SubmissionStatus.FAILED))
                .thenReturn(Set.of(submittedStudentId));

        int total = job.sendUpcomingReminders();

        // 1 exercise deadline reminder (pendingUser only) + 2 course starting soon events (both enrolled students)
        assertThat(total).isEqualTo(3);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(3)).publishEvent(captor.capture());

        List<DeadlineReminderEvent> deadlineEvents = captor.getAllValues().stream()
                .filter(DeadlineReminderEvent.class::isInstance)
                .map(DeadlineReminderEvent.class::cast)
                .toList();
        assertThat(deadlineEvents).hasSize(1);
        assertThat(deadlineEvents.get(0).studentId()).isEqualTo(pendingStudentId);
        assertThat(deadlineEvents.get(0).milestone()).isEqualTo(DeadlineReminderEvent.Milestone.HOURS_24);

        List<CourseStartingSoonEvent> courseStartEvents = captor.getAllValues().stream()
                .filter(CourseStartingSoonEvent.class::isInstance)
                .map(CourseStartingSoonEvent.class::cast)
                .toList();
        assertThat(courseStartEvents).hasSize(2);
    }
}
