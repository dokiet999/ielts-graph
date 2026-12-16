package com.ielts.backend.notification.email;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplateRendererTest {

    private EmailTemplateRenderer renderer;

    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        renderer = new EmailTemplateRenderer(engine, "https://ielts.example.com/");
    }

    @Test
    void rendersAllEmailTemplatesWithoutError() {
        String feedback = renderer.render("teacher-feedback", Map.of(
                "recipientName", "Minh",
                "teacherName", "Ms. Lan",
                "exerciseTitle", "Writing Task 2",
                "scoreText", "7.0",
                "actionPath", "/submissions/123"));
        assertThat(feedback)
                .contains("Ms. Lan")
                .contains("7.0")
                .contains("https://ielts.example.com/submissions/123");

        String deadline = renderer.render("deadline-reminder", Map.of(
                "recipientName", "Minh",
                "exerciseTitle", "Reading Passage 1",
                "courseTitle", "IELTS Reading",
                "dueAtText", "18:00 10/12/2026",
                "actionPath", "/run/ex-1"));
        assertThat(deadline).contains("Reading Passage 1").contains("18:00 10/12/2026");

        String finalTest = renderer.render("final-test-unlocked", Map.of(
                "recipientName", "Minh",
                "sectionTitle", "Stage 1",
                "courseTitle", "IELTS 6.5",
                "deadlineDays", 7,
                "actionPath", "/learn/c1/s1/final-test"));
        assertThat(finalTest).contains("Stage 1").contains("7 ngày");

        String enroll = renderer.render("enrollment-confirmed", Map.of(
                "recipientName", "Minh",
                "courseTitle", "IELTS Listening",
                "actionPath", "/courses/c1"));
        assertThat(enroll).contains("IELTS Listening");

        String starting = renderer.render("course-starting-soon", Map.of(
                "recipientName", "Minh",
                "courseTitle", "IELTS Listening",
                "startDateText", "09:00 12/12/2026",
                "actionPath", "/courses/c1"));
        assertThat(starting).contains("09:00 12/12/2026");

        String deactivated = renderer.render("course-deactivated", Map.of(
                "recipientName", "Minh",
                "courseTitle", "IELTS Speaking",
                "reason", "Cập nhật nội dung",
                "actionPath", "/courses"));
        assertThat(deactivated).contains("Cập nhật nội dung");

        String rejected = renderer.render("content-rejected", Map.of(
                "recipientName", "Teacher A",
                "targetLabel", "Khóa học",
                "targetTitle", "Writing Pro",
                "reason", "Thiếu đề bài",
                "actionPath", "/teacher/courses/c1"));
        assertThat(rejected).contains("Thiếu đề bài");

        String account = renderer.render("account-status", Map.of(
                "recipientName", "Teacher A",
                "summaryMessage", "Mật khẩu đã được đặt lại.",
                "temporaryPassword", "TempPass99",
                "actionPath", "/login"));
        assertThat(account).contains("TempPass99").contains("https://ielts.example.com/login");
    }
}
