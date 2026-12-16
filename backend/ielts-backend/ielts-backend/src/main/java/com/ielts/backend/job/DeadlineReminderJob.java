package com.ielts.backend.job;

import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Enrollment;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.notification.event.CourseStartingSoonEvent;
import com.ielts.backend.notification.event.DeadlineReminderEvent;
import com.ielts.backend.notification.event.DeadlineReminderEvent.Milestone;
import com.ielts.backend.repository.CourseRepository;
import com.ielts.backend.repository.EnrollmentRepository;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Periodically scans for upcoming exercise deadlines (24h and 1h) and courses starting within 24h,
 * emitting domain events for enrolled learners who have not submitted yet. Deduplication is enforced
 * downstream via {@code dedup_key} on both {@code notifications} and {@code email_outbox}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeadlineReminderJob {

    private final ExerciseRepository exerciseRepository;
    private final CourseRepository courseRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserSubmissionRepository userSubmissionRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Scheduled(
            initialDelayString = "${app.notification.deadline-check-initial-delay-ms:60000}",
            fixedDelayString = "${app.notification.deadline-check-delay-ms:900000}")
    @Transactional
    public int sendUpcomingReminders() {
        LocalDateTime now = LocalDateTime.now();
        int dispatched = 0;
        dispatched += processExerciseWindow(now, now.plusHours(24), Milestone.HOURS_24);
        dispatched += processExerciseWindow(now, now.plusHours(1), Milestone.HOUR_1);
        dispatched += processCoursesStartingSoon(now, now.plusHours(24));
        if (dispatched > 0) {
            log.debug("DeadlineReminderJob emitted {} reminder event(s)", dispatched);
        }
        return dispatched;
    }

    private int processExerciseWindow(LocalDateTime from, LocalDateTime to, Milestone milestone) {
        List<Exercise> exercises = exerciseRepository.findDueInWindow(from, to, ContentStatus.APPROVED);
        if (exercises.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Exercise exercise : exercises) {
            Course course = exercise.getLesson().getSection().getCourse();
            List<Enrollment> enrollments = enrollmentRepository.findActiveWithUserByCourseId(course.getId());
            if (enrollments.isEmpty()) {
                continue;
            }
            Set<UUID> submittedUserIds = userSubmissionRepository
                    .findUserIdsSubmittedNonFailed(exercise.getId(), SubmissionStatus.FAILED);
            for (Enrollment enrollment : enrollments) {
                Users student = enrollment.getUser();
                if (student == null || student.getId() == null || submittedUserIds.contains(student.getId())) {
                    continue;
                }
                eventPublisher.publishEvent(new DeadlineReminderEvent(
                        exercise.getId(),
                        exercise.getTitle(),
                        course.getId(),
                        course.getTitle(),
                        student.getId(),
                        student.getEmail(),
                        student.getFullName(),
                        exercise.getDueAt(),
                        milestone));
                count++;
            }
        }
        return count;
    }

    private int processCoursesStartingSoon(LocalDateTime from, LocalDateTime to) {
        List<Course> courses = courseRepository.findStartingInWindow(from, to, ContentStatus.APPROVED);
        if (courses.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (Course course : courses) {
            List<Enrollment> enrollments = enrollmentRepository.findActiveWithUserByCourseId(course.getId());
            for (Enrollment enrollment : enrollments) {
                Users student = enrollment.getUser();
                if (student == null || student.getId() == null) {
                    continue;
                }
                eventPublisher.publishEvent(new CourseStartingSoonEvent(
                        course.getId(),
                        course.getTitle(),
                        student.getId(),
                        student.getEmail(),
                        student.getFullName(),
                        course.getStartDate()));
                count++;
            }
        }
        return count;
    }
}
