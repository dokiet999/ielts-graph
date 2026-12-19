package com.ielts.backend.controller;

import com.ielts.backend.dto.response.SubmissionAudioResponse;
import com.ielts.backend.exception.GlobalExceptionHandler;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.service.SubmissionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SubmissionAudioEndpointMvcTest {

    @Mock
    SubmissionService submissionService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new SubmissionController(submissionService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        User.withUsername("student1").password("x").roles("STUDENT").build(),
                        null,
                        List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getSubmissionAudio_returns200WithPresignedUrlAndExpiresAt() throws Exception {
        UUID id = UUID.randomUUID();
        Instant expiresAt = Instant.now().plusSeconds(900);
        when(submissionService.getSubmissionAudio(id, "student1"))
                .thenReturn(SubmissionAudioResponse.builder()
                        .url("https://r2.example/signed-audio.webm")
                        .expiresAt(expiresAt)
                        .build());

        mockMvc.perform(get("/api/submissions/{id}/audio", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value("https://r2.example/signed-audio.webm"))
                .andExpect(jsonPath("$.data.expiresAt").isNotEmpty());
    }

    @Test
    void getSubmissionAudio_whenAudioNotAvailable_returns404WithAudioNotAvailableCode() throws Exception {
        UUID id = UUID.randomUUID();
        when(submissionService.getSubmissionAudio(id, "student1"))
                .thenThrow(ResourceNotFoundException.withCode(
                        "AUDIO_NOT_AVAILABLE", "Bản ghi âm không khả dụng cho lượt nộp này"));

        mockMvc.perform(get("/api/submissions/{id}/audio", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("AUDIO_NOT_AVAILABLE"));
    }

    @Test
    void getSubmissionAudio_whenSubmissionMissing_returns404WithNotFoundCode() throws Exception {
        UUID id = UUID.randomUUID();
        when(submissionService.getSubmissionAudio(id, "student1"))
                .thenThrow(new ResourceNotFoundException("Submission", id));

        mockMvc.perform(get("/api/submissions/{id}/audio", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void getSubmissionAudio_whenForbidden_returns403WithForbiddenCode() throws Exception {
        UUID id = UUID.randomUUID();
        when(submissionService.getSubmissionAudio(id, "student1"))
                .thenThrow(new ForbiddenException("Access denied"));

        mockMvc.perform(get("/api/submissions/{id}/audio", id))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
