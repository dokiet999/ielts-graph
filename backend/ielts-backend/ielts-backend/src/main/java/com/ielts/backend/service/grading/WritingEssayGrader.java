package com.ielts.backend.service.grading;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ielts.backend.exception.customException.WritingGradingException;
import com.ielts.backend.service.llm.LlmClient;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class WritingEssayGrader {

    /**
     * v1.3: the essay can no longer close the {@code <essay>} tag (see {@link PromptSanitizer}).
     * v1.4: positive-first scoring, error tolerance and band profiles (less pull toward 5-6); new codes
     * ERR_OVERGENERALISE, ERR_INFORMAL_STYLE, ERR_VERB_FORM and ERR_WORD_ORDER.
     */
    public static final String PROMPT_VERSION = "writing-v1.5";
    /**
     * Task 1 has its own prompt. v1.1: Task Achievement judged on content only (overview, key features, data
     * accuracy with a tolerance for figures read by eye), same error tolerance as Task 2. The report is sanitized
     * the same way as a Task 2 essay.
     */
    public static final String TASK_1_PROMPT_VERSION = "writing-task1-v1.2";
    private static final int MAX_RETRIES = 1;
    private static final int TASK_2_MIN_WORDS = 250;
    private static final int TASK_1_MIN_WORDS = 150;
    private static final int MAX_IMPROVEMENTS = 5;
    private static final String UNDER_LENGTH_WARNING = "Bài viết chưa đạt độ dài tối thiểu 250 từ của IELTS Writing Task 2.";
    private static final String TASK_1_UNDER_LENGTH_WARNING =
            "Bài viết chưa đạt độ dài tối thiểu 150 từ của IELTS Writing Task 1.";

    private static final Pattern CODE_BLOCK_PATTERN = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)\\s*```");
    private static final List<String> TASK_2_CRITERIA = List.of("CRIT_W_TR", "CRIT_W_CC", "CRIT_W_LR", "CRIT_W_GRA");
    private static final List<String> TASK_1_CRITERIA = List.of("CRIT_W_TA", "CRIT_W_CC", "CRIT_W_LR", "CRIT_W_GRA");

    private static final Map<String, Set<String>> ALLOWED_ERRORS_BY_CRITERION = Map.of(
            "CRIT_W_TA", Set.of("ERR_NO_OVERVIEW", "ERR_MISSING_KEY_FEATURE", "ERR_DATA_INACCURATE", "ERR_OFF_TOPIC"),
            "CRIT_W_TR", Set.of("ERR_OFF_TOPIC", "ERR_PARTIAL_ANSWER", "ERR_UNCLEAR_POSITION", "ERR_UNDERDEVELOPED",
                    "ERR_OVERGENERALISE"),
            "CRIT_W_CC", Set.of("ERR_LINKER_MISUSE", "ERR_LINKER_OVERUSE", "ERR_NO_PARAGRAPH", "ERR_UNCLEAR_REFERENCE"),
            "CRIT_W_LR", Set.of("ERR_WORD_CHOICE", "ERR_COLLOCATION", "ERR_REPETITION", "ERR_SPELLING", "ERR_WORD_FORM",
                    "ERR_INFORMAL_STYLE"),
            "CRIT_W_GRA", Set.of("ERR_ARTICLE", "ERR_VERB_TENSE", "ERR_SVA", "ERR_NOUN_NUM", "ERR_PREP", "ERR_SENT_STRUCTURE", "ERR_PUNCT",
                    "ERR_VERB_FORM", "ERR_WORD_ORDER")
    );

    /**
     * Evidence of the whole-text criteria is dropped, except for the codes listed here. A manual check of graded
     * essays found that evidence for Task Response/Achievement and Coherence and Cohesion was right only about a third
     * of the time (a problem of a whole paragraph pinned on one sentence, correct linkers called wrong), while data
     * errors in Task 1 were mostly right. At band {@link #WHOLE_TEXT_EVIDENCE_ALL_CODES_MAX_BAND} or less the
     * problems are plain and the evidence was right in most cases, so it is all kept. The criterion comment still
     * explains the band.
     */
    static final int WHOLE_TEXT_EVIDENCE_ALL_CODES_MAX_BAND = 4;
    private static final Map<String, Set<String>> WHOLE_TEXT_EVIDENCE_KEPT = Map.of(
            "CRIT_W_TA", Set.of("ERR_DATA_INACCURATE"),
            "CRIT_W_TR", Set.of(),
            "CRIT_W_CC", Set.of()
    );

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    @Getter
    private String systemPrompt;
    @Getter
    private String task1SystemPrompt;
    private JsonSchema jsonSchema;

    @PostConstruct
    public void init() {
        loadSystemPrompt();
        loadJsonSchema();
    }

    private void loadSystemPrompt() {
        this.systemPrompt = readPrompt("ai/prompts/writing_v1.system.txt");
        this.task1SystemPrompt = readPrompt("ai/prompts/writing_task1_v1.system.txt");
    }

    private static String readPrompt(String path) {
        try {
            ClassPathResource resource = new ClassPathResource(path);
            try (InputStream is = resource.getInputStream()) {
                return new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            // No fallback prompt: grading with a stand-in prompt would silently give unreliable bands
            log.error("Could not load {} from classpath", path, e);
            throw new IllegalStateException("Failed to load the Writing system prompt " + path, e);
        }
    }

    /** True for a Task 1 QuestionType (QT_W1_*). */
    public static boolean isTask1(String task) {
        return task != null && task.startsWith("QT_W1_");
    }

    private static List<String> criteriaOf(String task) {
        return isTask1(task) ? TASK_1_CRITERIA : TASK_2_CRITERIA;
    }

    private void loadJsonSchema() {
        try {
            ClassPathResource resource = new ClassPathResource("ai/schema/writing_feedback.schema.json");
            try (InputStream is = resource.getInputStream()) {
                JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
                this.jsonSchema = factory.getSchema(is);
            }
        } catch (Exception e) {
            log.error("Could not load ai/schema/writing_feedback.schema.json from classpath", e);
            throw new IllegalStateException("Failed to initialize WritingFeedback JSON Schema", e);
        }
    }

    public WritingGradingResult grade(String questionPrompt, String essayText) {
        return grade("QT_W2_OPINION", questionPrompt, essayText, countWords(essayText));
    }

    public static int countWords(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }

    /**
     * Chấm bài Writing Task 1 hoặc Task 2 với tối đa 1 lần retry nếu lỗi parse/schema.
     * Task 1 (QT_W1_*) dùng prompt riêng và tiêu chí Task Achievement; câu hỏi đã kèm số liệu biểu đồ.
     * Không retry nếu LlmClient ném LlmTimeoutException hoặc LlmUnavailableException.
     */
    public WritingGradingResult grade(String expectedTask, String questionPrompt, String essayText, int wordCount) {
        String effectiveTask = isTask1(expectedTask) || (expectedTask != null && expectedTask.startsWith("QT_W2_"))
                ? expectedTask
                : "QT_W2_OPINION";
        if (!effectiveTask.equals(expectedTask)) {
            log.warn("Exercise has no valid Writing task type (content.task = {}), defaulting to {}", expectedTask, effectiveTask);
        }
        String userPrompt = buildUserPrompt(effectiveTask, questionPrompt, essayText, wordCount);
        String prompt = isTask1(effectiveTask) ? task1SystemPrompt : systemPrompt;

        WritingGradingException lastError = null;
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                if (attempt > 0) {
                    log.warn("Retrying LLM essay grading (attempt {})", attempt + 1);
                }
                long startNanos = System.nanoTime();
                String rawResponse = llmClient.chat(prompt, userPrompt);
                int latencyMs = (int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

                return parseValidateAndPostProcess(rawResponse, effectiveTask, essayText, wordCount, latencyMs);
            } catch (WritingGradingException ex) {
                log.warn("Grading attempt {} failed: {} - {}", attempt + 1, ex.getCode(), ex.getMessage());
                lastError = ex;
            }
        }

        throw lastError != null ? lastError : new WritingGradingException("LLM_INVALID_RESPONSE", "Essay grading failed");
    }

    /**
     * The essay is only escaped here, in the text sent to the LLM. Word count and the quote check of the
     * evidence still use the original essay, so a learner who really typed "</essay>" is not penalised.
     */
    String buildUserPrompt(String task, String questionPrompt, String essayText, int wordCount) {
        return """
                Task: %s
                Word count: %d

                Question:
                %s

                Essay:
                <essay>
                %s
                </essay>
                """.formatted(
                task,
                wordCount,
                questionPrompt != null ? questionPrompt
                        : isTask1(task) ? "Write an IELTS Task 1 report." : "Write an IELTS Task 2 Essay.",
                PromptSanitizer.neutralizeClosingTag(essayText, "essay")
        );
    }

    public WritingGradingResult parseAndValidate(String rawResponse, String essayText) {
        return parseValidateAndPostProcess(rawResponse, "QT_W2_OPINION", essayText, countWords(essayText), 0);
    }

    public WritingGradingResult parseValidateAndPostProcess(
            String rawResponse, String expectedTask, String essayText, int wordCount, int latencyMs) {

        if (rawResponse == null || rawResponse.isBlank()) {
            throw new WritingGradingException("EMPTY_RESPONSE", "LLM returned empty response");
        }

        String cleanedJson = extractJson(rawResponse);
        JsonNode parsedNode;
        try {
            parsedNode = objectMapper.readTree(cleanedJson);
        } catch (Exception e) {
            log.error("Failed to parse LLM response as JSON: {}", cleanedJson, e);
            throw new WritingGradingException("MALFORMED_JSON", "LLM response is not valid JSON: " + e.getMessage(), e);
        }

        if (!parsedNode.isObject()) {
            throw new WritingGradingException("MALFORMED_JSON", "Root JSON node must be an object");
        }
        ObjectNode rootNode = (ObjectNode) parsedNode;

        // 1. Ghi đè task từ đề bài trước khi validate (phòng trường hợp LLM điền sai mã task)
        if (expectedTask != null && !expectedTask.isBlank()) {
            rootNode.put("task", expectedTask);
        }

        // 1a. Keys the LLM added on its own inside a criterion or an evidence item are dropped, not fatal
        int extraKeys = FeedbackKeyFilter.dropUnknownKeys(rootNode);
        if (extraKeys > 0) {
            log.warn("Removed {} key(s) the Writing feedback schema does not allow", extraKeys);
        }

        // 1b. overall_band and out_of_calibration_range are derived from the 4 criterion bands, so set them
        //     before validating: a wrong or missing value from the LLM must not fail the whole grading
        List<String> criteriaKeys = criteriaOf(rootNode.path("task").asText(expectedTask));
        applyDerivedBands(rootNode, criteriaKeys);

        // 2. Validate JSON Schema Draft 2020-12
        validateAgainstSchema(rootNode);

        // 3. Duyệt 4 tiêu chí để lọc evidence (quote & error_type) và tính tổng band
        ObjectNode criteriaObject = (ObjectNode) rootNode.path("criteria");
        BigDecimal bandSum = BigDecimal.ZERO;
        String normalizedEssay = normalizeForComparison(essayText);

        for (String critKey : criteriaKeys) {
            JsonNode critNode = criteriaObject.path(critKey);
            if (!critNode.isObject()) {
                throw new WritingGradingException("MISSING_CRITERION", "Missing required criterion: " + critKey);
            }

            int bandInt = critNode.path("band").asInt();
            bandSum = bandSum.add(BigDecimal.valueOf(bandInt));

            // Lọc mảng evidence
            JsonNode evidenceNode = critNode.path("evidence");
            if (evidenceNode.isArray()) {
                ArrayNode evidenceArray = (ArrayNode) evidenceNode;
                Set<String> allowedErrors = ALLOWED_ERRORS_BY_CRITERION.getOrDefault(critKey, Set.of());

                Iterator<JsonNode> it = evidenceArray.elements();
                while (it.hasNext()) {
                    JsonNode ev = it.next();
                    String quote = ev.path("quote").asText("");
                    String errorType = ev.path("error_type").asText("");

                    // 3a. Kiểm tra error_type có thuộc đúng tiêu chí không
                    if (!allowedErrors.contains(errorType)) {
                        log.warn("Removing evidence in {} due to mismatched error_type '{}'", critKey, errorType);
                        it.remove();
                        continue;
                    }
                    Set<String> kept = WHOLE_TEXT_EVIDENCE_KEPT.get(critKey);
                    if (kept != null && !kept.contains(errorType) && bandInt > WHOLE_TEXT_EVIDENCE_ALL_CODES_MAX_BAND) {
                        it.remove();
                        continue;
                    }

                    // 3b. Kiểm tra quote có thực sự nằm trong bài viết không (nếu không thì xóa, KHÔNG throw exception)
                    if (!isQuoteInEssay(quote, normalizedEssay)) {
                        log.warn("Removing hallucinated quote in {}: '{}'", critKey, quote);
                        it.remove();
                    }
                }
            }
        }

        // 4. Tính lại overall_band theo chuẩn IELTS: trung bình 4 tiêu chí làm tròn tới 0.5 gần nhất
        BigDecimal computedOverallBand = overallBandFromSum(bandSum);
        boolean outOfCalibration = isOutOfCalibration(computedOverallBand);

        rootNode.put("overall_band", computedOverallBand.doubleValue());
        rootNode.put("out_of_calibration_range", outOfCalibration);

        // 5. Nếu bài viết ngắn hơn yêu cầu (Task 2: 250 từ, Task 1: 150 từ), chèn cảnh báo vào đầu improvements
        boolean task1 = criteriaKeys == TASK_1_CRITERIA;
        int minWords = task1 ? TASK_1_MIN_WORDS : TASK_2_MIN_WORDS;
        if (wordCount > 0 && wordCount < minWords && rootNode.path("improvements").isArray()) {
            ArrayNode improvementsArray = (ArrayNode) rootNode.path("improvements");
            boolean alreadyWarned = false;
            for (JsonNode imp : improvementsArray) {
                if (imp.asText().contains(String.valueOf(minWords))) {
                    alreadyWarned = true;
                    break;
                }
            }
            if (!alreadyWarned) {
                improvementsArray.insert(0, task1 ? TASK_1_UNDER_LENGTH_WARNING : UNDER_LENGTH_WARNING);
                while (improvementsArray.size() > MAX_IMPROVEMENTS) {
                    improvementsArray.remove(improvementsArray.size() - 1);
                }
            }
        }

        // 6. Validate lại lần cuối để chắc chắn dữ liệu sau hậu xử lý chuẩn 100% với Schema
        validateAgainstSchema(rootNode);

        Map<String, Object> feedbackMap = objectMapper.convertValue(
                rootNode, new TypeReference<Map<String, Object>>() {});

        List<WritingGradingResult.CriterionResult> criteriaResults = new java.util.ArrayList<>();
        for (String critKey : criteriaKeys) {
            JsonNode critNode = criteriaObject.path(critKey);
            if (critNode.isObject()) {
                double bVal = critNode.path("band").asDouble();
                String comment = critNode.path("comment").asText(critNode.path("feedback").asText(""));
                List<WritingGradingResult.EvidenceResult> evidenceList = new java.util.ArrayList<>();
                JsonNode evArray = critNode.path("evidence");
                if (evArray.isArray()) {
                    for (JsonNode ev : evArray) {
                        evidenceList.add(WritingGradingResult.EvidenceResult.builder()
                                .quote(ev.path("quote").asText(""))
                                .comment(ev.path("comment").asText(ev.path("suggestion").asText("")))
                                .errorType(ev.path("error_type").asText(""))
                                .build());
                    }
                }
                criteriaResults.add(WritingGradingResult.CriterionResult.builder()
                        .criterionId(critKey)
                        .band(BigDecimal.valueOf(bVal))
                        .feedback(comment)
                        .evidence(evidenceList)
                        .build());
            }
        }

        List<String> improvementsList = new java.util.ArrayList<>();
        JsonNode impNode = rootNode.path("improvements");
        if (impNode.isArray()) {
            for (JsonNode imp : impNode) {
                improvementsList.add(imp.asText());
            }
        }

        String summary = rootNode.path("summary").asText("");
        String taskType = rootNode.path("task").asText(expectedTask != null ? expectedTask : "QT_W2_OPINION");

        return WritingGradingResult.builder()
                .taskType(taskType)
                .overallBand(computedOverallBand)
                .outOfCalibrationRange(outOfCalibration)
                .criteria(criteriaResults)
                .summary(summary)
                .improvements(improvementsList)
                .feedbackMap(feedbackMap)
                .rawJson(rootNode)
                .latencyMs(latencyMs)
                .promptVersion(task1 ? TASK_1_PROMPT_VERSION : PROMPT_VERSION)
                .build();
    }

    /** Mean of the 4 criterion bands rounded to the nearest 0.5 (6.25 -> 6.5, 6.75 -> 7.0). */
    private static BigDecimal overallBandFromSum(BigDecimal bandSum) {
        BigDecimal mean = bandSum.divide(BigDecimal.valueOf(4), 4, RoundingMode.HALF_UP);
        return mean.multiply(BigDecimal.valueOf(2))
                .setScale(0, RoundingMode.HALF_UP)
                .divide(BigDecimal.valueOf(2), 1, RoundingMode.HALF_UP);
    }

    /** The calibrated range is band 4-8 (ontology v0, section 2.1). */
    private static boolean isOutOfCalibration(BigDecimal overallBand) {
        return overallBand.compareTo(BigDecimal.valueOf(4.0)) < 0
                || overallBand.compareTo(BigDecimal.valueOf(8.0)) > 0;
    }

    /**
     * Sets overall_band and out_of_calibration_range from the criterion bands. Does nothing when a band is
     * missing or not an integer, so the schema validation still reports that problem.
     */
    private void applyDerivedBands(ObjectNode rootNode, List<String> criteriaKeys) {
        JsonNode criteria = rootNode.path("criteria");
        BigDecimal bandSum = BigDecimal.ZERO;
        for (String critKey : criteriaKeys) {
            JsonNode band = criteria.path(critKey).path("band");
            if (!band.isIntegralNumber()) {
                return;
            }
            bandSum = bandSum.add(BigDecimal.valueOf(band.asInt()));
        }
        BigDecimal overallBand = overallBandFromSum(bandSum);
        rootNode.put("overall_band", overallBand.doubleValue());
        rootNode.put("out_of_calibration_range", isOutOfCalibration(overallBand));
    }

    private void validateAgainstSchema(JsonNode rootNode) {
        if (jsonSchema != null) {
            Set<ValidationMessage> validationMessages = jsonSchema.validate(rootNode);
            if (!validationMessages.isEmpty()) {
                String errors = validationMessages.stream()
                        .map(ValidationMessage::getMessage)
                        .collect(Collectors.joining("; "));
                log.warn("Schema validation failed: {}", errors);
                throw new WritingGradingException("SCHEMA_VALIDATION_ERROR", "Feedback violates schema: " + errors);
            }
        }
    }

    private boolean isQuoteInEssay(String quote, String normalizedEssay) {
        if (quote == null || quote.isBlank()) {
            return false;
        }
        String normQuote = normalizeForComparison(quote);
        return !normQuote.isBlank() && normalizedEssay.contains(normQuote);
    }

    private String normalizeForComparison(String text) {
        if (text == null) return "";
        return text
                .replace('’', '\'')
                .replace('‘', '\'')
                .replace('“', '"')
                .replace('”', '"')
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase();
    }

    private String extractJson(String text) {
        String trimmed = text.trim();
        Matcher matcher = CODE_BLOCK_PATTERN.matcher(trimmed);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return trimmed;
    }
}