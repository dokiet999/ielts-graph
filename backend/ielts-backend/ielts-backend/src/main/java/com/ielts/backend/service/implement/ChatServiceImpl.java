package com.ielts.backend.service.implement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ChatConfig;
import com.ielts.backend.config.LlmConfig;
import com.ielts.backend.dto.request.ChatConversationRequest;
import com.ielts.backend.dto.response.ChatConversationResponse;
import com.ielts.backend.dto.response.ChatMessageResponse;
import com.ielts.backend.dto.response.ChatMessageResponse.Citation;
import com.ielts.backend.dto.response.ChatMessageResponse.SuggestedPractice;
import com.ielts.backend.dto.response.PracticeItemResponse;
import com.ielts.backend.dto.response.SendChatMessageResponse;
import com.ielts.backend.entity.ChatConversation;
import com.ielts.backend.entity.ChatMessage;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.LlmBusyException;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.repository.ChatConversationRepository;
import com.ielts.backend.repository.ChatMessageRepository;
import com.ielts.backend.repository.FinalTestSessionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.security.ChatRateLimiter;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.ChatService;
import com.ielts.backend.service.PracticeItemService;
import com.ielts.backend.service.chat.ChatPrompt;
import com.ielts.backend.service.chat.ContextRetriever;
import com.ielts.backend.service.chat.ContextRetriever.CandidateResource;
import com.ielts.backend.service.chat.ContextRetriever.ChatContext;
import com.ielts.backend.service.chat.ContextRetriever.ContextChunk;
import com.ielts.backend.service.chat.IntentRouter;
import com.ielts.backend.service.llm.LlmClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The chatbot flow of one message (rag_analysist.md, E2):
 * checks (owner, length, rate limit, final test) → intent ({@link IntentRouter}) → GraphRAG retrieval
 * ({@link ContextRetriever}) → one Gemini call (JSON) → post-check (citations only from the context, practice only
 * from the candidates, added to "My practice") → stored with what it was built from.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    static final String FINAL_TEST_REFUSAL = "Bạn đang làm bài thi cuối khoá nên trợ lý tạm thời không trả lời. "
            + "Hãy quay lại sau khi nộp bài nhé. Chúc bạn làm bài tốt!";
    static final int MAX_SUGGESTED = 3;
    private static final int TITLE_CHARS = 80;
    private static final long REUSE_HOURS = 24;

    private final ChatConfig config;
    private final LlmConfig llmConfig;
    private final UserRepository userRepository;
    private final UserSubmissionRepository userSubmissionRepository;
    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final FinalTestSessionRepository finalTestSessionRepository;
    private final ChatRateLimiter rateLimiter;
    private final IntentRouter intentRouter;
    private final ContextRetriever contextRetriever;
    private final LlmClient llmClient;
    private final PracticeItemService practiceItemService;
    private final ObjectMapper objectMapper;

    private volatile String systemPrompt;

    /** Waits before asking a busy model again; replaced in tests. */
    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    Sleeper sleeper = Thread::sleep;
    /** Measures the answer deadline; replaced in tests. */
    Clock clock = Clock.systemUTC();

    /** An answer and the model that wrote it. */
    record ModelAnswer(ChatPrompt.Answer answer, String model) {}

    @Override
    public ChatConversationResponse openConversation(String username, ChatConversationRequest request) {
        Users user = requireStudent(username);
        String type = request.getContextType();
        ChatConversation conversation;
        if (ChatConversation.SUBMISSION.equals(type)) {
            UserSubmission submission = ownGradedAttempt(user, request.getContextId());
            conversation = conversationRepository
                    .findFirstByUserIdAndContextTypeAndContextIdOrderByUpdatedAtDesc(user.getId(), type,
                            submission.getId())
                    .orElseGet(() -> conversationRepository.save(ChatConversation.builder()
                            .userId(user.getId())
                            .contextType(type)
                            .contextId(submission.getId())
                            .title(truncate("Bài " + submission.getExercise().getTitle(), TITLE_CHARS))
                            .build()));
        } else {
            LocalDateTime since = LocalDateTime.now().minusHours(REUSE_HOURS);
            conversation = conversationRepository
                    .findFirstByUserIdAndContextTypeAndContextIdIsNullOrderByUpdatedAtDesc(user.getId(), type)
                    .filter(c -> c.getUpdatedAt() != null && c.getUpdatedAt().isAfter(since))
                    .orElseGet(() -> conversationRepository.save(ChatConversation.builder()
                            .userId(user.getId())
                            .contextType(type)
                            .build()));
        }
        return toResponse(conversation);
    }

    @Override
    public ChatConversationResponse getConversation(String username, UUID conversationId) {
        Users user = requireStudent(username);
        return toResponse(ownConversation(user, conversationId));
    }

    @Override
    public SendChatMessageResponse send(String username, UUID conversationId, String text) {
        Users user = requireStudent(username);
        ChatConversation conversation = ownConversation(user, conversationId);
        String question = text == null ? "" : text.strip();
        if (question.isEmpty() || question.length() > config.getMaxQuestionChars()) {
            throw new BadRequestException("CHAT_INVALID_MESSAGE",
                    "The message must have 1 to " + config.getMaxQuestionChars() + " characters");
        }
        rateLimiter.acquire(user.getId());
        Instant deadline = clock.instant().plus(config.getAnswerDeadline());

        List<ChatMessage> history = lastTurns(conversation.getId());
        // Stored only with its answer: a question the model could not answer leaves nothing behind (no orphan
        // question in the history sent to the model, no duplicate when the learner sends it again)
        ChatMessage userMessage = ChatMessage.builder()
                .conversationId(conversation.getId())
                .role(ChatMessage.USER)
                .content(question)
                .createdAt(LocalDateTime.now())
                .build();

        // No help during a final test: answered without calling the model
        if (finalTestSessionRepository.existsByUserIdAndSubmittedAtIsNullAndExpiresAtAfter(user.getId(),
                LocalDateTime.now())) {
            ChatMessage refusal = ChatMessage.builder()
                    .conversationId(conversation.getId())
                    .role(ChatMessage.ASSISTANT)
                    .content(FINAL_TEST_REFUSAL)
                    .intent(IntentRouter.REFUSED)
                    .citations(List.of())
                    .resources(List.of())
                    .build();
            List<ChatMessage> saved = saveTurn(conversation, userMessage, refusal);
            return new SendChatMessageResponse(toResponse(saved.get(0)), toResponse(saved.get(1)));
        }

        long start = System.currentTimeMillis();
        String intent = intentRouter.route(conversation.getContextType(), question);
        ChatContext context = contextRetriever.retrieve(user.getUsername(), conversation, intent, question);
        String prompt = ChatPrompt.userPrompt(conversation.getContextType(), history, context, question,
                objectMapper);
        ModelAnswer modelAnswer = ask(prompt, deadline);
        ChatPrompt.Answer answer = modelAnswer.answer();
        String finalIntent = answer.intent() != null ? answer.intent() : intent;

        List<ChatMessage> saved = saveTurn(conversation, userMessage, ChatMessage.builder()
                .conversationId(conversation.getId())
                .role(ChatMessage.ASSISTANT)
                .content(answer.answer())
                .intent(finalIntent)
                .citations(citations(answer, context))
                .resources(List.of())
                .aiModel(modelAnswer.model())
                .promptVersion(ChatPrompt.PROMPT_VERSION)
                .latencyMs((int) (System.currentTimeMillis() - start))
                .build());
        userMessage = saved.get(0);
        ChatMessage assistant = saved.get(1);
        // After the answer is stored (the practice items refer to it); a failure here only loses the cards
        if (!IntentRouter.OUT_OF_SCOPE.equals(finalIntent)) {
            List<Map<String, Object>> resources = suggestedPractice(user, answer, context, assistant.getId());
            if (!resources.isEmpty()) {
                assistant.setResources(resources);
                assistant = messageRepository.save(assistant);
            }
        }
        log.info("Chat answer: intent={}, chunks={}, citations={}, practice={}, {} ms", finalIntent,
                context.chunks().size(), assistant.getCitations().size(), assistant.getResources().size(),
                assistant.getLatencyMs());
        return new SendChatMessageResponse(toResponse(userMessage), toResponse(assistant));
    }

    /**
     * The question and its answer, in one transaction ({@code saveAll}): either both are stored or neither.
     * The conversation is touched only then.
     */
    private List<ChatMessage> saveTurn(ChatConversation conversation, ChatMessage question, ChatMessage answer) {
        List<ChatMessage> saved = messageRepository.saveAll(List.of(question, answer));
        touch(conversation, question.getContent());
        return saved;
    }

    /**
     * The chat model, then the fallbacks. A busy model (429/503) is asked again once after a short wait, then the
     * next one is tried; an answer that is not the expected JSON is asked again once. A call is started only when
     * the LLM timeout still fits before {@code deadline}, so the message never outlasts it.
     */
    private ModelAnswer ask(String prompt, Instant deadline) {
        LlmUnavailableException lastError = null;
        List<String> models = chatModels();
        for (String model : models) {
            boolean fallback = !model.equals(models.get(0));
            int busy = 0;
            int malformed = 0;
            while (true) {
                if (Duration.between(clock.instant(), deadline).compareTo(callTimeout()) < 0) {
                    log.warn("Chat: no time left for another model call (last error: {})",
                            lastError != null ? lastError.getMessage() : "none");
                    throw new LlmTimeoutException("The chatbot could not answer in time");
                }
                String raw;
                try {
                    raw = llmClient.chat(systemPrompt(), prompt, model);
                } catch (LlmBusyException e) {
                    lastError = e;
                    if (++busy > 1) {
                        log.warn("Chat: model {} still busy, trying the next model", model);
                        break;
                    }
                    pause();
                    continue;
                } catch (LlmUnavailableException e) {
                    // A fallback that this key cannot use (unknown model, 404...) is skipped; the main one is not
                    if (!fallback) {
                        throw e;
                    }
                    lastError = e;
                    log.warn("Chat: fallback model {} not usable ({}), trying the next one", model, e.getMessage());
                    break;
                }
                ChatPrompt.Answer answer = ChatPrompt.parse(raw, objectMapper);
                if (answer != null) {
                    return new ModelAnswer(answer, model);
                }
                log.warn("Chat: the answer of {} is not the expected JSON (attempt {})", model, malformed + 1);
                if (++malformed > 1) {
                    throw new LlmUnavailableException("The chatbot answer could not be read");
                }
            }
        }
        throw lastError != null ? lastError : new LlmUnavailableException("No chatbot model is available");
    }

    /** The chat model (or the grading model), then the fallbacks, without duplicates. */
    List<String> chatModels() {
        LinkedHashSet<String> models = new LinkedHashSet<>();
        models.add(config.getModel() != null && !config.getModel().isBlank()
                ? config.getModel().strip() : llmClient.getModelName());
        if (config.getFallbackModels() != null) {
            config.getFallbackModels().stream().filter(m -> m != null && !m.isBlank()).map(String::strip)
                    .forEach(models::add);
        }
        return List.copyOf(models);
    }

    /** The longest a model call can wait for its answer (the read timeout of the LLM client). */
    private Duration callTimeout() {
        Integer seconds = llmConfig.getTimeoutSeconds();
        return Duration.ofSeconds(seconds != null && seconds > 0 ? seconds : 30);
    }

    private void pause() {
        try {
            sleeper.sleep(config.getBusyRetryDelay().toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmUnavailableException("Interrupted while waiting for the chatbot model");
        }
    }

    /** Only the chunks that were in the prompt: a cited id the model made up is dropped. */
    private static List<Map<String, Object>> citations(ChatPrompt.Answer answer, ChatContext context) {
        Map<String, ContextChunk> byId = new LinkedHashMap<>();
        context.chunks().forEach(c -> byId.put(c.id(), c));
        List<Map<String, Object>> citations = new ArrayList<>();
        for (String id : answer.citations()) {
            ContextChunk c = byId.get(id);
            if (c != null) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", c.id());
                m.put("title", c.title());
                m.put("sourceType", c.sourceType());
                m.put("sourceId", c.sourceId());
                citations.add(m);
            }
        }
        return citations;
    }

    /** Only practice the platform offered; each one is added to "My practice" (source CHAT) when possible. */
    private List<Map<String, Object>> suggestedPractice(Users user, ChatPrompt.Answer answer, ChatContext context,
                                                        UUID messageId) {
        List<Map<String, Object>> resources = new ArrayList<>();
        for (String id : answer.suggestedResources()) {
            CandidateResource r = context.resources().get(id);
            if (r == null || resources.size() >= MAX_SUGGESTED) {
                continue;
            }
            UUID practiceItemId = null;
            try {
                PracticeItemResponse item = practiceItemService.recordChatSuggestion(user.getId(), r.resourceId(),
                        context.skill() != null ? context.skill() : "SKILL_W", r.errorType(), messageId);
                practiceItemId = item != null ? item.getId() : null;
            } catch (RuntimeException e) {
                log.warn("Chat: {} not added to the practice list ({})", r.resourceId(), e.getMessage());
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("resourceId", r.resourceId());
            m.put("nameVi", r.nameVi());
            m.put("nameEn", r.nameEn());
            m.put("kind", r.kind());
            m.put("exerciseId", r.exerciseId().toString());
            m.put("practiceItemId", practiceItemId != null ? practiceItemId.toString() : null);
            m.put("errorType", r.errorType());
            m.put("errorName", r.errorName());
            resources.add(m);
        }
        return resources;
    }

    private List<ChatMessage> lastTurns(UUID conversationId) {
        List<ChatMessage> all = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
        int keep = config.getHistoryTurns() * 2;
        return all.size() <= keep ? all : all.subList(all.size() - keep, all.size());
    }

    private void touch(ChatConversation conversation, String question) {
        if (conversation.getTitle() == null || conversation.getTitle().isBlank()) {
            conversation.setTitle(truncate(question, TITLE_CHARS));
        }
        conversation.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conversation);
    }

    private String systemPrompt() {
        String prompt = systemPrompt;
        if (prompt == null) {
            try (InputStream in = new ClassPathResource(ChatPrompt.SYSTEM_PROMPT_PATH).getInputStream()) {
                prompt = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new IllegalStateException("Could not load " + ChatPrompt.SYSTEM_PROMPT_PATH, e);
            }
            systemPrompt = prompt;
        }
        return prompt;
    }

    private UserSubmission ownGradedAttempt(Users user, UUID submissionId) {
        if (submissionId == null) {
            throw new BadRequestException("CHAT_INVALID_CONTEXT", "contextId is required for a SUBMISSION chat");
        }
        UserSubmission submission = userSubmissionRepository.findByIdWithExerciseAndUser(submissionId)
                .filter(s -> s.getUser() != null && user.getId().equals(s.getUser().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));
        SkillType skill = submission.getExercise() != null ? submission.getExercise().getSkillType() : null;
        if (submission.getStatus() != SubmissionStatus.GRADED
                || (skill != SkillType.WRITING && skill != SkillType.SPEAKING)) {
            throw new BadRequestException("CHAT_INVALID_CONTEXT",
                    "Only a graded Writing or Speaking attempt can be discussed");
        }
        return submission;
    }

    private ChatConversation ownConversation(Users user, UUID conversationId) {
        return conversationRepository.findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Conversation", conversationId));
    }

    private Users requireStudent(String username) {
        Users user = userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
        if (user.getRole() != Role.STUDENT) {
            throw new ForbiddenException("Only students can use the chatbot");
        }
        return user;
    }

    private ChatConversationResponse toResponse(ChatConversation c) {
        return ChatConversationResponse.builder()
                .id(c.getId())
                .contextType(c.getContextType())
                .contextId(c.getContextId())
                .title(c.getTitle())
                .messages(messageRepository.findByConversationIdOrderByCreatedAtAsc(c.getId()).stream()
                        .map(ChatServiceImpl::toResponse).toList())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    static ChatMessageResponse toResponse(ChatMessage m) {
        return ChatMessageResponse.builder()
                .id(m.getId())
                .role(m.getRole())
                .content(m.getContent())
                .intent(m.getIntent())
                .citations(m.getCitations() == null ? List.of() : m.getCitations().stream()
                        .map(c -> Citation.builder()
                                .id(str(c.get("id")))
                                .title(str(c.get("title")))
                                .sourceType(str(c.get("sourceType")))
                                .sourceId(str(c.get("sourceId")))
                                .build())
                        .toList())
                .resources(m.getResources() == null ? List.of() : m.getResources().stream()
                        .map(r -> SuggestedPractice.builder()
                                .resourceId(str(r.get("resourceId")))
                                .nameVi(str(r.get("nameVi")))
                                .nameEn(str(r.get("nameEn")))
                                .kind(str(r.get("kind")))
                                .exerciseId(uuid(r.get("exerciseId")))
                                .practiceItemId(uuid(r.get("practiceItemId")))
                                .errorType(str(r.get("errorType")))
                                .errorName(str(r.get("errorName")))
                                .build())
                        .toList())
                .createdAt(m.getCreatedAt())
                .build();
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }

    private static UUID uuid(Object value) {
        try {
            return value == null ? null : UUID.fromString(value.toString());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String truncate(String text, int max) {
        String t = text == null ? "" : text.strip().replaceAll("\\s+", " ");
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }
}
