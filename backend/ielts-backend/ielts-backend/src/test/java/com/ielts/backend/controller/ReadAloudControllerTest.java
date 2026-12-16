package com.ielts.backend.controller;

import com.ielts.backend.service.speaking.ReadAloudResult;
import com.ielts.backend.service.speaking.SpeakingAsrClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** POST /api/exercises/{id}/read-aloud on the KG v1 pronunciation drills seeded by V24 (ASR client mocked). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReadAloudControllerTest {

    private static final String PASSWORD = "Demo@123";
    /** RES_P_FINAL_SOUND_01 (kg/build/build_v1.py: uuid5 of the Resource id). */
    private static final String FINAL_SOUND_DRILL = "14401771-1c7f-5105-9929-0a66ae1dc7ac";
    /** RES_LESSON_ARTICLE_01: a lesson without read-aloud part. */
    private static final String ARTICLE_LESSON = "87efc488-04e4-5ca0-a6ca-7da19ef1560b";
    private static final String SENTENCE_1 = "My parents worked in two different cities.";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    SpeakingAsrClient asrClient;

    private static MockMultipartFile audio() {
        return new MockMultipartFile("audio", "take.webm", "audio/webm", new byte[]{1, 2, 3, 4, 5});
    }

    @Test
    void scoresTheSentenceOfTheItem() throws Exception {
        when(asrClient.readAloud(any(), eq("read_aloud.webm"), eq(SENTENCE_1))).thenReturn(new ReadAloudResult(
                "1.0", "whisper-small", SENTENCE_1, "my parent work in two different cities", 71.4,
                List.of("parents", "worked"), new ReadAloudResult.Scores(68.0, 80.0, 71.4, 60.0, "gemini"),
                List.of("worked")));

        mockMvc.perform(multipart("/api/exercises/" + FINAL_SOUND_DRILL + "/read-aloud")
                        .file(audio()).param("item", "1")
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.item").value("1"))
                .andExpect(jsonPath("$.data.referenceText").value(SENTENCE_1))
                .andExpect(jsonPath("$.data.completeness").value(71.4))
                .andExpect(jsonPath("$.data.missedWords[0]").value("parents"))
                .andExpect(jsonPath("$.data.mispronouncedWords[0]").value("worked"))
                .andExpect(jsonPath("$.data.accuracy").value(68.0))
                .andExpect(jsonPath("$.data.source").value("gemini"));
    }

    @Test
    void rejectsUnknownItems_exercisesWithoutReadAloud_andMissingAudio() throws Exception {
        mockMvc.perform(multipart("/api/exercises/" + FINAL_SOUND_DRILL + "/read-aloud")
                        .file(audio()).param("item", "99")
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_READ_ALOUD_ITEM"));
        mockMvc.perform(multipart("/api/exercises/" + ARTICLE_LESSON + "/read-aloud")
                        .file(audio()).param("item", "1")
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("READ_ALOUD_NOT_AVAILABLE"));
        mockMvc.perform(multipart("/api/exercises/" + FINAL_SOUND_DRILL + "/read-aloud")
                        .param("item", "1")
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUDIO_TOO_SHORT"));
        verify(asrClient, never()).readAloud(any(), any(), any());
    }

    @Test
    void needsLogin() throws Exception {
        mockMvc.perform(multipart("/api/exercises/" + FINAL_SOUND_DRILL + "/read-aloud")
                        .file(audio()).param("item", "1"))
                .andExpect(status().isUnauthorized());
    }
}
