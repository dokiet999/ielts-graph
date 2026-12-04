package com.ielts.backend.controller;

import com.ielts.backend.service.chat.ContextRetriever;
import com.ielts.backend.service.chat.ContextRetriever.CandidateResource;
import com.ielts.backend.service.chat.ContextRetriever.ChatContext;
import com.ielts.backend.service.chat.ContextRetriever.ContextChunk;
import com.ielts.backend.service.chat.IntentRouter;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /api/chat on the graded attempts of student_profile (V19); retrieval, KG and Gemini mocked. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChatControllerTest {

    private static final String PASSWORD = "Demo@123";
    private static final String WRITING_ATTEMPT_2 = "91000000-0000-0000-0000-000000000002";
    /** V13 "Grammar Drill - Articles (a / an / the)". */
    private static final String ARTICLES_DRILL = "60000000-0000-0000-0000-000000000001";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ContextRetriever contextRetriever;

    @MockitoBean
    LlmClient llmClient;

    @MockitoBean
    KgGraphClient kgGraphClient;

    @BeforeEach
    void mocks() {
        Map<String, CandidateResource> resources = new LinkedHashMap<>();
        resources.put("RES_W_ARTICLE_01", new CandidateResource("RES_W_ARTICLE_01", "Bài tập mạo từ cơ bản", null,
                "drill", UUID.fromString(ARTICLES_DRILL), "ERR_ARTICLE", "Lỗi mạo từ"));
        when(contextRetriever.retrieve(anyString(), any(), anyString(), anyString())).thenReturn(new ChatContext(
                IntentRouter.MY_SUBMISSION, "SKILL_W", Map.of("aimBand", 7.0),
                List.of(new ContextChunk("band:BD_W_GRA_6", "Writing · GRA · band 6", "Kết hợp câu đơn và câu phức.",
                        "BAND_DESCRIPTOR", "BD_W_GRA_6", 0.82, true)),
                resources, true));
        when(llmClient.getModelName()).thenReturn("gemini-test");
        when(llmClient.chat(anyString(), anyString(), anyString())).thenReturn("""
                {"intent":"MY_SUBMISSION","answer":"Grammar đang kéo điểm xuống...",
                 "citations":["band:BD_W_GRA_6"],"suggestedResources":["RES_W_ARTICLE_01"]}""");
        // The chat suggestion reads the Resource to add it to "My practice"
        when(kgGraphClient.findResource("RES_W_ARTICLE_01")).thenReturn(new KgGraphClient.ResourceRow(
                "RES_W_ARTICLE_01", "Bài tập mạo từ cơ bản", "Basic articles", "drill", "exercises:" + ARTICLES_DRILL,
                "SKILL_W", List.of("ERR_ARTICLE")));
        when(kgGraphClient.classifyErrors("SKILL_W", List.of("ERR_ARTICLE"))).thenReturn(List.of(
                new KgGraphClient.ErrorClassification("ERR_ARTICLE", "Lỗi mạo từ", "Article", true)));
    }

    private String openAttemptChat(String username) throws Exception {
        String body = mockMvc.perform(post("/api/chat/conversations").with(httpBasic(username, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contextType\":\"SUBMISSION\",\"contextId\":\"" + WRITING_ATTEMPT_2 + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.data.id");
    }

    @Test
    void asksAboutAGradedAttempt_andGetsAnAnswerWithItsSourceAndPractice() throws Exception {
        String id = openAttemptChat("student_profile");
        // Opening the same attempt again gives the same conversation
        org.assertj.core.api.Assertions.assertThat(openAttemptChat("student_profile")).isEqualTo(id);

        mockMvc.perform(post("/api/chat/conversations/{id}/messages", id).with(httpBasic("student_profile", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Sao Grammar mình chỉ 5?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userMessage.role").value("USER"))
                .andExpect(jsonPath("$.data.assistantMessage.intent").value("MY_SUBMISSION"))
                .andExpect(jsonPath("$.data.assistantMessage.citations[0].id").value("band:BD_W_GRA_6"))
                .andExpect(jsonPath("$.data.assistantMessage.resources[0].exerciseId").value(ARTICLES_DRILL))
                .andExpect(jsonPath("$.data.assistantMessage.resources[0].practiceItemId").isNotEmpty());

        mockMvc.perform(get("/api/chat/conversations/{id}", id).with(httpBasic("student_profile", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages", hasSize(2)));
        mockMvc.perform(get("/api/practice/items").with(httpBasic("student_profile", PASSWORD)))
                .andExpect(jsonPath("$.data[?(@.source == 'CHAT')].resourceId").value("RES_W_ARTICLE_01"));
    }

    @Test
    void anotherLearner_cannotOpenOrReadTheChat() throws Exception {
        String id = openAttemptChat("student_profile");

        mockMvc.perform(post("/api/chat/conversations").with(httpBasic("student_enrolled", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contextType\":\"SUBMISSION\",\"contextId\":\"" + WRITING_ATTEMPT_2 + "\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/chat/conversations/{id}", id).with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/chat/conversations").with(httpBasic("teacher_other", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"contextType\":\"GENERAL\"}"))
                .andExpect(status().isForbidden());
    }
}
