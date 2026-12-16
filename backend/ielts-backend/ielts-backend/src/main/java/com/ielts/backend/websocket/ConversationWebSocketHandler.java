package com.ielts.backend.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ConversationConfig;
import com.ielts.backend.dto.response.FlashcardItemResponse;
import com.ielts.backend.dto.response.FlashcardStudySessionResponse;
import com.ielts.backend.entity.ConversationSession;
import com.ielts.backend.entity.ConversationTurn;
import com.ielts.backend.entity.Scenario;
import com.ielts.backend.entity.ScenarioTask;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ConversationMode;
import com.ielts.backend.enums.ConversationSessionStatus;
import com.ielts.backend.enums.ConversationSpeaker;
import com.ielts.backend.repository.ConversationSessionRepository;
import com.ielts.backend.repository.ConversationTurnRepository;
import com.ielts.backend.repository.ScenarioRepository;
import com.ielts.backend.repository.ScenarioTaskRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.FlashcardService;
import com.ielts.backend.service.conversation.ConversationAssessmentService;
import com.ielts.backend.service.conversation.ConversationQueryService;
import com.ielts.backend.service.conversation.SentenceBoundarySplitter;
import com.ielts.backend.service.conversation.TurnAnalyzer;
import com.ielts.backend.service.conversation.lock.VoiceSessionLockManager;
import com.ielts.backend.service.conversation.speech.ConversationSpeechClient;
import com.ielts.backend.service.conversation.speech.ConversationTtsClient;
import com.ielts.backend.service.conversation.speech.TurnSpeechResult;
import com.ielts.backend.service.llm.LlmClient;
import com.ielts.backend.service.llm.LlmClient.ChatMessage;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Full-duplex WebSocket Gateway implementing SRD F2/F3 protocol, UC-03 streaming STT -> LLM -> TTS + barge-in,
 * and UC-04 single-session distributed/atomic locking.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConversationWebSocketHandler extends AbstractWebSocketHandler {

    private static final int MAX_AUDIO_BUFFER_BYTES = 8 * 1024 * 1024;
    private static final int MAX_CONTEXT_TURNS = 10;

    private final ObjectMapper objectMapper;
    private final ConversationConfig config;
    private final VoiceSessionLockManager lockManager;
    private final UserRepository userRepository;
    private final ScenarioRepository scenarioRepository;
    private final ScenarioTaskRepository scenarioTaskRepository;
    private final ConversationSessionRepository sessionRepository;
    private final ConversationTurnRepository turnRepository;
    private final FlashcardService flashcardService;
    private final ConversationSpeechClient speechClient;
    private final ConversationTtsClient ttsClient;
    private final LlmClient llmClient;
    private final TurnAnalyzer turnAnalyzer;
    private final ConversationAssessmentService assessmentService;

    private final Map<String, ActiveWsState> activeSessions = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeatScheduler = Executors.newScheduledThreadPool(2);

    private static class ActiveWsState {
        final WebSocketSession ws;
        final String username;
        final Object sendLock = new Object();
        final ByteArrayOutputStream audioBuffer = new ByteArrayOutputStream();
        volatile UUID userId;
        volatile UUID dbSessionId;
        volatile AtomicBoolean activeTurnCancelled = new AtomicBoolean(false);
        volatile ScheduledFuture<?> heartbeatTask;
        volatile int nextTurnIndex = 1;

        ActiveWsState(WebSocketSession ws, String username) {
            this.ws = ws;
            this.username = username;
        }
    }

    @PreDestroy
    void shutdown() {
        heartbeatScheduler.shutdownNow();
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String username = (String) session.getAttributes().get(WsTicketHandshakeInterceptor.ATTR_USERNAME);
        if (username == null || username.isBlank()) {
            closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            return;
        }
        activeSessions.put(session.getId(), new ActiveWsState(session, username));
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
        ActiveWsState state = activeSessions.get(session.getId());
        if (state == null || state.dbSessionId == null) {
            return;
        }
        ByteBuffer payload = message.getPayload();
        byte[] bytes = new byte[payload.remaining()];
        payload.get(bytes);
        synchronized (state.audioBuffer) {
            if (state.audioBuffer.size() + bytes.length > MAX_AUDIO_BUFFER_BYTES) {
                state.audioBuffer.reset();
                sendJson(state, Map.of(
                        "type", "error",
                        "code", "AUDIO_TOO_LARGE",
                        "message", "Lượt nói vượt quá giới hạn dung lượng 8MB."
                ));
                return;
            }
            state.audioBuffer.writeBytes(bytes);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        ActiveWsState state = activeSessions.get(session.getId());
        if (state == null) {
            return;
        }
        try {
            JsonNode root = objectMapper.readTree(message.getPayload());
            String type = root.path("type").asText("").trim();
            switch (type) {
                case "session.start" -> handleSessionStart(state, root);
                case "audio.end" -> handleAudioEnd(state);
                case "text.message" -> handleTextTurn(state, root.path("text").asText(""));
                case "interrupt" -> handleInterrupt(state);
                case "session.finish" -> handleSessionFinish(state);
                case "ping" -> handlePing(state);
                default -> sendJson(state, Map.of("type", "error", "code", "UNKNOWN_EVENT", "message", "Unsupported message type: " + type));
            }
        } catch (Exception ex) {
            log.warn("Malformed WebSocket text payload from {}: {}", state.username, ex.getMessage());
            sendJson(state, Map.of("type", "error", "code", "BAD_MESSAGE", "message", "Invalid JSON payload"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        ActiveWsState state = activeSessions.remove(session.getId());
        if (state == null) {
            return;
        }
        state.activeTurnCancelled.set(true);
        if (state.heartbeatTask != null) {
            state.heartbeatTask.cancel(true);
        }
        if (state.userId != null && state.dbSessionId != null) {
            lockManager.release(state.userId, state.dbSessionId.toString());
        }
    }

    private void handleSessionStart(ActiveWsState state, JsonNode root) {
        Users user = userRepository.findByUsername(DbUserDetailsService.normalize(state.username)).orElse(null);
        if (user == null) {
            sendJson(state, Map.of("type", "session.rejected", "code", "UNAUTHORIZED", "message", "Unknown user"));
            return;
        }
        state.userId = user.getId();

        String requestedSessionId = root.path("sessionId").asText("").trim();
        UUID sessionUuid;
        boolean reconnecting = false;
        if (!requestedSessionId.isEmpty()) {
            try {
                sessionUuid = UUID.fromString(requestedSessionId);
                reconnecting = sessionRepository.findByIdWithUserAndScenario(sessionUuid)
                        .filter(s -> s.getUser().getId().equals(user.getId()) && s.getStatus() == ConversationSessionStatus.ACTIVE)
                        .isPresent();
            } catch (IllegalArgumentException e) {
                sessionUuid = UUID.randomUUID();
            }
        } else {
            sessionUuid = UUID.randomUUID();
        }

        int ttlSec = config.getLock().getTtlSeconds();
        String initialLockId = sessionUuid.toString();
        if (!lockManager.acquireOrReconnect(user.getId(), initialLockId, ttlSec)) {
            sendJson(state, Map.of(
                    "type", "session.rejected",
                    "code", "SESSION_ALREADY_ACTIVE",
                    "message", "Bạn đang nói chuyện với AI trên thiết bị hoặc tab khác."
            ));
            return;
        }

        ConversationSession dbSession;
        List<ScenarioTask> tasks = List.of();
        Scenario scenario = null;

        try {
            if (reconnecting) {
                dbSession = sessionRepository.findByIdWithUserAndScenario(sessionUuid).orElseThrow();
                scenario = dbSession.getScenario();
                if (scenario != null) {
                    tasks = scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(scenario.getId());
                }
                List<ConversationTurn> existingTurns = turnRepository.findBySessionIdOrderByTurnIndexAsc(sessionUuid);
                state.nextTurnIndex = existingTurns.isEmpty() ? 1 : existingTurns.get(existingTurns.size() - 1).getTurnIndex() + 1;
            } else {
                String modeStr = root.path("mode").asText("FREE_TALK").trim().toUpperCase(Locale.ROOT);
                ConversationMode mode = "SCENARIO".equals(modeStr) ? ConversationMode.SCENARIO : ConversationMode.FREE_TALK;

                String scenarioIdStr = root.path("scenarioId").asText("").trim();
                if (mode == ConversationMode.SCENARIO && !scenarioIdStr.isEmpty()) {
                    scenario = scenarioRepository.findById(UUID.fromString(scenarioIdStr)).orElse(null);
                    if (scenario != null) {
                        tasks = scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(scenario.getId());
                    }
                }
                String accent = normalizeAccent(root.path("accent").asText(scenario != null ? scenario.getDefaultAccent() : "US"));
                String gender = normalizeGender(root.path("gender").asText(scenario != null ? scenario.getDefaultGender() : "FEMALE"));
                String topic = root.path("topic").asText(scenario != null ? scenario.getTopic() : "Everyday English").trim();
                String difficulty = root.path("difficultyLevel").asText(scenario != null ? scenario.getDifficultyLevel().name() : "INTERMEDIATE");

                List<Map<String, Object>> injectedCards = loadDueFlashcardsForSession(state.username);

                dbSession = sessionRepository.saveAndFlush(ConversationSession.builder()
                        .user(user)
                        .mode(mode)
                        .scenario(scenario)
                        .topic(topic.isEmpty() ? "Everyday English" : topic)
                        .difficultyLevel(difficulty)
                        .voiceAccent(accent)
                        .voiceGender(gender)
                        .status(ConversationSessionStatus.ACTIVE)
                        .injectedFlashcards(injectedCards)
                        .build());
                sessionUuid = dbSession.getId();
                // Re-bind lock from temporary/initial ID to persisted DB session UUID
                if (!sessionUuid.toString().equals(initialLockId)) {
                    lockManager.release(user.getId(), initialLockId);
                    if (!lockManager.acquireOrReconnect(user.getId(), sessionUuid.toString(), ttlSec)) {
                        sendJson(state, Map.of(
                                "type", "session.rejected",
                                "code", "SESSION_ALREADY_ACTIVE",
                                "message", "Bạn đang nói chuyện với AI trên thiết bị hoặc tab khác."
                        ));
                        return;
                    }
                }
            }
        } catch (RuntimeException ex) {
            lockManager.release(user.getId(), initialLockId);
            throw ex;
        }

        state.dbSessionId = sessionUuid;
        startHeartbeat(state);

        List<ConversationTurn> initialTurns = turnRepository.findBySessionIdOrderByTurnIndexAsc(sessionUuid);
        Map<String, Object> startedPayload = new LinkedHashMap<>();
        startedPayload.put("type", "session.started");
        startedPayload.put("sessionId", sessionUuid.toString());
        startedPayload.put("mode", dbSession.getMode().name());
        startedPayload.put("topic", dbSession.getTopic());
        startedPayload.put("voiceAccent", dbSession.getVoiceAccent());
        startedPayload.put("voiceGender", dbSession.getVoiceGender());
        startedPayload.put("completedTaskIds", dbSession.getCompletedTaskIds());
        startedPayload.put("injectedFlashcards", dbSession.getInjectedFlashcards());
        startedPayload.put("matchedFlashcardIds", dbSession.getMatchedFlashcardIds());
        startedPayload.put("tasks", tasks.stream().map(ConversationQueryService::toTaskItem).toList());
        startedPayload.put("turns", initialTurns.stream().map(t -> Map.of(
                "id", t.getId().toString(),
                "turnIndex", t.getTurnIndex(),
                "speaker", t.getSpeaker().name(),
                "transcript", t.getTranscript()
        )).toList());
        sendJson(state, startedPayload);

        if (!reconnecting) {
            String opening = scenario != null
                    ? scenario.getAiOpeningLine()
                    : "Hi there! I'm glad to chat with you about " + dbSession.getTopic() + ". What's on your mind today?";
            ConversationSession finalSession = dbSession;
            Thread.startVirtualThread(() -> emitOpeningGreeting(state, finalSession, opening));
        }
    }

    private void emitOpeningGreeting(ActiveWsState state, ConversationSession dbSession, String opening) {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        state.activeTurnCancelled = cancelled;

        sendJson(state, Map.of("type", "ai.text.delta", "delta", opening));
        boolean hasTtsAudio = false;
        if (!cancelled.get()) {
            Optional<byte[]> wav = ttsClient.synthesizeSentence(opening, dbSession.getVoiceAccent(), dbSession.getVoiceGender());
            if (wav.isPresent() && !cancelled.get()) {
                hasTtsAudio = true;
                sendBinary(state, wav.get());
            }
        }
        ConversationTurn aiTurn = turnRepository.saveAndFlush(ConversationTurn.builder()
                .session(dbSession)
                .turnIndex(state.nextTurnIndex++)
                .speaker(ConversationSpeaker.AI)
                .transcript(opening)
                .build());
        sendJson(state, Map.of(
                "type", "ai.text.done",
                "turnId", aiTurn.getId().toString(),
                "text", opening,
                "hasServerAudio", hasTtsAudio
        ));
    }

    private void handleAudioEnd(ActiveWsState state) {
        if (state.dbSessionId == null) {
            return;
        }
        byte[] audioBytes;
        synchronized (state.audioBuffer) {
            audioBytes = state.audioBuffer.toByteArray();
            state.audioBuffer.reset();
        }
        if (audioBytes.length < 100) {
            sendJson(state, Map.of("type", "stt.empty", "message", "Không ghi nhận được âm thanh rõ ràng."));
            return;
        }
        // Cancel any previous AI reply still streaming
        state.activeTurnCancelled.set(true);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        state.activeTurnCancelled = cancelled;

        Thread.startVirtualThread(() -> {
            long turnStartMs = System.currentTimeMillis();
            try {
                TurnSpeechResult stt = speechClient.transcribeTurn(audioBytes, "turn.webm");
                if (stt.transcript() == null || stt.transcript().isBlank()) {
                    sendJson(state, Map.of("type", "stt.empty", "message", "Chưa nghe rõ câu nói, bạn hãy thử nói lại nhé."));
                    return;
                }
                processUserUtterance(state, stt.transcript(), stt.processingMs(), turnStartMs, cancelled);
            } catch (Exception ex) {
                log.warn("Speech turn failed for user {}: {}", state.username, ex.getMessage());
                sendJson(state, Map.of(
                        "type", "error",
                        "code", "SPEECH_TURN_FAILED",
                        "message", "Dịch vụ nhận diện giọng nói tạm thời không khả dụng. Bạn có thể gõ tin nhắn để tiếp tục."
                ));
            }
        });
    }

    private void handleTextTurn(ActiveWsState state, String text) {
        if (state.dbSessionId == null || text == null || text.isBlank()) {
            return;
        }
        state.activeTurnCancelled.set(true);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        state.activeTurnCancelled = cancelled;

        Thread.startVirtualThread(() ->
                processUserUtterance(state, text.trim(), 0, System.currentTimeMillis(), cancelled));
    }

    private void processUserUtterance(
            ActiveWsState state,
            String transcript,
            int sttMs,
            long turnStartMs,
            AtomicBoolean cancelled
    ) {
        ConversationSession session = sessionRepository.findByIdWithUserAndScenario(state.dbSessionId).orElse(null);
        if (session == null || session.getStatus() != ConversationSessionStatus.ACTIVE) {
            return;
        }

        ConversationTurn userTurn = turnRepository.saveAndFlush(ConversationTurn.builder()
                .session(session)
                .turnIndex(state.nextTurnIndex++)
                .speaker(ConversationSpeaker.USER)
                .transcript(transcript)
                .build());

        Map<String, Object> sttEvent = new LinkedHashMap<>();
        sttEvent.put("type", "stt.final");
        sttEvent.put("turnId", userTurn.getId().toString());
        sttEvent.put("transcript", transcript);
        sttEvent.put("processingMs", sttMs);
        sendJson(state, sttEvent);

        // Kick off background TurnAnalyzer (grammar corrections + F2 task checklist + SM-2 vocab hit)
        List<ScenarioTask> allTasks = session.getScenario() != null
                ? scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(session.getScenario().getId())
                : List.of();
        Thread.startVirtualThread(() -> runTurnAnalysis(state, session.getId(), userTurn.getId(), transcript, allTasks));

        // Stream AI conversational reply (LLM -> SentenceBoundarySplitter -> Kokoro/Piper TTS)
        List<ConversationTurn> historyTurns = turnRepository.findBySessionIdOrderByTurnIndexAsc(session.getId());
        int fromIdx = Math.max(0, historyTurns.size() - MAX_CONTEXT_TURNS);
        List<ChatMessage> history = historyTurns.subList(fromIdx, historyTurns.size()).stream()
                .map(t -> new ChatMessage(t.getSpeaker() == ConversationSpeaker.AI ? "model" : "user", t.getTranscript()))
                .toList();

        String systemPrompt = buildConversationSystemPrompt(session, allTasks);
        SentenceBoundarySplitter splitter = new SentenceBoundarySplitter();
        final int[] firstAudioMs = { -1 };
        final boolean[] serverAudioSent = { false };

        String aiText;
        if (config.getLlm().isFake()) {
            aiText = fakeAiReply(session, transcript);
            sendJson(state, Map.of("type", "ai.text.delta", "delta", aiText));
        } else {
            try {
                aiText = llmClient.streamChat(
                        systemPrompt,
                        history,
                        delta -> {
                            if (cancelled.get()) {
                                return;
                            }
                            sendJson(state, Map.of("type", "ai.text.delta", "delta", delta));
                            for (String sentence : splitter.append(delta)) {
                                if (cancelled.get()) {
                                    break;
                                }
                                synthesizeAndSendSentence(state, session, sentence, turnStartMs, firstAudioMs, serverAudioSent, cancelled);
                            }
                        },
                        cancelled::get
                );
            } catch (Exception ex) {
                log.warn("Streaming LLM fallback ({})", ex.getMessage());
                aiText = "That makes sense! Could you tell me a little more detail about that?";
                sendJson(state, Map.of("type", "ai.text.delta", "delta", aiText));
            }
        }

        String remainder = splitter.flushRemainder();
        if (!remainder.isEmpty() && !cancelled.get()) {
            synthesizeAndSendSentence(state, session, remainder, turnStartMs, firstAudioMs, serverAudioSent, cancelled);
        }

        if (firstAudioMs[0] < 0) {
            firstAudioMs[0] = (int) Math.max(1L, System.currentTimeMillis() - turnStartMs);
        }

        String cleanAiText = (aiText == null || aiText.isBlank())
                ? "I see, please go on."
                : aiText.trim();

        ConversationTurn aiTurn = turnRepository.saveAndFlush(ConversationTurn.builder()
                .session(session)
                .turnIndex(state.nextTurnIndex++)
                .speaker(ConversationSpeaker.AI)
                .transcript(cleanAiText)
                .firstAudioLatencyMs(firstAudioMs[0])
                .build());

        sendJson(state, Map.of(
                "type", "ai.text.done",
                "turnId", aiTurn.getId().toString(),
                "text", cleanAiText,
                "firstAudioLatencyMs", firstAudioMs[0],
                "hasServerAudio", serverAudioSent[0],
                "cancelled", cancelled.get()
        ));
    }

    private void synthesizeAndSendSentence(
            ActiveWsState state,
            ConversationSession session,
            String sentence,
            long turnStartMs,
            int[] firstAudioMs,
            boolean[] serverAudioSent,
            AtomicBoolean cancelled
    ) {
        if (cancelled.get()) {
            return;
        }
        sendJson(state, Map.of("type", "ai.sentence", "text", sentence));
        Optional<byte[]> wav = ttsClient.synthesizeSentence(sentence, session.getVoiceAccent(), session.getVoiceGender());
        if (wav.isPresent() && !cancelled.get()) {
            if (firstAudioMs[0] < 0) {
                firstAudioMs[0] = (int) Math.max(1L, System.currentTimeMillis() - turnStartMs);
            }
            serverAudioSent[0] = true;
            sendBinary(state, wav.get());
        }
    }

    private void runTurnAnalysis(
            ActiveWsState state,
            UUID sessionId,
            UUID userTurnId,
            String transcript,
            List<ScenarioTask> allTasks
    ) {
        ConversationSession session = sessionRepository.findByIdWithUserAndScenario(sessionId).orElse(null);
        if (session == null) {
            return;
        }
        Set<String> completed = new LinkedHashSet<>(session.getCompletedTaskIds());
        List<ScenarioTask> pending = allTasks.stream()
                .filter(t -> !completed.contains(t.getId().toString()))
                .toList();
        Set<String> matchedCards = new LinkedHashSet<>(session.getMatchedFlashcardIds());

        TurnAnalyzer.TurnAnalysisResult analysis = turnAnalyzer.analyze(
                state.username,
                transcript,
                pending,
                session.getInjectedFlashcards(),
                matchedCards
        );

        turnRepository.findById(userTurnId).ifPresent(turn -> {
            turn.setGrammarFeedback(analysis.toGrammarFeedbackMap());
            turnRepository.saveAndFlush(turn);
        });

        boolean sessionChanged = false;
        if (!analysis.newlyCompletedTaskIds().isEmpty()) {
            completed.addAll(analysis.newlyCompletedTaskIds());
            session.setCompletedTaskIds(new ArrayList<>(completed));
            sessionChanged = true;
        }
        if (!analysis.newlyMatchedFlashcardIds().isEmpty()) {
            matchedCards.addAll(analysis.newlyMatchedFlashcardIds());
            session.setMatchedFlashcardIds(new ArrayList<>(matchedCards));
            sessionChanged = true;
        }
        if (sessionChanged) {
            sessionRepository.saveAndFlush(session);
        }

        sendJson(state, Map.of(
                "type", "turn.feedback",
                "turnId", userTurnId.toString(),
                "corrections", analysis.corrections(),
                "vocabularySuggestions", analysis.vocabularySuggestions(),
                "matchedFlashcardIds", new ArrayList<>(matchedCards)
        ));

        if (!analysis.newlyCompletedTaskIds().isEmpty() || !analysis.newlyMatchedFlashcardIds().isEmpty()) {
            boolean allDone = !allTasks.isEmpty() && completed.size() >= allTasks.size();
            sendJson(state, Map.of(
                    "type", "task.updated",
                    "completedTaskIds", new ArrayList<>(completed),
                    "matchedFlashcardIds", new ArrayList<>(matchedCards),
                    "allTasksCompleted", allDone
            ));
        }
    }

    private void handleInterrupt(ActiveWsState state) {
        state.activeTurnCancelled.set(true);
        sendJson(state, Map.of("type", "ai.interrupted"));
    }

    private void handleSessionFinish(ActiveWsState state) {
        if (state.dbSessionId == null) {
            return;
        }
        state.activeTurnCancelled.set(true);
        ConversationSession finalized = assessmentService.finalizeAndAssess(state.dbSessionId);
        if (state.userId != null) {
            lockManager.release(state.userId, state.dbSessionId.toString());
        }
        sendJson(state, Map.of(
                "type", "session.ended",
                "sessionId", finalized.getId().toString(),
                "reason", "USER_FINISHED"
        ));
    }

    private void handlePing(ActiveWsState state) {
        if (state.userId != null && state.dbSessionId != null) {
            boolean ok = lockManager.renew(state.userId, state.dbSessionId.toString(), config.getLock().getTtlSeconds());
            if (!ok) {
                sendJson(state, Map.of("type", "session.ended", "reason", "LOCK_LOST"));
                closeQuietly(state.ws, CloseStatus.NORMAL);
                return;
            }
        }
        sendJson(state, Map.of("type", "pong"));
    }

    private void startHeartbeat(ActiveWsState state) {
        if (state.heartbeatTask != null) {
            state.heartbeatTask.cancel(true);
        }
        int intervalSec = Math.max(5, config.getLock().getHeartbeatSeconds());
        state.heartbeatTask = heartbeatScheduler.scheduleAtFixedRate(() -> {
            if (!state.ws.isOpen() || state.userId == null || state.dbSessionId == null) {
                return;
            }
            boolean ok = lockManager.renew(state.userId, state.dbSessionId.toString(), config.getLock().getTtlSeconds());
            if (!ok) {
                sendJson(state, Map.of("type", "session.ended", "reason", "LOCK_LOST"));
                closeQuietly(state.ws, CloseStatus.NORMAL);
            }
        }, intervalSec, intervalSec, TimeUnit.SECONDS);
    }

    private List<Map<String, Object>> loadDueFlashcardsForSession(String username) {
        try {
            FlashcardStudySessionResponse due = flashcardService.getDueStudySession(username);
            if (due == null || due.getCards() == null) {
                return List.of();
            }
            List<Map<String, Object>> picked = new ArrayList<>();
            for (FlashcardItemResponse card : due.getCards()) {
                if (card.getTerm() == null || card.getTerm().isBlank()) {
                    continue;
                }
                picked.add(Map.of(
                        "cardId", card.getId().toString(),
                        "term", card.getTerm(),
                        "definitionVi", card.getDefinitionVi() != null ? card.getDefinitionVi() : ""
                ));
                if (picked.size() >= 3) {
                    break;
                }
            }
            return picked;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private static String buildConversationSystemPrompt(ConversationSession session, List<ScenarioTask> tasks) {
        if (session.getMode() == ConversationMode.SCENARIO && session.getScenario() != null) {
            Scenario s = session.getScenario();
            StringBuilder sb = new StringBuilder(s.getSystemPrompt());
            sb.append("\nStay strictly in character. Reply in 1 to 3 natural spoken sentences suitable for voice playback (no markdown, no bullet lists).");
            if (!tasks.isEmpty()) {
                sb.append("\nConversation goals the learner is trying to complete:");
                for (ScenarioTask t : tasks) {
                    sb.append("\n- ").append(t.getDescription());
                }
            }
            return sb.toString();
        }
        return "You are a warm, encouraging English speaking partner discussing '" + session.getTopic()
                + "' at " + session.getDifficultyLevel() + " level. "
                + "Respond naturally in 1 to 3 concise spoken sentences (no markdown or bullet points) and end with a follow-up question to keep the conversation flowing.";
    }

    private static String fakeAiReply(ConversationSession session, String transcript) {
        if (session.getMode() == ConversationMode.SCENARIO) {
            return "Thank you for sharing that! Let me take care of that request for you right away. Is there anything else you would like to ask?";
        }
        return "That's an interesting point about " + session.getTopic() + ". Could you explain why you feel that way?";
    }

    private void sendJson(ActiveWsState state, Map<String, Object> payload) {
        if (!state.ws.isOpen()) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(payload);
            synchronized (state.sendLock) {
                if (state.ws.isOpen()) {
                    state.ws.sendMessage(new TextMessage(json));
                }
            }
        } catch (IOException ex) {
            log.debug("Could not send WS text to {}: {}", state.username, ex.getMessage());
        }
    }

    private void sendBinary(ActiveWsState state, byte[] wavBytes) {
        if (!state.ws.isOpen() || wavBytes == null || wavBytes.length == 0) {
            return;
        }
        try {
            synchronized (state.sendLock) {
                if (state.ws.isOpen()) {
                    state.ws.sendMessage(new BinaryMessage(wavBytes));
                }
            }
        } catch (IOException ex) {
            log.debug("Could not send WS audio to {}: {}", state.username, ex.getMessage());
        }
    }

    private static void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            if (session.isOpen()) {
                session.close(status);
            }
        } catch (IOException ignored) {
        }
    }

    private static String normalizeAccent(String v) {
        return v != null && v.trim().toUpperCase(Locale.ROOT).equals("UK") ? "UK" : "US";
    }

    private static String normalizeGender(String v) {
        return v != null && v.trim().toUpperCase(Locale.ROOT).equals("MALE") ? "MALE" : "FEMALE";
    }
}
