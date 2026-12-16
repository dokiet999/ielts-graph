package com.ielts.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.entity.Users;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.security.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** UC01 register, UC02 login, UC04 change password, Bearer JWT on the API. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    private static final String PASSWORD = "Demo@123";
    private static final String STUDENT_NEW_ID = "00000000-0000-0000-0000-000000000012";

    @Autowired
    MockMvc mockMvc;

    /** Plain Jackson 2 mapper, only to build request bodies and read responses. */
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    UserRepository userRepository;

    // ------------------------------------------------------------------ register

    @Test
    void registerStudent_returnsTokenThatAuthenticates() throws Exception {
        String token = readToken(register("New_Learner", "Passw0rd!", "STUDENT")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(notNullValue()))
                .andExpect(jsonPath("$.data.user.username").value("new_learner"))
                .andExpect(jsonPath("$.data.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.user.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.user.email").value("newlearner@test.local")));

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("new_learner"));

        Users saved = userRepository.findByUsername("new_learner").orElseThrow();
        // Stored as a BCrypt hash (NFR-02), never as the raw password
        org.assertj.core.api.Assertions.assertThat(saved.getPasswordHash()).startsWith("$2").doesNotContain("Passw0rd!");
    }

    @Test
    void register_emailIsRequiredAndUniqueIgnoringCase() throws Exception {
        // Missing, blank or malformed: 400
        register("learner_one", "Passw0rd!", "STUDENT", null).andExpect(status().isBadRequest());
        register("learner_one", "Passw0rd!", "STUDENT", "  ").andExpect(status().isBadRequest());
        register("learner_one", "Passw0rd!", "STUDENT", "not-an-email").andExpect(status().isBadRequest());

        register("learner_three", "Passw0rd!", "STUDENT", "Learner.Three@Example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.email").value("learner.three@example.com"));
        register("learner_four", "Passw0rd!", "STUDENT", "learner.three@example.COM")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void register_rejectsTakenUsernameIgnoringCase() throws Exception {
        register("Student_Enrolled", "Passw0rd!", "STUDENT")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    @Test
    void register_rejectsAdminRoleAndInvalidInput() throws Exception {
        register("new_admin", "Passw0rd!", "ADMIN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ROLE"));
        register("ab", "Passw0rd!", "STUDENT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_USERNAME"));
        register("bad name", "Passw0rd!", "STUDENT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_USERNAME"));
        // No digit
        register("weak_password", "abcdefgh", "STUDENT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));
        // Too short (bean validation)
        register("short_password", "a1", "STUDENT")
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"no_role\",\"password\":\"Passw0rd!\",\"fullName\":\"No Role\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerTeacher_isPendingUntilAdminApproves() throws Exception {
        String body = register("new_teacher", "Passw0rd!", "TEACHER", "new.teacher@example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accessToken").value(nullValue()))
                .andExpect(jsonPath("$.data.user.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        String teacherId = objectMapper.readTree(body).path("data").path("user").path("id").asText();

        // FR-1.02: not approved yet -> cannot log in
        login("new_teacher", "Passw0rd!")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_PENDING"));

        mockMvc.perform(post("/api/admin/teachers/{id}/approve", teacherId).with(httpBasic("admin_demo", PASSWORD)))
                .andExpect(status().isOk());

        login("new_teacher", "Passw0rd!")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("TEACHER"));
    }

    // ------------------------------------------------------------------ login

    @Test
    void login_seededAccountIgnoringUsernameCase() throws Exception {
        String token = readToken(login("  Student_Enrolled ", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.username").value("student_enrolled")));

        mockMvc.perform(get("/api/courses/my").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void login_wrongPasswordOrUnknownUserGivesSameError() throws Exception {
        login("student_enrolled", "Wrong@123")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        login("nobody_here", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        // Longer than BCrypt can check: a wrong password, not a server error
        login("student_enrolled", "a1".repeat(40))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_lockedAccountIsOnlyReportedWithTheRightPassword() throws Exception {
        login("student_locked", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
        login("student_locked", "Wrong@123")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void login_tooManyFailuresIsRefusedEvenWithTheRightPassword() throws Exception {
        register("limit_tester", "Passw0rd!", "STUDENT").andExpect(status().isCreated());
        for (int i = 0; i < 5; i++) {
            login("limit_tester", "Wrong@123").andExpect(status().isUnauthorized());
        }
        login("limit_tester", "Passw0rd!")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.code").value("TOO_MANY_LOGIN_ATTEMPTS"));
    }

    // ------------------------------------------------------------------ Bearer token

    @Test
    void bearer_missingOrInvalidTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer("not-a-jwt")))
                .andExpect(status().isUnauthorized());

        // Well formed, but signed with another key
        Users user = userRepository.findByUsername("student_enrolled").orElseThrow();
        String foreign = new JwtTokenService("another-secret-key-that-is-long-enough!!", Duration.ofHours(1), false)
                .issue(user).value();
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(foreign)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void bearer_roleRulesStillApply() throws Exception {
        String token = readToken(login("student_enrolled", PASSWORD));
        mockMvc.perform(get("/api/admin/students").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());

        String adminToken = readToken(login("admin_demo", PASSWORD));
        mockMvc.perform(get("/api/admin/students").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());
    }

    @Test
    void bearer_lockAppliesToAnExistingToken() throws Exception {
        String token = readToken(login("student_new", PASSWORD));
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/students/{id}/lock", STUDENT_NEW_ID)
                        .with(httpBasic("admin_demo", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Spam behavior\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    // ------------------------------------------------------------------ change password

    @Test
    void changePassword_revokesOlderTokens() throws Exception {
        String oldToken = readToken(login("student_enrolled", PASSWORD));

        changePassword(oldToken, "Wrong@123", "NewPassw0rd!")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));
        changePassword(oldToken, PASSWORD, PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SAME_PASSWORD"));
        changePassword(oldToken, PASSWORD, "weakpassword")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));

        String newToken = readToken(changePassword(oldToken, PASSWORD, "NewPassw0rd!").andExpect(status().isOk()));

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(oldToken)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(newToken)))
                .andExpect(status().isOk());

        login("student_enrolled", PASSWORD).andExpect(status().isUnauthorized());
        login("student_enrolled", "NewPassw0rd!").andExpect(status().isOk());
    }

    @Test
    void changePassword_requiresLogin() throws Exception {
        mockMvc.perform(put("/api/users/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Demo@123\",\"newPassword\":\"NewPassw0rd!\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ helpers

    /** Registers with a valid email derived from the username. */
    // ------------------------------------------------------------------ profile

    @Test
    void updateMe_changesTheEditableFields_only() throws Exception {
        String token = readToken(register("Profile_Learner", "Passw0rd!", "STUDENT").andExpect(status().isCreated()));
        String json = "{\"fullName\":\"  Nguyen Van A \",\"phone\":\"+84 912345678\","
                + "\"avatarUrl\":\"https://example.com/a.png\",\"bio\":\"IELTS 6.5\",\"role\":\"ADMIN\"}";

        mockMvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Nguyen Van A"))
                .andExpect(jsonPath("$.data.phone").value("+84 912345678"))
                .andExpect(jsonPath("$.data.avatarUrl").value("https://example.com/a.png"))
                .andExpect(jsonPath("$.data.role").value("STUDENT"));

        // A null optional field clears it
        mockMvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Nguyen Van A\",\"bio\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bio").value(nullValue()))
                .andExpect(jsonPath("$.data.phone").value(nullValue()));
    }

    @Test
    void updateMe_rejectsAScriptAvatarUrl_andAMissingName() throws Exception {
        String token = readToken(register("Profile_Learner2", "Passw0rd!", "STUDENT").andExpect(status().isCreated()));

        mockMvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Learner\",\"avatarUrl\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\" \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/users/me").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"X Y\"}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions register(String username, String password, String role) throws Exception {
        return register(username, password, role, username.replaceAll("[^A-Za-z0-9]", "") + "@test.local");
    }

    /** {@code email == null} leaves the field out of the body. */
    private ResultActions register(String username, String password, String role, String email) throws Exception {
        StringBuilder json = new StringBuilder()
                .append("{\"username\":").append(objectMapper.writeValueAsString(username))
                .append(",\"password\":").append(objectMapper.writeValueAsString(password))
                .append(",\"fullName\":\"Test User\"")
                .append(",\"role\":").append(objectMapper.writeValueAsString(role));
        if (email != null) {
            json.append(",\"email\":").append(objectMapper.writeValueAsString(email));
        }
        json.append('}');
        return mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.toString()));
    }

    private ResultActions login(String username, String password) throws Exception {
        String json = "{\"username\":" + objectMapper.writeValueAsString(username)
                + ",\"password\":" + objectMapper.writeValueAsString(password) + "}";
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions changePassword(String token, String current, String next) throws Exception {
        String json = "{\"currentPassword\":" + objectMapper.writeValueAsString(current)
                + ",\"newPassword\":" + objectMapper.writeValueAsString(next) + "}";
        return mockMvc.perform(put("/api/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String readToken(ResultActions result) throws Exception {
        JsonNode node = objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
        String token = node.path("data").path("accessToken").asText(null);
        org.assertj.core.api.Assertions.assertThat(token).isNotBlank();
        return token;
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
