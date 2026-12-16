package com.ielts.backend.controller;

import com.ielts.backend.service.conversation.ticket.WsTicketStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ConversationControllerTest {

    private static final String PASSWORD = "Demo@123";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    WsTicketStore wsTicketStore;

    @Test
    void wsTicket_isIssuedAndSingleUseOnly() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/ws/ticket")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ticket").isNotEmpty())
                .andReturn();

        JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
        String ticket = node.path("data").path("ticket").asText();

        assertThat(wsTicketStore.consumeTicket(ticket)).contains("student_new");
        // Single-use: second consume must be empty
        assertThat(wsTicketStore.consumeTicket(ticket)).isEmpty();
    }

    @Test
    void listScenarios_returnsActiveScenarios() throws Exception {
        mockMvc.perform(get("/api/scenarios")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(6))))
                .andExpect(jsonPath("$.data[0].recommended").value(false));
    }

    @Test
    void teacherCanCreateScenario_studentForbidden() throws Exception {
        String body = """
                {
                  "title": "Airport Customs Check",
                  "topic": "Travel",
                  "difficultyLevel": "INTERMEDIATE",
                  "targetBand": 6.5,
                  "context": "Answer immigration questions clearly.",
                  "aiPersona": "Border Officer",
                  "aiOpeningLine": "Good morning, may I see your passport please?",
                  "userRole": "Traveler",
                  "systemPrompt": "You are a polite border officer.",
                  "defaultAccent": "UK",
                  "defaultGender": "MALE",
                  "targetSubskills": ["SUB_FLUENCY"],
                  "tasks": [
                    { "description": "State purpose of visit", "hintEn": "I am visiting for tourism.", "keywords": ["visit", "tourism"] }
                  ]
                }
                """;

        mockMvc.perform(post("/api/teacher/scenarios")
                        .with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        MvcResult created = mockMvc.perform(post("/api/teacher/scenarios")
                        .with(httpBasic("teacher_demo", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.title").value("Airport Customs Check"))
                .andExpect(jsonPath("$.data.tasks", hasSize(1)))
                .andReturn();

        String id = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asText();

        mockMvc.perform(get("/api/scenarios/" + id)
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiPersona").value("Border Officer"));
    }
}
