package com.ielts.backend.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ConversationConfig;
import com.ielts.backend.entity.ConversationSession;
import com.ielts.backend.entity.ConversationTurn;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.Role;
import com.ielts.backend.repository.ConversationSessionRepository;
import com.ielts.backend.repository.ConversationTurnRepository;
import com.ielts.backend.repository.ScenarioRepository;
import com.ielts.backend.repository.ScenarioTaskRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.service.FlashcardService;
import com.ielts.backend.service.conversation.ConversationAssessmentService;
import com.ielts.backend.service.conversation.TurnAnalyzer;
import com.ielts.backend.service.conversation.lock.InMemoryVoiceSessionLockManager;
import com.ielts.backend.service.conversation.speech.ConversationSpeechClient;
import com.ielts.backend.service.conversation.speech.ConversationTtsClient;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationWebSocketHandlerLockTest {

    @Mock UserRepository userRepository;
    @Mock ScenarioRepository scenarioRepository;
    @Mock ScenarioTaskRepository scenarioTaskRepository;
    @Mock ConversationSessionRepository sessionRepository;
    @Mock ConversationTurnRepository turnRepository;
    @Mock FlashcardService flashcardService;
    @Mock ConversationSpeechClient speechClient;
    @Mock ConversationTtsClient ttsClient;
    @Mock LlmClient llmClient;
    @Mock TurnAnalyzer turnAnalyzer;
    @Mock ConversationAssessmentService assessmentService;
    @Mock WebSocketSession wsSession;

    private ObjectMapper objectMapper;
    private InMemoryVoiceSessionLockManager lockManager;
    private ConversationWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        lockManager = new InMemoryVoiceSessionLockManager();
        ConversationConfig config = new ConversationConfig();
        config.getSpeech().setTtsEnabled(false);

        handler = new ConversationWebSocketHandler(
                objectMapper,
                config,
                lockManager,
                userRepository,
                scenarioRepository,
                scenarioTaskRepository,
                sessionRepository,
                turnRepository,
                flashcardService,
                speechClient,
                ttsClient,
                llmClient,
                turnAnalyzer,
                assessmentService
        );
    }

    @AfterEach
    void tearDown() {
        handler.afterConnectionClosed(wsSession, CloseStatus.NORMAL);
        handler.shutdown();
    }

    @Test
    void freshSessionStart_rebindsLockToPersistedSessionIdSoPingDoesNotLoseLock() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID dbSessionId = UUID.randomUUID();
        Users student = Users.builder().id(userId).username("student_new").role(Role.STUDENT).build();

        when(wsSession.getId()).thenReturn("ws-1");
        when(wsSession.getAttributes()).thenReturn(Map.of(WsTicketHandshakeInterceptor.ATTR_USERNAME, "student_new"));
        when(wsSession.isOpen()).thenReturn(true);

        when(userRepository.findByUsername("student_new")).thenReturn(Optional.of(student));
        when(sessionRepository.saveAndFlush(any(ConversationSession.class))).thenAnswer(inv -> {
            ConversationSession s = inv.getArgument(0);
            s.setId(dbSessionId);
            return s;
        });
        when(turnRepository.findBySessionIdOrderByTurnIndexAsc(dbSessionId)).thenReturn(List.of());
        lenient().when(turnRepository.saveAndFlush(any(ConversationTurn.class))).thenAnswer(inv -> {
            ConversationTurn t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        handler.afterConnectionEstablished(wsSession);
        handler.handleTextMessage(wsSession, new TextMessage("{\"type\":\"session.start\",\"mode\":\"FREE_TALK\",\"topic\":\"Cities\"}"));

        assertThat(lockManager.currentSession(userId)).contains(dbSessionId.toString());

        handler.handleTextMessage(wsSession, new TextMessage("{\"type\":\"ping\"}"));

        ArgumentCaptor<TextMessage> sentCaptor = ArgumentCaptor.forClass(TextMessage.class);
        verify(wsSession, atLeastOnce()).sendMessage(sentCaptor.capture());

        List<String> types = sentCaptor.getAllValues().stream()
                .map(TextMessage::getPayload)
                .map(payload -> {
                    try {
                        JsonNode n = objectMapper.readTree(payload);
                        return n.path("type").asText();
                    } catch (Exception e) {
                        return "";
                    }
                })
                .toList();

        assertThat(types).contains("session.started", "pong");
        assertThat(types).doesNotContain("session.ended");
        assertThat(lockManager.currentSession(userId)).contains(dbSessionId.toString());
    }
}
