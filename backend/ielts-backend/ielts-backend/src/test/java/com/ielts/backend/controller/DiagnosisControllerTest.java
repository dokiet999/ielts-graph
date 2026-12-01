package com.ielts.backend.controller;

import com.ielts.backend.exception.customException.KgUnavailableException;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.BandDescriptorRow;
import com.ielts.backend.service.kg.KgGraphClient.ErrorTypeRow;
import com.ielts.backend.service.kg.KgGraphClient.SkillStructureRow;
import com.ielts.backend.service.kg.KgGraphClient.SubSkillResourceRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/personalization/diagnosis/{id} on the graded attempts of student_profile (V19), KG mocked. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DiagnosisControllerTest {

    private static final String PASSWORD = "Demo@123";
    /** Second Writing attempt of student_profile: TR 6, CC 6, LR 6 (collocation, also in attempt 1), GRA 5 (3 errors). */
    private static final String WRITING_ATTEMPT_2 = "91000000-0000-0000-0000-000000000002";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    KgGraphClient kgGraphClient;

    private static SkillStructureRow row(String crit, String critEn, String sub, String err) {
        return new SkillStructureRow(crit, null, critEn, sub, sub + " vi", sub, err, err != null ? err + " vi" : null,
                err);
    }

    @BeforeEach
    void graph() {
        when(kgGraphClient.findSkillStructure("SKILL_W")).thenReturn(List.of(
                row("CRIT_W_TR", "Task Response", "SUB_IDEA_DEV", "ERR_UNDERDEVELOPED"),
                row("CRIT_W_CC", "Coherence & Cohesion", "SUB_LINKING", "ERR_LINKER_OVERUSE"),
                row("CRIT_W_LR", "Lexical Resource", "SUB_COLLOCATION", "ERR_COLLOCATION"),
                row("CRIT_W_GRA", "Grammatical Range & Accuracy", "SUB_ARTICLE", "ERR_ARTICLE"),
                row("CRIT_W_GRA", "Grammatical Range & Accuracy", "SUB_SVA", "ERR_SVA"),
                row("CRIT_W_GRA", "Grammatical Range & Accuracy", "SUB_GRAMMAR_RANGE", null)));
        when(kgGraphClient.findBandDescriptors("SKILL_W")).thenReturn(List.of(
                new BandDescriptorRow("CRIT_W_GRA", "BD_W_GRA_6", 6, "kết hợp câu đơn và câu phức.", "mix.",
                        List.of("SUB_GRAMMAR_RANGE")),
                new BandDescriptorRow("CRIT_W_TR", "BD_W_TR_7", 7, "phát triển ý đầy đủ.", "extended.",
                        List.of("SUB_IDEA_DEV"))));
        when(kgGraphClient.findErrorTypes()).thenReturn(List.of(new ErrorTypeRow("ERR_ARTICLE", true, "grammar")));
        when(kgGraphClient.findSubSkillResources("SKILL_W")).thenReturn(List.of(new SubSkillResourceRow(
                "SUB_ARTICLE", "RES_W_ARTICLE_01", "Bài tập mạo từ", "Articles",
                "exercises:40000000-0000-0000-0000-000000002001", List.of("ERR_ARTICLE"), List.of(5, 6), "drill",
                List.of())));
    }

    @Test
    void diagnosesTheAttemptAgainstTheTargetBand() throws Exception {
        mockMvc.perform(get("/api/personalization/diagnosis/" + WRITING_ATTEMPT_2)
                        .with(httpBasic("student_profile", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skill").value("WRITING"))
                .andExpect(jsonPath("$.data.status").value("BELOW_TARGET"))
                .andExpect(jsonPath("$.data.overallBand").value(6.0))
                .andExpect(jsonPath("$.data.targetBand").value(7.0))
                .andExpect(jsonPath("$.data.aimBand").value(7.0))
                // 6 + 6 + 6 + 5: GRA first, then the three others up one band each
                .andExpect(jsonPath("$.data.plan", hasSize(4)))
                .andExpect(jsonPath("$.data.plan[0].criterion.id").value("CRIT_W_GRA"))
                .andExpect(jsonPath("$.data.plan[0].fromBand").value(5))
                .andExpect(jsonPath("$.data.plan[0].toBand").value(6))
                .andExpect(jsonPath("$.data.bottlenecks[0].cause").value("ERRORS"))
                .andExpect(jsonPath("$.data.bottlenecks[0].descriptorVi").value("kết hợp câu đơn và câu phức."))
                .andExpect(jsonPath("$.data.bottlenecks[0].errors", hasSize(3)))
                // LR (one error, before CC without errors) is an ERRORS bottleneck: its error was already in attempt 1
                .andExpect(jsonPath("$.data.bottlenecks[2].criterion.id").value("CRIT_W_LR"))
                .andExpect(jsonPath("$.data.bottlenecks[2].cause").value("ERRORS"))
                .andExpect(jsonPath("$.data.bottlenecks[2].errors[0].recurring").value(true))
                .andExpect(jsonPath("$.data.actions[0].type").value("FIX_ERROR"))
                .andExpect(jsonPath("$.data.actions[0].resource.resourceId").value("RES_W_ARTICLE_01"))
                .andExpect(jsonPath("$.data.actions[1].type").value("BUILD_RANGE"))
                .andExpect(jsonPath("$.data.actions[1].criterion.id").value("CRIT_W_TR"));
    }

    @Test
    void anotherLearnersAttemptIsNotFound() throws Exception {
        mockMvc.perform(get("/api/personalization/diagnosis/" + WRITING_ATTEMPT_2)
                        .with(httpBasic("student_enrolled", PASSWORD)))
                .andExpect(status().isNotFound());
    }

    @Test
    void kgDown_returns503() throws Exception {
        when(kgGraphClient.findSkillStructure(anyString())).thenThrow(new KgUnavailableException("down"));

        mockMvc.perform(get("/api/personalization/diagnosis/" + WRITING_ATTEMPT_2)
                        .with(httpBasic("student_profile", PASSWORD)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("KG_UNAVAILABLE"));
    }
}
