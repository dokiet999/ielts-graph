package com.ielts.backend.service.conversation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ConversationConfig;
import com.ielts.backend.dto.response.ScenarioSummaryResponse;
import com.ielts.backend.entity.ConversationSession;
import com.ielts.backend.entity.Scenario;
import com.ielts.backend.entity.ScenarioTask;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ConversationMode;
import com.ielts.backend.enums.DifficultyLevel;
import com.ielts.backend.enums.Role;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.repository.ConversationSessionRepository;
import com.ielts.backend.repository.ConversationTurnRepository;
import com.ielts.backend.repository.ScenarioRepository;
import com.ielts.backend.repository.ScenarioTaskRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationQueryServiceTest {

    @Mock ScenarioRepository scenarioRepository;
    @Mock ScenarioTaskRepository scenarioTaskRepository;
    @Mock ConversationSessionRepository sessionRepository;
    @Mock ConversationTurnRepository turnRepository;
    @Mock UserRepository userRepository;
    @Mock ConversationAssessmentService assessmentService;
    @Mock LlmClient llmClient;

    private ConversationQueryService service;

    @BeforeEach
    void setUp() {
        service = new ConversationQueryService(
                scenarioRepository,
                scenarioTaskRepository,
                sessionRepository,
                turnRepository,
                userRepository,
                assessmentService,
                llmClient,
                new ObjectMapper(),
                new ConversationConfig()
        );
    }

    @Test
    void listScenarios_returnsActiveScenariosInOrderAndFiltersByTopic() {
        Scenario s1 = Scenario.builder()
                .id(UUID.randomUUID()).title("Cafe Order").topic("Daily Life")
                .difficultyLevel(DifficultyLevel.BEGINNER).targetBand(new BigDecimal("5.0"))
                .context("Order coffee").aiPersona("Barista").aiOpeningLine("Hi").userRole("Customer").systemPrompt("Sys")
                .build();
        Scenario s2 = Scenario.builder()
                .id(UUID.randomUUID()).title("Hotel Check-in").topic("Travel")
                .difficultyLevel(DifficultyLevel.ELEMENTARY).targetBand(new BigDecimal("5.5"))
                .context("Check in").aiPersona("Receptionist").aiOpeningLine("Hello").userRole("Guest").systemPrompt("Sys")
                .build();

        when(scenarioRepository.findByIsActiveTrueOrderByOrderingAscCreatedAtAsc()).thenReturn(List.of(s1, s2));
        when(scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(s1.getId())).thenReturn(List.of());
        when(scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(s2.getId())).thenReturn(List.of(new ScenarioTask()));

        List<ScenarioSummaryResponse> all = service.listScenarios("student_new", null, null);
        assertThat(all).hasSize(2);
        assertThat(all.get(0).getTitle()).isEqualTo("Cafe Order");
        assertThat(all.get(0).isRecommended()).isFalse();
        assertThat(all.get(0).getMatchedWeakSubskills()).isEmpty();
        assertThat(all.get(1).getTaskCount()).isEqualTo(1);

        List<ScenarioSummaryResponse> filtered = service.listScenarios("student_new", "Travel", null);
        assertThat(filtered).hasSize(1);
        assertThat(filtered.get(0).getTitle()).isEqualTo("Hotel Check-in");
    }

    @Test
    void getSessionDetail_returns404WhenAccessingAnotherStudentsSession() {
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();

        Users owner = Users.builder().id(ownerId).username("owner").role(Role.STUDENT).build();
        Users other = Users.builder().id(otherId).username("other").role(Role.STUDENT).build();
        ConversationSession session = ConversationSession.builder()
                .id(sessionId).user(owner).mode(ConversationMode.FREE_TALK).build();

        when(userRepository.findByUsername("other")).thenReturn(Optional.of(other));
        when(sessionRepository.findByIdWithUserAndScenario(sessionId)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.getSessionDetail(sessionId, "other"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createScenario_rejectsStudentRole() {
        Users student = Users.builder().id(UUID.randomUUID()).username("student_new").role(Role.STUDENT).build();
        when(userRepository.findByUsername("student_new")).thenReturn(Optional.of(student));

        assertThatThrownBy(() -> service.createScenario(new com.ielts.backend.dto.request.ScenarioInputRequest(), "student_new"))
                .isInstanceOf(ForbiddenException.class);
    }
}
