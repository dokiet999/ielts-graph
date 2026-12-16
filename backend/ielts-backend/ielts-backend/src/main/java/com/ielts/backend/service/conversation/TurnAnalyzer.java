package com.ielts.backend.service.conversation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ConversationConfig;
import com.ielts.backend.entity.ScenarioTask;
import com.ielts.backend.enums.FlashcardRating;
import com.ielts.backend.service.FlashcardService;
import com.ielts.backend.service.grading.PromptSanitizer;
import com.ielts.backend.service.llm.LlmClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes a completed user turn asynchronously for:
 * 1) SM-2 injected flashcard usage (auto-recording GOOD review),
 * 2) Scenario task completion (FR-S-04),
 * 3) Inline grammar/lexical corrections mapped to KG ErrorType IDs (FR-C-05).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TurnAnalyzer {

    private static final Pattern CODE_FENCE = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)\\s*```");
    private static final Set<String> VALID_GRAMMAR_ERROR_TYPES = Set.of(
            "ERR_ARTICLE", "ERR_VERB_TENSE", "ERR_SVA", "ERR_NOUN_NUM", "ERR_PREP",
            "ERR_COMPLEX_SENTENCE", "ERR_SENT_STRUCTURE", "ERR_WORD_CHOICE",
            "ERR_COLLOCATION", "ERR_LINKER_MISUSE", "ERR_SHORT_ANSWER"
    );

    private static final String SYSTEM_PROMPT = """
            You are an English speaking tutor analyzing ONE learner utterance in a conversation.
            Return ONLY valid JSON with this exact shape:
            {
              "completedTaskIds": ["uuid-string-if-satisfied"],
              "corrections": [
                {
                  "original": "phrase with mistake",
                  "corrected": "natural corrected phrase",
                  "errorType": "ERR_VERB_TENSE | ERR_ARTICLE | ERR_SVA | ERR_PREP | ERR_WORD_CHOICE | ERR_COLLOCATION | ERR_SENT_STRUCTURE | ERR_NOUN_NUM",
                  "explanationVi": "Giải thích ngắn gọn bằng tiếng Việt (<= 20 từ)"
                }
              ],
              "vocabularySuggestions": [
                {
                  "term": "idiomatic word or collocation to upgrade the sentence",
                  "definitionVi": "nghĩa tiếng Việt ngắn gọn",
                  "exampleSentence": "Natural example sentence."
                }
              ]
            }
            Rules:
            - Only mark a pending task ID as completed if the learner's utterance genuinely fulfills that task.
            - Keep corrections empty [] if the utterance is already grammatical and natural.
            - Suggest at most 2 useful IELTS/conversational vocabulary items.
            """;

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final ConversationConfig config;
    private final FlashcardService flashcardService;

    public record TurnAnalysisResult(
            List<String> newlyCompletedTaskIds,
            List<String> newlyMatchedFlashcardIds,
            List<Map<String, Object>> corrections,
            List<Map<String, Object>> vocabularySuggestions
    ) {
        public Map<String, Object> toGrammarFeedbackMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("corrections", corrections);
            map.put("vocabularySuggestions", vocabularySuggestions);
            return map;
        }
    }

    public TurnAnalysisResult analyze(
            String username,
            String userUtterance,
            List<ScenarioTask> pendingTasks,
            List<Map<String, Object>> injectedFlashcards,
            Set<String> alreadyMatchedFlashcardIds
    ) {
        String text = userUtterance == null ? "" : userUtterance.trim();
        if (text.isEmpty()) {
            return new TurnAnalysisResult(List.of(), List.of(), List.of(), List.of());
        }

        // 1. Check SM-2 due flashcard usage -> auto-review GOOD
        List<String> matchedCards = matchAndReviewDueFlashcards(
                username, text, injectedFlashcards, alreadyMatchedFlashcardIds
        );

        // 2. Evaluate pending F2 tasks + grammar corrections via LLM (with deterministic keyword fallback)
        Set<String> pendingIds = new LinkedHashSet<>();
        for (ScenarioTask task : pendingTasks) {
            pendingIds.add(task.getId().toString());
        }

        if (!config.getLlm().isFake()) {
            try {
                TurnAnalysisResult llmResult = callLlmAnalyzer(text, pendingTasks, pendingIds, matchedCards);
                if (llmResult != null) {
                    return llmResult;
                }
            } catch (Exception ex) {
                log.debug("TurnAnalyzer LLM skipped/failed ({}); using deterministic task matcher", ex.getMessage());
            }
        }

        List<String> keywordMatchedTasks = matchTasksByKeywords(text, pendingTasks);
        return new TurnAnalysisResult(keywordMatchedTasks, matchedCards, List.of(), List.of());
    }

    private List<String> matchAndReviewDueFlashcards(
            String username,
            String text,
            List<Map<String, Object>> injectedFlashcards,
            Set<String> alreadyMatched
    ) {
        if (injectedFlashcards == null || injectedFlashcards.isEmpty()) {
            return List.of();
        }
        String lower = text.toLowerCase(Locale.ROOT);
        List<String> newlyMatched = new ArrayList<>();
        for (Map<String, Object> card : injectedFlashcards) {
            Object idObj = card.get("cardId");
            Object termObj = card.get("term");
            if (idObj == null || termObj == null) {
                continue;
            }
            String cardId = idObj.toString();
            if (alreadyMatched != null && alreadyMatched.contains(cardId)) {
                continue;
            }
            String term = termObj.toString().trim().toLowerCase(Locale.ROOT);
            if (term.isEmpty()) {
                continue;
            }
            Pattern wordPattern = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(term) + "(?:s|es|ed|ing)?(?![a-z0-9])");
            if (wordPattern.matcher(lower).find()) {
                newlyMatched.add(cardId);
                try {
                    flashcardService.reviewCard(UUID.fromString(cardId), FlashcardRating.GOOD, username);
                } catch (Exception ex) {
                    log.debug("Could not record SM-2 review for card {}: {}", cardId, ex.getMessage());
                }
            }
        }
        return newlyMatched;
    }

    private TurnAnalysisResult callLlmAnalyzer(
            String text,
            List<ScenarioTask> pendingTasks,
            Set<String> pendingIds,
            List<String> matchedCards
    ) throws Exception {
        StringBuilder tasksPrompt = new StringBuilder();
        if (pendingTasks.isEmpty()) {
            tasksPrompt.append("(none — Free Talk mode)");
        } else {
            for (ScenarioTask task : pendingTasks) {
                tasksPrompt.append("- id=").append(task.getId())
                        .append(" | description=").append(task.getDescription())
                        .append('\n');
            }
        }

        String safeUtterance = PromptSanitizer.neutralizeClosingTag(text, "utterance");
        String userPrompt = """
                Pending tasks:
                %s

                Learner utterance:
                <utterance>
                %s
                </utterance>
                """.formatted(tasksPrompt.toString(), safeUtterance);

        String raw = llmClient.chat(SYSTEM_PROMPT, userPrompt);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String json = raw.trim();
        Matcher m = CODE_FENCE.matcher(json);
        if (m.find()) {
            json = m.group(1).trim();
        }
        JsonNode root = objectMapper.readTree(json);
        if (!root.isObject()) {
            return null;
        }

        Set<String> completed = new LinkedHashSet<>();
        for (JsonNode node : root.path("completedTaskIds")) {
            String id = node.asText("").trim();
            if (pendingIds.contains(id)) {
                completed.add(id);
            }
        }
        // Also allow keyword matches so obvious task completions are never missed
        completed.addAll(matchTasksByKeywords(text, pendingTasks));

        List<Map<String, Object>> corrections = new ArrayList<>();
        for (JsonNode c : root.path("corrections")) {
            String original = c.path("original").asText("").trim();
            String corrected = c.path("corrected").asText("").trim();
            String errType = c.path("errorType").asText("ERR_WORD_CHOICE").trim();
            if ("ERR_COMPLEX_SENTENCE".equals(errType)) {
                errType = "ERR_SENT_STRUCTURE";
            }
            if (!VALID_GRAMMAR_ERROR_TYPES.contains(errType)) {
                errType = "ERR_WORD_CHOICE";
            }
            String explanationVi = c.path("explanationVi").asText("").trim();
            if (!original.isEmpty() && !corrected.isEmpty() && !original.equalsIgnoreCase(corrected)) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("original", original);
                item.put("corrected", corrected);
                item.put("errorType", errType);
                item.put("explanationVi", explanationVi);
                corrections.add(item);
            }
        }

        List<Map<String, Object>> suggestions = new ArrayList<>();
        for (JsonNode s : root.path("vocabularySuggestions")) {
            String term = s.path("term").asText("").trim();
            String defVi = s.path("definitionVi").asText("").trim();
            String ex = s.path("exampleSentence").asText("").trim();
            if (!term.isEmpty() && !defVi.isEmpty()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("term", term);
                item.put("definitionVi", defVi);
                item.put("exampleSentence", ex);
                suggestions.add(item);
            }
        }

        return new TurnAnalysisResult(new ArrayList<>(completed), matchedCards, corrections, suggestions);
    }

    static List<String> matchTasksByKeywords(String utterance, List<ScenarioTask> pendingTasks) {
        if (utterance == null || utterance.isBlank() || pendingTasks == null || pendingTasks.isEmpty()) {
            return List.of();
        }
        String lower = utterance.toLowerCase(Locale.ROOT);
        List<String> matched = new ArrayList<>();
        for (ScenarioTask task : pendingTasks) {
            List<String> keywords = task.getKeywords();
            if (keywords == null || keywords.isEmpty()) {
                continue;
            }
            boolean hit = keywords.stream()
                    .filter(k -> k != null && !k.isBlank())
                    .map(k -> k.trim().toLowerCase(Locale.ROOT))
                    .anyMatch(lower::contains);
            if (hit) {
                matched.add(task.getId().toString());
            }
        }
        return matched;
    }
}
