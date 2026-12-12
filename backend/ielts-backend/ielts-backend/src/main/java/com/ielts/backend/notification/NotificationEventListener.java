package com.ielts.backend.notification;

import com.ielts.backend.entity.Enrollment;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.UserStatus;
import com.ielts.backend.notification.email.EmailOutboxService;
import com.ielts.backend.notification.enums.NotificationType;
import com.ielts.backend.notification.event.AccountStatusEvent;
import com.ielts.backend.notification.event.AiQuotaAlertEvent;
import com.ielts.backend.notification.event.ContentReviewEvent;
import com.ielts.backend.notification.event.CourseDeactivatedEvent;
import com.ielts.backend.notification.event.CourseStartingSoonEvent;
import com.ielts.backend.notification.event.DeadlineReminderEvent;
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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private static final DateTimeFormatter VI_DATE_TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    private final NotificationService notificationService;
    private final EmailOutboxService emailOutboxService;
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
        boolean quotaOrKeyError = "LLM_QUOTA_EXHAUSTED".equals(event.errorCode())
                || "LLM_API_KEY_INVALID".equals(event.errorCode());
        String title = quotaOrKeyError
                ? "Hệ thống chấm AI tạm hết hạn mức"
                : "Chấm bài " + skill + " không thành công";
        String message = quotaOrKeyError
                ? "Hệ thống chấm AI hiện hết hạn mức. Bài \"" + exercise + "\" đã được lưu an toàn và không bị trừ lượt — bạn có thể mở bài để bấm \"Chấm lại\" sau hoặc chờ giảng viên chấm."
                : "Bài \"" + exercise + "\" gặp sự cố khi chấm tự động. Lượt làm bài đã được hoàn lại để bạn nộp lại.";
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
                "/submissions/" + event.submissionId(),
                meta,
                null);
    }

    @EventListener
    public void onAiQuotaAlert(AiQuotaAlertEvent event) {
        List<UUID> adminIds = activeAdminIds();
        if (adminIds.isEmpty()) {
            return;
        }
        String code = fallback(event.errorCode(), "LLM_QUOTA_EXHAUSTED");
        boolean invalidKey = "LLM_API_KEY_INVALID".equals(code);
        String title = invalidKey
                ? "Cảnh báo: Gemini API key không hợp lệ hoặc hết hạn"
                : "Cảnh báo: Hết hạn mức Gemini API khi chấm bài";
        String message = invalidKey
                ? "Tất cả Gemini API key đều bị từ chối (401/403/invalid). Vui lòng kiểm tra và cập nhật GEMINI_API_KEYS."
                : "Tất cả Gemini API key và model dự phòng đã hết hạn mức (" + code + "). Vui lòng bổ sung key mới vào GEMINI_API_KEYS để học viên chấm lại bài.";
        String hourBucket = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).toString();
        Map<String, Object> meta = metaMap(
                "errorCode", code,
                "skillType", event.skillType() != null ? event.skillType().name() : null,
                "submissionId", event.submissionId());

        for (UUID adminId : adminIds) {
            notificationService.notifyWithDedup(
                    adminId,
                    NotificationType.AI_QUOTA_ALERT,
                    title,
                    message,
                    "/admin",
                    meta,
                    null,
                    "AI_ALERT:" + code + ":" + hourBucket + ":" + adminId);
        }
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
        String link = "/submissions/" + event.submissionId();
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
                link,
                meta,
                event.teacherId());

        emailOutboxService.enqueueForUserId(
                event.studentId(),
                "teacher-feedback",
                "[IELTS Graph] " + title,
                metaMap(
                        "teacherName", teacher,
                        "exerciseTitle", exercise,
                        "scoreText", scoreText,
                        "actionPath", link),
                null);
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
        String link = "/learn/" + event.courseId() + "/" + event.sectionId() + "/final-test";
        Map<String, Object> meta = metaMap(
                "courseId", event.courseId(),
                "sectionId", event.sectionId(),
                "deadlineDays", event.deadlineDays());

        notificationService.notify(
                event.studentId(),
                type,
                title,
                message,
                link,
                meta,
                event.actorId());

        if (event.unlocked()) {
            emailOutboxService.enqueueForUserId(
                    event.studentId(),
                    "final-test-unlocked",
                    "[IELTS Graph] Final Test \"" + section + "\" đã được mở khóa",
                    metaMap(
                            "courseTitle", course,
                            "sectionTitle", section,
                            "deadlineDays", event.deadlineDays(),
                            "actionPath", link),
                    null);
        }
    }

    @EventListener
    public void onEnrollmentCreated(EnrollmentCreatedEvent event) {
        String course = fallback(event.courseTitle(), "khóa học");
        Map<String, Object> meta = metaMap("courseId", event.courseId());
        String courseLink = "/courses/" + event.courseId();

        if (event.studentId() != null) {
            notificationService.notify(
                    event.studentId(),
                    NotificationType.ENROLLMENT_CONFIRMED,
                    "Ghi danh khóa học thành công",
                    "Bạn đã tham gia khóa học \"" + course + "\". Chúc bạn học tốt!",
                    courseLink,
                    meta,
                    null);

            emailOutboxService.enqueueForUserId(
                    event.studentId(),
                    "enrollment-confirmed",
                    "[IELTS Graph] Ghi danh thành công: " + course,
                    metaMap(
                            "courseTitle", course,
                            "actionPath", courseLink),
                    "ENROLLMENT:" + event.courseId() + ":" + event.studentId());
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
        String teacherCourseLink = "/teacher/courses/" + event.courseId();

        notificationService.notify(
                event.teacherId(),
                type,
                title,
                message,
                teacherCourseLink,
                meta,
                event.actorId());

        if (!approved) {
            emailOutboxService.enqueueForUserId(
                    event.teacherId(),
                    "content-rejected",
                    "[IELTS Graph] " + title + ": " + (isCourse ? courseTitle : lessonTitle),
                    metaMap(
                            "targetLabel", isCourse ? "Khóa học" : "Bài học",
                            "targetTitle", isCourse ? courseTitle : lessonTitle + " (" + courseTitle + ")",
                            "reason", event.note() != null && !event.note().isBlank() ? event.note().trim() : null,
                            "actionPath", teacherCourseLink),
                    null);
        }
    }

    @EventListener
    public void onCourseDeactivated(CourseDeactivatedEvent event) {
        String course = fallback(event.courseTitle(), "khóa học");
        String cleanReason = event.reason() != null && !event.reason().isBlank() ? event.reason().trim() : null;
        String reasonPart = cleanReason != null ? " Lý do: " + cleanReason : "";
        Map<String, Object> meta = metaMap("courseId", event.courseId());

        if (event.teacherId() != null) {
            String teacherLink = "/teacher/courses/" + event.courseId();
            notificationService.notify(
                    event.teacherId(),
                    NotificationType.COURSE_DEACTIVATED,
                    "Khóa học đã bị tạm dừng",
                    "Khóa học \"" + course + "\" đã bị quản trị viên tạm dừng." + reasonPart,
                    teacherLink,
                    meta,
                    null);
            emailOutboxService.enqueueForUserId(
                    event.teacherId(),
                    "course-deactivated",
                    "[IELTS Graph] Khóa học đã bị tạm dừng: " + course,
                    metaMap(
                            "courseTitle", course,
                            "reason", cleanReason,
                            "actionPath", teacherLink),
                    null);
        }

        List<Users> enrolledStudents = enrollmentRepository.findActiveWithUserByCourseId(event.courseId()).stream()
                .map(Enrollment::getUser)
                .filter(u -> u != null && u.getId() != null && !u.getId().equals(event.teacherId()))
                .toList();
        if (!enrolledStudents.isEmpty()) {
            List<UUID> studentIds = enrolledStudents.stream().map(Users::getId).toList();
            notificationService.notifyMany(
                    studentIds,
                    NotificationType.COURSE_DEACTIVATED,
                    "Khóa học tạm ngừng hoạt động",
                    "Khóa học \"" + course + "\" mà bạn đang theo học đã tạm dừng." + reasonPart,
                    "/courses",
                    meta,
                    null);
            for (Users student : enrolledStudents) {
                emailOutboxService.enqueueForUser(
                        student,
                        "course-deactivated",
                        "[IELTS Graph] Khóa học tạm ngừng hoạt động: " + course,
                        metaMap(
                                "courseTitle", course,
                                "reason", cleanReason,
                                "actionPath", "/courses"),
                        null);
            }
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

    @EventListener
    public void onAccountStatus(AccountStatusEvent event) {
        if (event.email() == null || event.email().isBlank() || event.action() == null) {
            return;
        }
        String recipientName = fallback(event.fullName(), "bạn");
        String subject;
        String summary;
        switch (event.action()) {
            case LOCKED -> {
                subject = "[IELTS Graph] Tài khoản của bạn đã bị khóa";
                summary = "Tài khoản IELTS Graph của bạn hiện đã bị quản trị viên tạm khóa. Vui lòng liên hệ hỗ trợ nếu bạn cần giải đáp.";
            }
            case UNLOCKED -> {
                subject = "[IELTS Graph] Tài khoản của bạn đã được mở khóa";
                summary = "Tài khoản IELTS Graph của bạn đã được mở khóa trở lại. Bạn có thể đăng nhập và tiếp tục sử dụng hệ thống.";
            }
            case PASSWORD_RESET -> {
                subject = "[IELTS Graph] Mật khẩu tài khoản của bạn đã được đặt lại";
                summary = "Quản trị viên vừa đặt lại mật khẩu cho tài khoản giảng viên của bạn trên hệ thống IELTS Graph.";
            }
            case TEACHER_APPROVED -> {
                subject = "[IELTS Graph] Tài khoản giảng viên đã được phê duyệt";
                summary = "Chúc mừng! Tài khoản giảng viên của bạn đã được quản trị viên phê duyệt. Bạn đã có thể đăng nhập và tạo khóa học.";
            }
            default -> {
                return;
            }
        }
        Map<String, Object> payload = metaMap(
                "recipientName", recipientName,
                "summaryMessage", summary,
                "reason", event.reason() != null && !event.reason().isBlank() ? event.reason().trim() : null,
                "temporaryPassword", event.temporaryPassword(),
                "actionPath", "/login");
        emailOutboxService.enqueue(event.userId(), event.email(), "account-status", subject, payload, null);
    }

    @EventListener
    public void onDeadlineReminder(DeadlineReminderEvent event) {
        if (event.studentId() == null || event.exerciseId() == null || event.milestone() == null) {
            return;
        }
        String exercise = fallback(event.exerciseTitle(), "bài tập");
        String course = fallback(event.courseTitle(), "khóa học");
        String dueText = formatDateTime(event.dueAt());
        boolean is24h = event.milestone() == DeadlineReminderEvent.Milestone.HOURS_24;
        String title = is24h
                ? "Sắp đến hạn nộp bài (còn dưới 24 giờ)"
                : "Sắp hết hạn nộp bài (còn dưới 1 giờ)";
        String message = "Bài \"" + exercise + "\" (" + course + ") có hạn nộp vào " + dueText + ". Hãy hoàn thành trước hạn nhé!";
        String link = "/run/" + event.exerciseId();
        String dedupKey = "DEADLINE:" + event.milestone().name() + ":" + event.exerciseId() + ":" + event.studentId();

        notificationService.notifyWithDedup(
                event.studentId(),
                NotificationType.DEADLINE_REMINDER,
                title,
                message,
                link,
                metaMap(
                        "exerciseId", event.exerciseId(),
                        "courseId", event.courseId(),
                        "milestone", event.milestone().name(),
                        "dueAt", event.dueAt() != null ? event.dueAt().toString() : null),
                null,
                dedupKey);

        if (is24h && event.studentEmail() != null && !event.studentEmail().isBlank()) {
            emailOutboxService.enqueue(
                    event.studentId(),
                    event.studentEmail(),
                    "deadline-reminder",
                    "[IELTS Graph] Nhắc hạn nộp bài: " + exercise,
                    metaMap(
                            "recipientName", fallback(event.studentName(), "bạn"),
                            "exerciseTitle", exercise,
                            "courseTitle", course,
                            "dueAtText", dueText,
                            "actionPath", link),
                    "EMAIL_" + dedupKey);
        }
    }

    @EventListener
    public void onCourseStartingSoon(CourseStartingSoonEvent event) {
        if (event.studentId() == null || event.courseId() == null) {
            return;
        }
        String course = fallback(event.courseTitle(), "khóa học");
        String startText = formatDateTime(event.startDate());
        String link = "/courses/" + event.courseId();
        String dedupKey = "COURSE_START:" + event.courseId() + ":" + event.studentId();

        notificationService.notifyWithDedup(
                event.studentId(),
                NotificationType.COURSE_STARTING_SOON,
                "Khóa học sắp bắt đầu",
                "Khóa học \"" + course + "\" sẽ bắt đầu vào " + startText + ".",
                link,
                metaMap(
                        "courseId", event.courseId(),
                        "startDate", event.startDate() != null ? event.startDate().toString() : null),
                null,
                dedupKey);

        if (event.studentEmail() != null && !event.studentEmail().isBlank()) {
            emailOutboxService.enqueue(
                    event.studentId(),
                    event.studentEmail(),
                    "course-starting-soon",
                    "[IELTS Graph] Khóa học sắp bắt đầu: " + course,
                    metaMap(
                            "recipientName", fallback(event.studentName(), "bạn"),
                            "courseTitle", course,
                            "startDateText", startText,
                            "actionPath", link),
                    "EMAIL_" + dedupKey);
        }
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
        return stripped.scale() < 1
                ? score.setScale(1, java.math.RoundingMode.HALF_UP).toPlainString()
                : stripped.toPlainString();
    }

    private static String formatDateTime(LocalDateTime dateTime) {
        return dateTime != null ? VI_DATE_TIME.format(dateTime) : "sắp tới";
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
