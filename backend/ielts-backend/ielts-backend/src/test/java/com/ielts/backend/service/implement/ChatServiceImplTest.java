package com.ielts.backend.service.implement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ChatConfig;
import com.ielts.backend.config.LlmConfig;
import com.ielts.backend.dto.request.ChatConversationRequest;
import com.ielts.backend.dto.response.ChatMessageResponse;
import com.ielts.backend.dto.response.PracticeItemResponse;
import com.ielts.backend.dto.response.SendChatMessageResponse;
import com.ielts.backend.entity.ChatConversation;
import com.ielts.backend.entity.ChatMessage;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.LlmBusyException;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.repository.ChatConversationRepository;
import com.ielts.backend.repository.ChatMessageRepository;
import com.ielts.backend.repository.FinalTestSessionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.security.ChatRateLimiter;
import com.ielts.backend.service.PracticeItemService;
import com.ielts.backend.service.chat.ContextRetriever;
import com.ielts.backend.service.chat.ContextRetriever.CandidateResource;
import com.ielts.backend.service.chat.ContextRetriever.ChatContext;
import com.ielts.backend.service.chat.ContextRetriever.ContextChunk;
import com.ielts.backend.service.chat.IntentRouter;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatServiceImplTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID CONVERSATION_ID = UUID.randomUUID();
    private static final UUID ATTEMPT = UUID.randomUUID();
    private static final UUID EXERCISE = UUID.randomUUID();

    private UserRepository users;
    private UserSubmissionRepository submissions;
    private ChatConversationRepository conversations;
    private ChatMessageRepository messages;
    private FinalTestSessionRepository finalTests;
    private ContextRetriever retriever;
    private LlmClient llm;
    private PracticeItemService practice;
    private ChatServiceImpl service;
    private ChatConversation conversation;
    private final List<Long> sleeps = new java.util.ArrayList<>();
    private final ChatConfig config = new ChatConfig();
    private final LlmConfig llmConfig = new LlmConfig();
    /** A clock the fake sleeper and the fake model move forward. */
    private Instant now = Instant.parse("2026-12-04T10:00:00Z");

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        submissions = mock(UserSubmissionRepository.class);
        conversations = mock(ChatConversationRepository.class);
        messages = mock(ChatMessageRepository.class);
        finalTests = mock(FinalTestSessionRepository.class);
        retriever = mock(ContextRetriever.class);
        llm = mock(LlmClient.class);
        practice = mock(PracticeItemService.class);
        service = new ChatServiceImpl(config, llmConfig, users, submissions, conversations, messages, finalTests,
                mock(ChatRateLimiter.class), new IntentRouter(), retriever, llm, practice, new ObjectMapper());

        when(users.findByUsername("student_profile")).thenReturn(Optional.of(
                Users.builder().id(USER_ID).username("student_profile").role(Role.STUDENT).build()));
        conversation = ChatConversation.builder().id(CONVERSATION_ID).userId(USER_ID)
                .contextType(ChatConversation.SUBMISSION).contextId(ATTEMPT).title("Bài Writing").build();
        when(conversations.findByIdAndUserId(CONVERSATION_ID, USER_ID)).thenReturn(Optional.of(conversation));
        when(messages.findByConversationIdOrderByCreatedAtAsc(CONVERSATION_ID)).thenReturn(List.of());
        when(messages.save(any())).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            if (m.getId() == null) {
                m.setId(UUID.randomUUID());
            }
            return m;
        });
        when(messages.saveAll(any())).thenAnswer(inv -> {
            List<ChatMessage> saved = new java.util.ArrayList<>();
            for (ChatMessage m : inv.<Iterable<ChatMessage>>getArgument(0)) {
                if (m.getId() == null) {
                    m.setId(UUID.randomUUID());
                }
                saved.add(m);
            }
            return saved;
        });
        when(llm.getModelName()).thenReturn("gemini-test");
        llmConfig.setTimeoutSeconds(60);
        config.setAnswerDeadline(Duration.ofSeconds(80));
        service.sleeper = ms -> {
            sleeps.add(ms);
            now = now.plusMillis(ms);
        };
        service.clock = new Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        };

        Map<String, CandidateResource> resources = new LinkedHashMap<>();
        resources.put("RES_B4_NOUNS_01", new CandidateResource("RES_B4_NOUNS_01", "Nền tảng: danh từ số nhiều",
                null, "drill", EXERCISE, "ERR_ARTICLE", "Lỗi mạo từ"));
        when(retriever.retrieve(eq("student_profile"), any(), eq(IntentRouter.MY_SUBMISSION), anyString()))
                .thenReturn(new ChatContext(IntentRouter.MY_SUBMISSION, "SKILL_W", Map.of("aimBand", 6.0),
                        List.of(new ContextChunk("lesson:RES_LESSON_ARTICLE_01#1", "Mạo từ", "...", "LESSON",
                                "RES_LESSON_ARTICLE_01", 0.83, true)),
                        resources, true));
    }

    @Test
    void answersFromTheContext_dropsMadeUpSourcesAndPractice_andAddsThePracticeToTheList() {
        when(llm.chat(anyString(), anyString(), anyString())).thenReturn("""
                {"intent":"MY_SUBMISSION","answer":"Bạn có 2 lỗi mạo từ...",
                 "citations":["lesson:RES_LESSON_ARTICLE_01#1","band:MADE_UP"],
                 "suggestedResources":["RES_B4_NOUNS_01","RES_NOT_OFFERED"]}""");
        UUID itemId = UUID.randomUUID();
        when(practice.recordChatSuggestion(eq(USER_ID), eq("RES_B4_NOUNS_01"), eq("SKILL_W"), eq("ERR_ARTICLE"),
                any())).thenReturn(PracticeItemResponse.builder().id(itemId).build());

        SendChatMessageResponse res = service.send("student_profile", CONVERSATION_ID, "  Sao Grammar mình chỉ 5? ");

        assertThat(res.getUserMessage().getContent()).isEqualTo("Sao Grammar mình chỉ 5?");
        ChatMessageResponse answer = res.getAssistantMessage();
        assertThat(answer.getIntent()).isEqualTo(IntentRouter.MY_SUBMISSION);
        assertThat(answer.getContent()).isEqualTo("Bạn có 2 lỗi mạo từ...");
        assertThat(answer.getCitations()).extracting(ChatMessageResponse.Citation::getId)
                .containsExactly("lesson:RES_LESSON_ARTICLE_01#1");
        assertThat(answer.getResources()).hasSize(1);
        assertThat(answer.getResources().get(0).getExerciseId()).isEqualTo(EXERCISE);
        assertThat(answer.getResources().get(0).getPracticeItemId()).isEqualTo(itemId);
    }

    @Test
    void outOfScope_suggestsNoPractice() {
        when(llm.chat(anyString(), anyString(), anyString())).thenReturn("""
                {"intent":"OUT_OF_SCOPE","answer":"Mình chỉ hỗ trợ luyện IELTS.","citations":[],
                 "suggestedResources":["RES_B4_NOUNS_01"]}""");

        ChatMessageResponse answer = service.send("student_profile", CONVERSATION_ID, "Giá vàng hôm nay?")
                .getAssistantMessage();

        assertThat(answer.getIntent()).isEqualTo(IntentRouter.OUT_OF_SCOPE);
        assertThat(answer.getResources()).isEmpty();
        verify(practice, never()).recordChatSuggestion(any(), any(), any(), any(), any());
    }

    @Test
    void duringAFinalTest_refusesWithoutCallingTheModel() {
        when(finalTests.existsByUserIdAndSubmittedAtIsNullAndExpiresAtAfter(eq(USER_ID), any())).thenReturn(true);

        ChatMessageResponse answer = service.send("student_profile", CONVERSATION_ID, "Câu 3 đáp án gì?")
                .getAssistantMessage();

        assertThat(answer.getIntent()).isEqualTo(IntentRouter.REFUSED);
        verify(llm, never()).chat(anyString(), anyString());
        verify(retriever, never()).retrieve(any(), any(), any(), any());
    }

    @Test
    void anAnswerThatIsNotJson_isAskedAgainOnce_thenUnavailable() {
        when(llm.chat(anyString(), anyString(), anyString())).thenReturn("oops", "{\"answer\":\"Được rồi\"}");
        assertThat(service.send("student_profile", CONVERSATION_ID, "?").getAssistantMessage().getContent())
                .isEqualTo("Được rồi");

        when(llm.chat(anyString(), anyString(), anyString())).thenReturn("oops");
        assertThatThrownBy(() -> service.send("student_profile", CONVERSATION_ID, "?"))
                .isInstanceOf(LlmUnavailableException.class);
        verify(llm, times(4)).chat(anyString(), anyString(), anyString());
    }

    @Test
    void aBusyModel_isAskedAgainOnce_thenTheFallbackModelAnswers() {
        config.setFallbackModels(List.of("gemini-unknown", "gemini-2.5-flash-lite"));
        when(llm.chat(anyString(), anyString(), eq("gemini-test")))
                .thenThrow(new LlmBusyException("503", null));
        when(llm.chat(anyString(), anyString(), eq("gemini-unknown")))
                .thenThrow(new LlmUnavailableException("Gemini API error: 404"));
        when(llm.chat(anyString(), anyString(), eq("gemini-2.5-flash-lite")))
                .thenReturn("{\"intent\":\"KNOWLEDGE\",\"answer\":\"Trả lời từ model dự phòng\"}");

        ChatMessageResponse answer = service.send("student_profile", CONVERSATION_ID, "Khi nào dùng the?")
                .getAssistantMessage();

        assertThat(answer.getContent()).isEqualTo("Trả lời từ model dự phòng");
        verify(llm, times(2)).chat(anyString(), anyString(), eq("gemini-test"));
        assertThat(sleeps).containsExactly(2000L);
        verify(messages).saveAll(org.mockito.ArgumentMatchers.<Iterable<ChatMessage>>argThat(turn ->
                "gemini-2.5-flash-lite".equals(((List<ChatMessage>) turn).get(1).getAiModel())));
    }

    @Test
    void everyModelBusy_isUnavailable_andTheMainModelErrorIsNotHidden() {
        when(llm.chat(anyString(), anyString(), anyString())).thenThrow(new LlmBusyException("503", null));
        assertThatThrownBy(() -> service.send("student_profile", CONVERSATION_ID, "?"))
                .isInstanceOf(LlmBusyException.class);

        org.mockito.Mockito.doThrow(new LlmUnavailableException("401 key"))
                .when(llm).chat(anyString(), anyString(), anyString());
        assertThatThrownBy(() -> service.send("student_profile", CONVERSATION_ID, "?"))
                .isInstanceOf(LlmUnavailableException.class).hasMessageContaining("401");
    }

    @Test
    void theQuestionIsStoredWithItsAnswer_inOneSave_askedBeforeItIsAnswered() {
        when(llm.chat(anyString(), anyString(), anyString())).thenReturn("{\"answer\":\"Được rồi\"}");

        SendChatMessageResponse res = service.send("student_profile", CONVERSATION_ID, "Coherence là gì?");

        verify(messages, times(1)).saveAll(any());
        verify(messages, never()).save(any());
        assertThat(res.getUserMessage().getContent()).isEqualTo("Coherence là gì?");
        assertThat(res.getUserMessage().getCreatedAt()).isNotNull();
        assertThat(res.getAssistantMessage().getContent()).isEqualTo("Được rồi");
    }

    @Test
    void aQuestionTheModelCannotAnswer_leavesNothingStored() {
        conversation.setTitle(null);
        when(llm.chat(anyString(), anyString(), anyString())).thenThrow(new LlmUnavailableException("down"));

        assertThatThrownBy(() -> service.send("student_profile", CONVERSATION_ID, "Coherence là gì?"))
                .isInstanceOf(LlmUnavailableException.class);

        verify(messages, never()).save(any());
        verify(messages, never()).saveAll(any());
        verify(conversations, never()).save(any());
        assertThat(conversation.getTitle()).isNull();
    }

    @Test
    void noModelCallIsStarted_whenItsTimeoutNoLongerFitsBeforeTheDeadline() {
        config.setFallbackModels(List.of("gemini-2.5-flash-lite"));
        // The first call takes 25 s and the model is busy: 80 - 25 - 2 (pause) = 53 s left, under the 60 s timeout
        when(llm.chat(anyString(), anyString(), anyString())).thenAnswer(inv -> {
            now = now.plusSeconds(25);
            throw new LlmBusyException("503", null);
        });

        assertThatThrownBy(() -> service.send("student_profile", CONVERSATION_ID, "?"))
                .isInstanceOf(LlmTimeoutException.class);

        verify(llm, times(1)).chat(anyString(), anyString(), anyString());
        verify(messages, never()).saveAll(any());
    }

    @Test
    void retrievalThatTakesTooLong_leavesNoTimeForTheModel() {
        when(retriever.retrieve(any(), any(), any(), anyString())).thenAnswer(inv -> {
            now = now.plusSeconds(30);
            return new ChatContext(IntentRouter.KNOWLEDGE, null, Map.of(), List.of(), Map.of(), true);
        });

        assertThatThrownBy(() -> service.send("student_profile", CONVERSATION_ID, "?"))
                .isInstanceOf(LlmTimeoutException.class);
        verify(llm, never()).chat(anyString(), anyString(), anyString());
    }

    @Test
    void chatModels_mainThenFallbacks_withoutDuplicates() {
        config.setFallbackModels(List.of("gemini-2.5-flash-lite", "gemini-test", " "));
        assertThat(service.chatModels()).containsExactly("gemini-test", "gemini-2.5-flash-lite");
        config.setModel("gemini-2.5-flash");
        assertThat(service.chatModels()).containsExactly("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-test");
    }

    @Test
    void aMessageThatIsBlankOrTooLong_isRejected() {
        assertThatThrownBy(() -> service.send("student_profile", CONVERSATION_ID, "  "))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.send("student_profile", CONVERSATION_ID, "x".repeat(1001)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void aSubmissionChat_needsAGradedWritingOrSpeakingAttemptOfTheLearner() {
        Users other = Users.builder().id(UUID.randomUUID()).build();
        UserSubmission othersAttempt = UserSubmission.builder().id(ATTEMPT).user(other)
                .exercise(Exercise.builder().skillType(SkillType.WRITING).title("W").build())
                .status(SubmissionStatus.GRADED).build();
        when(submissions.findByIdWithExerciseAndUser(ATTEMPT)).thenReturn(Optional.of(othersAttempt));
        ChatConversationRequest request = new ChatConversationRequest(ChatConversation.SUBMISSION, ATTEMPT);

        assertThatThrownBy(() -> service.openConversation("student_profile", request))
                .isInstanceOf(ResourceNotFoundException.class);

        othersAttempt.setUser(Users.builder().id(USER_ID).build());
        othersAttempt.getExercise().setSkillType(SkillType.READING);
        assertThatThrownBy(() -> service.openConversation("student_profile", request))
                .isInstanceOf(BadRequestException.class);
        verify(conversations, never()).save(any());
    }
}
