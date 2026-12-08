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
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;

    @EventListener
    public void onSubmissionCreated(SubmissionCreatedEvent event) {
        if (event.teacherId() == null || event.teacherId().equals(event.studentId())) {
            return;
        }
        String skill = skillLabel(event.skillType());
        String student = fallback(event.studentName(), "Học viên");
        String exercise = fallback(event.exerciseTitle(), "bài tập");
        String title = student + " vừa nộp bài " + skill;
        String message = event.courseTitle() != null
                ? "Bài \"" + exercise + "\" trong khóa \"" + event.courseTitle() + "\" đang chờ xem hoặc nhận xét."
                : "Bài \"" + exercise + "\" đã được nộp.";
        Map<String, Object> meta = metaMap(
                "submissionId", event.submissionId(),
                "exerciseId", event.exerciseId(),
                "courseId", event.courseId(),
                "skillType", event.skillType() != null ? event.skillType().name() : null);

        notificationService.notify(
                event.teacherId(),
                NotificationType.SUBMISSION_CREATED,
                title,
                message,
                "/teacher/submissions/" + event.submissionId(),
                meta,
                event.studentId());
    }

    @EventListener
    public void onSubmissionGraded(SubmissionGradedEvent event) {
        if (event.studentId() == null) {
            return;
        }
        String skill = skillLabel(event.skillType());
        String exercise = fallback(event.exerciseTitle(), "bài tập");
        String scoreText = formatScore(event.score());
        String title = scoreText != null
                ? "Bài " + skill + " đã có điểm: Band " + scoreText
                : "Bài " + skill + " đã được chấm xong";
        String message = "Hệ thống AI đã hoàn tất chấm bài \"" + exercise + "\". Nhấn để xem chi tiết nhận xét.";
        Map<String, Object> meta = metaMap(
                "submissionId", event.submissionId(),
                "exerciseId", event.exerciseId(),
                "skillType", event.skillType() != null ? event.skillType().name() : null,
                "score", event.score());

        notificationService.notify(
                event.studentId(),
                NotificationType.SUBMISSION_GRADED,
                title,
                message,
                "/submissions/" + event.submissionId(),
                meta,
                null);
    }

    @EventListener
    public void onGradingFailed(GradingFailedEvent event) {
        if (event.studentId() == null) {
            return;
        }
        String skill = skillLabel(event.skillType());
        String exercise = fallback(event.exerciseTitle(), "bài tập");
        String title = "Chấm bài " + skill + " không thành công";
        String message = "Bài \"" + exercise + "\" gặp sự cố khi chấm tự động. Lượt làm bài đã được hoàn lại để bạn nộp lại.";
        Map<String, Object> meta = metaMap(
                "submissionId", event.submissionId(),
                "exerciseId", event.exerciseId(),
                "skillType", event.skillType() != null ? event.skillType().name() : null,
                "errorCode", event.errorCode());

        notificationService.notify(
                event.studentId(),
                NotificationType.GRADING_FAILED,
                title,
                message,
                "/history",
                meta,
                null);
    }

    @EventListener
    public void onTeacherFeedback(TeacherFeedbackEvent event) {
        if (event.studentId() == null) {
            return;
        }
        String teacher = fallback(event.teacherName(), "Giảng viên");
        String exercise = fallback(event.exerciseTitle(), "bài tập");
        String scoreText = formatScore(event.teacherScore());
        String title = scoreText != null
                ? teacher + " đã chấm bài: " + scoreText
                : teacher + " đã nhận xét bài làm của bạn";
        String message = "Bài \"" + exercise + "\" vừa nhận được phản hồi từ " + teacher + ".";
        Map<String, Object> meta = metaMap(
                "submissionId", event.submissionId(),
                "exerciseId", event.exerciseId(),
                "skillType", event.skillType() != null ? event.skillType().name() : null,
                "teacherScore", event.teacherScore());

        notificationService.notify(
                event.studentId(),
                NotificationType.TEACHER_FEEDBACK,
                title,
                message,
                "/submissions/" + event.submissionId(),
                meta,
                event.teacherId());
    }

    @EventListener
    public void onFinalTestAccess(FinalTestAccessEvent event) {
        if (event.studentId() == null) {
            return;
        }
        String section = fallback(event.sectionTitle(), "giai đoạn");
        String course = fallback(event.courseTitle(), "khóa học");
        NotificationType type = event.unlocked()
                ? NotificationType.FINAL_TEST_UNLOCKED
                : NotificationType.FINAL_TEST_LOCKED;
        String title = event.unlocked()
                ? "Bài kiểm tra cuối giai đoạn đã được mở khóa"
                : "Bài kiểm tra cuối giai đoạn đã được khóa lại";
        String message;
        if (event.unlocked()) {
            String deadlinePart = event.deadlineDays() != null && event.deadlineDays() > 0
                    ? " Bạn có " + event.deadlineDays() + " ngày để hoàn thành."
                    : "";
            message = "Final Test của \"" + section + "\" (" + course + ") đã sẵn sàng." + deadlinePart;
        } else {
            message = "Quyền làm Final Test của \"" + section + "\" (" + course + ") đã được thu hồi.";
        }
        Map<String, Object> meta = metaMap(
                "courseId", event.courseId(),
                "sectionId", event.sectionId(),
                "deadlineDays", event.deadlineDays());

        notificationService.notify(
                event.studentId(),
                type,
                title,
                message,
                "/learn/" + event.courseId() + "/" + event.sectionId() + "/final-test",
                meta,
                event.actorId());
    }

    @EventListener
    public void onEnrollmentCreated(EnrollmentCreatedEvent event) {
        String course = fallback(event.courseTitle(), "khóa học");
        Map<String, Object> meta = metaMap("courseId", event.courseId());

        if (event.studentId() != null) {
            notificationService.notify(
                    event.studentId(),
                    NotificationType.ENROLLMENT_CONFIRMED,
                    "Ghi danh khóa học thành công",
                    "Bạn đã tham gia khóa học \"" + course + "\". Chúc bạn học tốt!",
                    "/courses/" + event.courseId(),
                    meta,
                    null);
        }

        if (event.teacherId() != null && !event.teacherId().equals(event.studentId())) {
            String student = fallback(event.studentName(), "Một học viên");
            notificationService.notify(
                    event.teacherId(),
                    NotificationType.NEW_ENROLLMENT,
                    student + " vừa ghi danh khóa học",
                    student + " đã tham gia khóa học \"" + course + "\".",
                    "/teacher/courses/" + event.courseId() + "/students",
                    meta,
                    event.studentId());
        }
    }

    @EventListener
    public void onContentReview(ContentReviewEvent event) {
        boolean isCourse = event.targetType() == ContentReviewEvent.TargetType.COURSE;
        String courseTitle = fallback(event.courseTitle(), "khóa học");
        String lessonTitle = fallback(event.lessonTitle(), "bài học");
        Map<String, Object> meta = metaMap(
                "courseId", event.courseId(),
                "lessonId", event.lessonId());

        if (event.action() == ContentReviewEvent.Action.SUBMITTED) {
            List<UUID> adminIds = activeAdminIds();
            if (adminIds.isEmpty()) {
                return;
            }
            String teacher = fallback(event.teacherName(), "Giảng viên");
            NotificationType type = isCourse ? NotificationType.COURSE_SUBMITTED : NotificationType.LESSON_SUBMITTED;
            String title = isCourse
                    ? "Có khóa học mới chờ kiểm duyệt"
                    : "Có bài học mới chờ kiểm duyệt";
            String message = isCourse
                    ? teacher + " đã gửi duyệt khóa học \"" + courseTitle + "\"."
                    : teacher + " đã gửi duyệt bài học \"" + lessonTitle + "\" trong khóa \"" + courseTitle + "\".";
            String link = isCourse ? "/admin/courses/" + event.courseId() : "/admin/reviews";

            notificationService.notifyMany(adminIds, type, title, message, link, meta, event.actorId());
            return;
        }

        if (event.teacherId() == null) {
            return;
        }
        boolean approved = event.action() == ContentReviewEvent.Action.APPROVED;
        NotificationType type;
        if (isCourse) {
            type = approved ? NotificationType.COURSE_APPROVED : NotificationType.COURSE_REJECTED;
        } else {
            type = approved ? NotificationType.LESSON_APPROVED : NotificationType.LESSON_REJECTED;
        }
        String title;
        if (isCourse) {
            title = approved ? "Khóa học đã được phê duyệt" : "Khóa học chưa được phê duyệt";
        } else {
            title = approved ? "Bài học đã được phê duyệt" : "Bài học chưa được phê duyệt";
        }
        String targetDesc = isCourse
                ? "Khóa học \"" + courseTitle + "\""
                : "Bài học \"" + lessonTitle + "\" (" + courseTitle + ")";
        String noteSuffix = event.note() != null && !event.note().isBlank()
                ? " Ghi chú: " + event.note().trim()
                : "";
        String message = approved
                ? targetDesc + " đã được quản trị viên phê duyệt và xuất bản." + noteSuffix
                : targetDesc + " bị từ chối kiểm duyệt." + noteSuffix;

        notificationService.notify(
                event.teacherId(),
                type,
                title,
                message,
                "/teacher/courses/" + event.courseId(),
                meta,
                event.actorId());
    }

    @EventListener
    public void onCourseDeactivated(CourseDeactivatedEvent event) {
        String course = fallback(event.courseTitle(), "khóa học");
        String reasonPart = event.reason() != null && !event.reason().isBlank()
                ? " Lý do: " + event.reason().trim()
                : "";
        Map<String, Object> meta = metaMap("courseId", event.courseId());

        if (event.teacherId() != null) {
            notificationService.notify(
                    event.teacherId(),
                    NotificationType.COURSE_DEACTIVATED,
                    "Khóa học đã bị tạm dừng",
                    "Khóa học \"" + course + "\" đã bị quản trị viên tạm dừng." + reasonPart,
                    "/teacher/courses/" + event.courseId(),
                    meta,
                    null);
        }

        List<UUID> studentIds = enrollmentRepository.findActiveWithUserByCourseId(event.courseId()).stream()
                .map(Enrollment::getUser)
                .map(Users::getId)
                .filter(id -> !id.equals(event.teacherId()))
                .toList();
        if (!studentIds.isEmpty()) {
            notificationService.notifyMany(
                    studentIds,
                    NotificationType.COURSE_DEACTIVATED,
                    "Khóa học tạm ngừng hoạt động",
                    "Khóa học \"" + course + "\" mà bạn đang theo học đã tạm dừng." + reasonPart,
                    "/courses",
                    meta,
                    null);
        }
    }

    @EventListener
    public void onTeacherRegistered(TeacherRegisteredEvent event) {
        List<UUID> adminIds = activeAdminIds();
        if (adminIds.isEmpty()) {
            return;
        }
        String teacher = fallback(event.teacherName(), event.teacherUsername());
        String title = "Tài khoản giảng viên mới chờ duyệt";
        String message = teacher + " (" + event.teacherEmail() + ") vừa đăng ký tài khoản giảng viên.";
        Map<String, Object> meta = metaMap("teacherId", event.teacherId());

        notificationService.notifyMany(
                adminIds,
                NotificationType.TEACHER_PENDING_APPROVAL,
                title,
                message,
                "/admin/teachers",
                meta,
                event.teacherId());
    }

    private List<UUID> activeAdminIds() {
        return userRepository.findByRoleAndStatusAndIsActiveTrue(Role.ADMIN, UserStatus.ACTIVE).stream()
                .map(Users::getId)
                .toList();
    }

    private static String skillLabel(SkillType skillType) {
        if (skillType == null) {
            return "luyện tập";
        }
        return switch (skillType) {
            case WRITING -> "Writing";
            case SPEAKING -> "Speaking";
            case READING -> "Reading";
            case LISTENING -> "Listening";
        };
    }

    private static String fallback(String value, String defaultValue) {
        return value != null && !value.isBlank() ? value.trim() : defaultValue;
    }

    private static String formatScore(BigDecimal score) {
        if (score == null) {
            return null;
        }
        BigDecimal stripped = score.stripTrailingZeros();
        return stripped.scale() < 1 ? score.setScale(1, java.math.RoundingMode.HALF_UP).toPlainString() : stripped.toPlainString();
    }

    private static Map<String, Object> metaMap(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            Object val = keyValues[i + 1];
            if (val != null) {
                map.put(String.valueOf(keyValues[i]), val instanceof UUID ? val.toString() : val);
            }
        }
        return map;
    }
}
