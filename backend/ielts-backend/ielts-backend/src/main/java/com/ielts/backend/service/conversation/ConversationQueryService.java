package com.ielts.backend.service.conversation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ConversationConfig;
import com.ielts.backend.dto.request.ScenarioInputRequest;
import com.ielts.backend.dto.response.ConversationSessionDetailResponse;
import com.ielts.backend.dto.response.ScenarioDetailResponse;
import com.ielts.backend.dto.response.ScenarioSummaryResponse;
import com.ielts.backend.entity.ConversationSession;
import com.ielts.backend.entity.ConversationTurn;
import com.ielts.backend.entity.Scenario;
import com.ielts.backend.entity.ScenarioTask;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.DifficultyLevel;
import com.ielts.backend.enums.Role;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.repository.ConversationSessionRepository;
import com.ielts.backend.repository.ConversationTurnRepository;
import com.ielts.backend.repository.ScenarioRepository;
import com.ielts.backend.repository.ScenarioTaskRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.llm.LlmClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConversationQueryService {

    private final ScenarioRepository scenarioRepository;
    private final ScenarioTaskRepository scenarioTaskRepository;
    private final ConversationSessionRepository sessionRepository;
    private final ConversationTurnRepository turnRepository;
    private final UserRepository userRepository;
    private final ConversationAssessmentService assessmentService;
    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final ConversationConfig conversationConfig;

    public List<ScenarioSummaryResponse> listScenarios(String username, String topicFilter, String difficultyFilter) {
        List<Scenario> scenarios = scenarioRepository.findByIsActiveTrueOrderByOrderingAscCreatedAtAsc();
        List<ScenarioSummaryResponse> results = new ArrayList<>();
        for (Scenario s : scenarios) {
            if (topicFilter != null && !topicFilter.isBlank()
                    && !s.getTopic().equalsIgnoreCase(topicFilter.trim())) {
                continue;
            }
            if (difficultyFilter != null && !difficultyFilter.isBlank()
                    && !s.getDifficultyLevel().name().equalsIgnoreCase(difficultyFilter.trim())) {
                continue;
            }
            List<String> target = s.getTargetSubskills() != null ? s.getTargetSubskills() : List.of();
            int taskCount = scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(s.getId()).size();
            results.add(ScenarioSummaryResponse.builder()
                    .id(s.getId())
                    .title(s.getTitle())
                    .topic(s.getTopic())
                    .difficultyLevel(s.getDifficultyLevel().name())
                    .targetBand(s.getTargetBand())
                    .context(s.getContext())
                    .aiPersona(s.getAiPersona())
                    .userRole(s.getUserRole())
                    .defaultAccent(s.getDefaultAccent())
                    .defaultGender(s.getDefaultGender())
                    .targetSubskills(target)
                    .recommended(false)
                    .matchedWeakSubskills(List.of())
                    .taskCount(taskCount)
                    .build());
        }
        return results;
    }

    public ScenarioDetailResponse getScenarioDetail(UUID scenarioId) {
        Scenario s = scenarioRepository.findById(scenarioId)
                .filter(sc -> Boolean.TRUE.equals(sc.getIsActive()))
                .orElseThrow(() -> new ResourceNotFoundException("Scenario", scenarioId));
        return toScenarioDetail(s, scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(s.getId()));
    }

    public List<ConversationSessionDetailResponse> getMyHistory(String username) {
        Users user = requireUser(username);
        return sessionRepository.findByUserIdWithScenarioOrderByStartedAtDesc(user.getId()).stream()
                .map(s -> toSessionDetail(s, List.of(), List.of()))
                .toList();
    }

    public ConversationSessionDetailResponse getSessionDetail(UUID sessionId, String username) {
        Users user = requireUser(username);
        ConversationSession session = sessionRepository.findByIdWithUserAndScenario(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ConversationSession", sessionId));
        if (!session.getUser().getId().equals(user.getId()) && user.getRole() != Role.ADMIN) {
            // Object-level authorization per SRD NFR-11 (return 404 for unauthorized access)
            throw new ResourceNotFoundException("ConversationSession", sessionId);
        }
        List<ScenarioTask> tasks = session.getScenario() != null
                ? scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(session.getScenario().getId())
                : List.of();
        List<ConversationTurn> turns = turnRepository.findBySessionIdOrderByTurnIndexAsc(sessionId);
        return toSessionDetail(session, tasks, turns);
    }

    @Transactional
    public ConversationSessionDetailResponse finishSession(UUID sessionId, String username) {
        Users user = requireUser(username);
        ConversationSession session = sessionRepository.findByIdWithUserAndScenario(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ConversationSession", sessionId));
        if (!session.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("ConversationSession", sessionId);
        }
        ConversationSession finalized = assessmentService.finalizeAndAssess(sessionId);
        List<ScenarioTask> tasks = finalized.getScenario() != null
                ? scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(finalized.getScenario().getId())
                : List.of();
        List<ConversationTurn> turns = turnRepository.findBySessionIdOrderByTurnIndexAsc(sessionId);
        return toSessionDetail(finalized, tasks, turns);
    }

    public List<String> generateHints(UUID sessionId, String username) {
        Users user = requireUser(username);
        ConversationSession session = sessionRepository.findByIdWithUserAndScenario(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("ConversationSession", sessionId));
        if (!session.getUser().getId().equals(user.getId())) {
            throw new ResourceNotFoundException("ConversationSession", sessionId);
        }
        List<ScenarioTask> tasks = session.getScenario() != null
                ? scenarioTaskRepository.findByScenarioIdOrderByOrderingAsc(session.getScenario().getId())
                : List.of();
        Set<String> completed = Set.copyOf(session.getCompletedTaskIds());
        List<ScenarioTask> pending = tasks.stream()
                .filter(t -> !completed.contains(t.getId().toString()))
                .toList();

        if (!conversationConfig.getLlm().isFake()) {
            try {
                List<ConversationTurn> recent = turnRepository.findBySessionIdOrderByTurnIndexAsc(sessionId);
                String lastAiLine = recent.stream()
                        .filter(t -> "AI".equals(t.getSpeaker().name()))
                        .reduce((a, b) -> b)
                        .map(ConversationTurn::getTranscript)
                        .orElse("");
                String pendingDesc = pending.isEmpty() ? "Continue natural discussion on " + session.getTopic()
                        : pending.get(0).getDescription();
                String raw = llmClient.chat(
                        "Return ONLY a JSON object {\"hints\": [\"sentence 1\", \"sentence 2\"]} with 2 short natural English replies the learner can say next.",
                        "Last AI message: " + lastAiLine + "\nNext goal: " + pendingDesc
                );
                JsonNode root = objectMapper.readTree(raw.replaceAll("```(?:json)?|```", "").trim());
                List<String> hints = new ArrayList<>();
                for (JsonNode h : root.path("hints")) {
                    String txt = h.asText("").trim();
                    if (!txt.isEmpty()) {
                        hints.add(txt);
                    }
                }
                if (!hints.isEmpty()) {
                    return hints;
                }
            } catch (Exception ex) {
                log.debug("Hint LLM fallback ({})", ex.getMessage());
            }
        }

        List<String> fallback = new ArrayList<>();
        for (ScenarioTask t : pending) {
            if (t.getHintEn() != null && !t.getHintEn().isBlank()) {
                fallback.add(t.getHintEn());
            }
            if (fallback.size() >= 2) {
                break;
            }
        }
        if (fallback.isEmpty()) {
            fallback.add("Could you please elaborate a bit more on that?");
            fallback.add("In my opinion, that depends largely on the context and long-term impact.");
        }
        return fallback;
    }

    // ---------- Teacher Authoring ----------

    @Transactional
    public ScenarioDetailResponse createScenario(ScenarioInputRequest req, String username) {
        Users teacher = requireTeacherOrAdmin(username);
        Scenario scenario = scenarioRepository.saveAndFlush(Scenario.builder()
                .createdBy(teacher)
                .title(req.getTitle().trim())
                .topic(req.getTopic().trim())
                .difficultyLevel(req.getDifficultyLevel() != null ? req.getDifficultyLevel() : DifficultyLevel.INTERMEDIATE)
                .targetBand(req.getTargetBand() != null ? req.getTargetBand() : new BigDecimal("6.5"))
                .context(req.getContext().trim())
                .aiPersona(req.getAiPersona().trim())
                .aiOpeningLine(req.getAiOpeningLine().trim())
                .userRole(req.getUserRole().trim())
                .systemPrompt(req.getSystemPrompt().trim())
                .defaultAccent(normalizeAccent(req.getDefaultAccent()))
                .defaultGender(normalizeGender(req.getDefaultGender()))
                .targetSubskills(req.getTargetSubskills() != null ? req.getTargetSubskills() : new ArrayList<>())
                .suggestedVocab(req.getSuggestedVocab() != null ? req.getSuggestedVocab() : new ArrayList<>())
                .isActive(true)
                .ordering(0)
                .build());
        List<ScenarioTask> savedTasks = saveTasks(scenario, req.getTasks());
        return toScenarioDetail(scenario, savedTasks);
    }

    @Transactional
    public ScenarioDetailResponse updateScenario(UUID id, ScenarioInputRequest req, String username) {
        requireTeacherOrAdmin(username);
        Scenario scenario = scenarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scenario", id));
        scenario.setTitle(req.getTitle().trim());
        scenario.setTopic(req.getTopic().trim());
        if (req.getDifficultyLevel() != null) {
            scenario.setDifficultyLevel(req.getDifficultyLevel());
        }
        if (req.getTargetBand() != null) {
            scenario.setTargetBand(req.getTargetBand());
        }
        scenario.setContext(req.getContext().trim());
        scenario.setAiPersona(req.getAiPersona().trim());
        scenario.setAiOpeningLine(req.getAiOpeningLine().trim());
        scenario.setUserRole(req.getUserRole().trim());
        scenario.setSystemPrompt(req.getSystemPrompt().trim());
        scenario.setDefaultAccent(normalizeAccent(req.getDefaultAccent()));
        scenario.setDefaultGender(normalizeGender(req.getDefaultGender()));
        if (req.getTargetSubskills() != null) {
            scenario.setTargetSubskills(req.getTargetSubskills());
        }
        if (req.getSuggestedVocab() != null) {
            scenario.setSuggestedVocab(req.getSuggestedVocab());
        }
        scenarioRepository.saveAndFlush(scenario);
        scenarioTaskRepository.deleteByScenarioId(id);
        List<ScenarioTask> savedTasks = saveTasks(scenario, req.getTasks());
        return toScenarioDetail(scenario, savedTasks);
    }

    @Transactional
    public void deleteScenario(UUID id, String username) {
        requireTeacherOrAdmin(username);
        Scenario scenario = scenarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scenario", id));
        scenario.setIsActive(false);
        scenarioRepository.save(scenario);
    }

    private List<ScenarioTask> saveTasks(Scenario scenario, List<ScenarioInputRequest.TaskInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return List.of();
        }
        List<ScenarioTask> tasks = new ArrayList<>();
        int idx = 1;
        for (ScenarioInputRequest.TaskInput t : inputs) {
            tasks.add(scenarioTaskRepository.save(ScenarioTask.builder()
                    .scenario(scenario)
                    .description(t.getDescription().trim())
                    .hintEn(t.getHintEn() != null ? t.getHintEn().trim() : null)
                    .keywords(t.getKeywords() != null ? t.getKeywords() : new ArrayList<>())
                    .ordering(idx++)
                    .build()));
        }
        scenarioTaskRepository.flush();
        return tasks;
    }

    private static ScenarioDetailResponse toScenarioDetail(Scenario s, List<ScenarioTask> tasks) {
        return ScenarioDetailResponse.builder()
                .id(s.getId())
                .title(s.getTitle())
                .topic(s.getTopic())
                .difficultyLevel(s.getDifficultyLevel().name())
                .targetBand(s.getTargetBand())
                .context(s.getContext())
                .aiPersona(s.getAiPersona())
                .aiOpeningLine(s.getAiOpeningLine())
                .userRole(s.getUserRole())
                .systemPrompt(s.getSystemPrompt())
                .defaultAccent(s.getDefaultAccent())
                .defaultGender(s.getDefaultGender())
                .targetSubskills(s.getTargetSubskills() != null ? s.getTargetSubskills() : List.of())
                .suggestedVocab(s.getSuggestedVocab() != null ? s.getSuggestedVocab() : List.of())
                .tasks(tasks.stream().map(ConversationQueryService::toTaskItem).toList())
                .build();
    }

    public static ScenarioDetailResponse.TaskItem toTaskItem(ScenarioTask t) {
        return ScenarioDetailResponse.TaskItem.builder()
                .id(t.getId())
                .description(t.getDescription())
                .hintEn(t.getHintEn())
                .keywords(t.getKeywords() != null ? t.getKeywords() : List.of())
                .ordering(t.getOrdering())
                .build();
    }

    public static ConversationSessionDetailResponse toSessionDetail(
            ConversationSession s,
            List<ScenarioTask> tasks,
            List<ConversationTurn> turns
    ) {
        return ConversationSessionDetailResponse.builder()
                .id(s.getId())
                .mode(s.getMode().name())
                .scenarioId(s.getScenario() != null ? s.getScenario().getId() : null)
                .scenarioTitle(s.getScenario() != null ? s.getScenario().getTitle() : null)
                .topic(s.getTopic())
                .difficultyLevel(s.getDifficultyLevel())
                .voiceAccent(s.getVoiceAccent())
                .voiceGender(s.getVoiceGender())
                .status(s.getStatus().name())
                .completedTaskIds(s.getCompletedTaskIds() != null ? s.getCompletedTaskIds() : List.of())
                .injectedFlashcards(s.getInjectedFlashcards() != null ? s.getInjectedFlashcards() : List.of())
                .matchedFlashcardIds(s.getMatchedFlashcardIds() != null ? s.getMatchedFlashcardIds() : List.of())
                .overallBand(s.getOverallBand())
                .acousticSummary(s.getAcousticSummary())
                .structuredFeedback(s.getStructuredFeedback())
                .startedAt(s.getStartedAt())
                .endedAt(s.getEndedAt())
                .tasks(tasks.stream().map(ConversationQueryService::toTaskItem).toList())
                .turns(turns.stream().map(t -> ConversationSessionDetailResponse.TurnItem.builder()
                        .id(t.getId())
                        .turnIndex(t.getTurnIndex())
                        .speaker(t.getSpeaker().name())
                        .transcript(t.getTranscript())
                        .pronunciationScores(t.getPronunciationScores())
                        .acousticDetails(t.getAcousticDetails())
                        .grammarFeedback(t.getGrammarFeedback())
                        .firstAudioLatencyMs(t.getFirstAudioLatencyMs())
                        .createdAt(t.getCreatedAt())
                        .build()).toList())
                .build();
    }

    private Users requireUser(String username) {
        if (username == null) {
            throw new UnauthorizedException("Login required");
        }
        return userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
    }

    private Users requireTeacherOrAdmin(String username) {
        Users u = requireUser(username);
        if (u.getRole() != Role.TEACHER && u.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only teachers or admins can manage scenarios");
        }
        return u;
    }

    private static String normalizeAccent(String v) {
        return v != null && v.trim().toUpperCase(Locale.ROOT).equals("UK") ? "UK" : "US";
    }

    private static String normalizeGender(String v) {
        return v != null && v.trim().toUpperCase(Locale.ROOT).equals("MALE") ? "MALE" : "FEMALE";
    }
}
