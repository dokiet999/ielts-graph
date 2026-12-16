package com.ielts.backend.notification;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NotificationControllerTest {

    private static final String PASSWORD = "Demo@123";
    private static final String READING_COURSE = "10000000-0000-0000-0000-000000000001";

    @Autowired
    MockMvc mockMvc;

    @Test
    void unauthenticatedRequests_areRejected() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/notifications/unread-count"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enrollment_createsNotificationsForStudentAndTeacher_andSupportsReadDeleteIsolation() throws Exception {
        // student_new enrolls in READING_COURSE owned by teacher_demo
        mockMvc.perform(post("/api/courses/{id}/enroll", READING_COURSE)
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isCreated());   // a new enrollment answers 201

        // Student receives ENROLLMENT_CONFIRMED
        String studentListBody = mockMvc.perform(get("/api/notifications")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].type").value("ENROLLMENT_CONFIRMED"))
                .andExpect(jsonPath("$.data[0].isRead").value(false))
                .andExpect(jsonPath("$.data[0].link").value("/courses/" + READING_COURSE))
                .andReturn().getResponse().getContentAsString();
        String studentNotifId = JsonPath.read(studentListBody, "$.data[0].id");

        mockMvc.perform(get("/api/notifications/unread-count")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(1));

        // Teacher receives NEW_ENROLLMENT
        mockMvc.perform(get("/api/notifications")
                        .with(httpBasic("teacher_demo", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].type", hasItem("NEW_ENROLLMENT")));

        // Another user cannot mark or delete student_new's notification
        mockMvc.perform(patch("/api/notifications/{id}/read", studentNotifId)
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/notifications/{id}", studentNotifId)
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isNotFound());

        // Student marks notification as read
        mockMvc.perform(patch("/api/notifications/{id}/read", studentNotifId)
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isRead").value(true));

        // Unread filter returns empty list and unread count is 0
        mockMvc.perform(get("/api/notifications")
                        .param("unreadOnly", "true")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(0));

        // Teacher marks all as read
        mockMvc.perform(patch("/api/notifications/read-all")
                        .with(httpBasic("teacher_demo", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(greaterThanOrEqualTo(1)));

        // Student deletes their notification
        mockMvc.perform(delete("/api/notifications/{id}", studentNotifId)
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void teacherRegistration_notifiesAdmin() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "teacher_notif_test",
                                  "email": "teacher.notif@ielts-graph.local",
                                  "password": "Password123!",
                                  "fullName": "Teacher Notif",
                                  "role": "TEACHER"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/notifications")
                        .with(httpBasic("admin_demo", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].type", hasItem("TEACHER_PENDING_APPROVAL")))
                .andExpect(jsonPath("$.data[*].link", hasItem("/admin/teachers")));
    }

    @Test
    void deactivateCourse_notifiesTeacherAndEnrolledStudent() throws Exception {
        mockMvc.perform(post("/api/admin/courses/{id}/deactivate", READING_COURSE)
                        .with(httpBasic("admin_demo", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Cập nhật tài liệu mới\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/notifications")
                        .with(httpBasic("teacher_demo", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].type", hasItem("COURSE_DEACTIVATED")));

        mockMvc.perform(get("/api/notifications")
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].type", hasItem("COURSE_DEACTIVATED")));
    }
}
