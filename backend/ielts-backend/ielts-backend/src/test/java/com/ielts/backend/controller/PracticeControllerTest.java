package com.ielts.backend.controller;

import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.CriterionRow;
import com.ielts.backend.service.kg.KgGraphClient.ErrorClassification;
import com.ielts.backend.service.kg.KgGraphClient.LibraryResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.NodeRow;
import com.ielts.backend.service.kg.KgGraphClient.ResourceRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "My practice" tab: /api/practice/items, with the practice drill of V13 and the KG mocked. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PracticeControllerTest {

    private static final String PASSWORD = "Demo@123";
    /** V13 "Grammar Drill - Articles (a / an / the)", a standalone exercise (lesson_id NULL). */
    private static final String ARTICLES_DRILL = "60000000-0000-0000-0000-000000000001";
    private static final String SAVE_ARTICLES_DRILL = """
            {"resourceId":"RES_W_ARTICLE_01","skill":"SKILL_W","mode":"REPAIR","errorType":"ERR_ARTICLE"}
            """;

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    KgGraphClient kgGraphClient;

    @BeforeEach
    void graph() {
        when(kgGraphClient.findResource("RES_W_ARTICLE_01")).thenReturn(new ResourceRow("RES_W_ARTICLE_01",
                "Bài tập mạo từ cơ bản", "Basic articles exercise", "drill", "exercises:" + ARTICLES_DRILL, "SKILL_W",
                List.of("ERR_ARTICLE")));
        when(kgGraphClient.classifyErrors("SKILL_W", List.of("ERR_ARTICLE")))
                .thenReturn(List.of(new ErrorClassification("ERR_ARTICLE", "Lỗi mạo từ", "Article error", true)));
    }

    private String save(String username) throws Exception {
        String body = mockMvc.perform(post("/api/practice/items").with(httpBasic(username, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(SAVE_ARTICLES_DRILL))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.data.id");
    }

    @Test
    void savedSuggestion_isListed_andBecomesDoneAfterAGradedAttempt() throws Exception {
        save("student_new");

        mockMvc.perform(get("/api/practice/items").with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].resourceId").value("RES_W_ARTICLE_01"))
                .andExpect(jsonPath("$.data[0].exerciseId").value(ARTICLES_DRILL))
                .andExpect(jsonPath("$.data[0].nameVi").value("Bài tập mạo từ cơ bản"))
                .andExpect(jsonPath("$.data[0].errorType.id").value("ERR_ARTICLE"))
                .andExpect(jsonPath("$.data[0].source").value("PERSONALIZATION"))
                .andExpect(jsonPath("$.data[0].status").value("SUGGESTED"));

        mockMvc.perform(post("/api/exercises/{id}/submit", ARTICLES_DRILL).with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answers\":{}}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/practice/items").param("status", "DONE")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].attemptCount").value(1))
                .andExpect(jsonPath("$.data[0].lastPercentage").value(0.0));
    }

    @Test
    void hiddenItem_movesToDismissed_andAnotherLearnerCannotChangeIt() throws Exception {
        String id = save("student_new");

        mockMvc.perform(patch("/api/practice/items/{id}", id).with(httpBasic("student_enrolled", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DISMISSED\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/practice/items/{id}", id).with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DISMISSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISMISSED"));

        mockMvc.perform(get("/api/practice/items").param("status", "SUGGESTED")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void invalidRequests_areRejected() throws Exception {
        mockMvc.perform(get("/api/practice/items").param("status", "LATER")
                        .with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/practice/items").with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resourceId\":\"RES_W_ARTICLE_01\",\"skill\":\"SKILL_R\",\"mode\":\"REPAIR\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/practice/items/{id}", "00000000-0000-0000-0000-000000000999")
                        .with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void library_listsTheExercisesOfTheGraph_withTheAttemptsAndTheSavedItem() throws Exception {
        when(kgGraphClient.findLibraryResources()).thenReturn(List.of(
                new LibraryResourceRow("RES_W_ARTICLE_01", "Bài tập mạo từ cơ bản", "Basic articles exercise", "drill",
                        "exercises:" + ARTICLES_DRILL, null, List.of(new NodeRow("SUB_ARTICLE", "Mạo từ", null)),
                        List.of(new CriterionRow("CRIT_W_GRA", null, "Grammatical Range & Accuracy", "SKILL_W")),
                        List.of(), List.of(5), List.of(), List.of(new NodeRow("ERR_ARTICLE", "Lỗi mạo từ", null))),
                // No such exercise in the database: left out
                new LibraryResourceRow("RES_NOPE_01", null, null, "drill",
                        "exercises:00000000-0000-0000-0000-00000000abcd", null, List.of(), List.of(), List.of(),
                        List.of(), List.of(), List.of())));
        String id = save("student_new");
        mockMvc.perform(post("/api/exercises/{id}/submit", ARTICLES_DRILL).with(httpBasic("student_new", PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"answers\":{}}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/practice/library").with(httpBasic("student_new", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].resourceId").value("RES_W_ARTICLE_01"))
                .andExpect(jsonPath("$.data[0].exerciseId").value(ARTICLES_DRILL))
                .andExpect(jsonPath("$.data[0].skills[0]").value("SKILL_W"))
                .andExpect(jsonPath("$.data[0].fixes[0].id").value("ERR_ARTICLE"))
                .andExpect(jsonPath("$.data[0].practicedCount").value(1))
                .andExpect(jsonPath("$.data[0].practiceItemId").value(id));
    }

    @Test
    void onlyStudentsHaveAPracticeList() throws Exception {
        mockMvc.perform(get("/api/practice/items")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/practice/items").with(httpBasic("teacher_other", PASSWORD)))
                .andExpect(status().isForbidden());
    }
}
