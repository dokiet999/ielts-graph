package com.ielts.backend.service.flashcard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.dto.response.AiExtractFlashcardsResponse;
import com.ielts.backend.dto.response.AiExtractFlashcardsResponse.ExtractedFlashcardDraft;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import com.ielts.backend.exception.customException.WritingGradingException;
import com.ielts.backend.service.grading.PromptSanitizer;
import com.ielts.backend.service.llm.LlmClient;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Uses the configured {@link LlmClient} to extract IELTS vocabulary flashcards from lesson content
 * or a teacher-supplied topic/text. Returns editable drafts for teacher review before saving.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FlashcardAiExtractor {

    private static final int MAX_RETRIES = 1;
    private static final int MAX_SOURCE_CHARS = 6000;
    private static final Pattern CODE_BLOCK_PATTERN = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)\\s*```");

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    private String systemPrompt;
    private JsonSchema jsonSchema;

    @PostConstruct
    public void init() {
        loadSystemPrompt();
        loadJsonSchema();
    }

    private void loadSystemPrompt() {
        try {
            ClassPathResource resource = new ClassPathResource("ai/prompts/flashcard_extract_v1.system.txt");
            try (InputStream is = resource.getInputStream()) {
                this.systemPrompt = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            log.error("Could not load ai/prompts/flashcard_extract_v1.system.txt from classpath", e);
            throw new IllegalStateException("Failed to load flashcard extraction system prompt", e);
        }
    }

    private void loadJsonSchema() {
        try {
            ClassPathResource resource = new ClassPathResource("ai/schemas/flashcard_extract_v1.schema.json");
            try (InputStream is = resource.getInputStream()) {
                JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
                this.jsonSchema = factory.getSchema(is);
            }
        } catch (Exception e) {
            log.error("Could not load ai/schemas/flashcard_extract_v1.schema.json from classpath", e);
            throw new IllegalStateException("Failed to initialize flashcard extraction JSON Schema", e);
        }
    }

    public AiExtractFlashcardsResponse extract(
            String lessonTitle,
            String skillFocus,
            String topic,
            String sourceText,
            String targetBand,
            int cardCount,
            List<String> excludeTerms
    ) {
        String safeTopic = sanitizeAndTrim(topic, "topic", 300);
        String safeSource = sanitizeAndTrim(sourceText, "source_text", MAX_SOURCE_CHARS);
        if (safeTopic.isBlank() && safeSource.isBlank() && (lessonTitle == null || lessonTitle.isBlank())) {
            throw new BadRequestException("EMPTY_EXTRACTION_INPUT", "Cần có chủ đề hoặc nội dung bài học để AI trích xuất từ vựng");
        }

        String safeExclude = excludeTerms == null || excludeTerms.isEmpty()
                ? "(none)"
                : PromptSanitizer.neutralizeClosingTag(
                        excludeTerms.stream().limit(80).collect(Collectors.joining(", ")),
                        "exclude_terms");

        String userPrompt = """
                Target IELTS band: %s
                Skill focus: %s
                Lesson title: %s
                Requested number of flashcards: %d

                Topic:
                <topic>
                %s
                </topic>

                Exclude existing terms:
                <exclude_terms>
                %s
                </exclude_terms>

                Source content:
                <source_text>
                %s
                </source_text>
                """.formatted(
                targetBand != null && !targetBand.isBlank() ? targetBand.trim() : "6.5",
                skillFocus != null && !skillFocus.isBlank() ? skillFocus : "GENERAL",
                lessonTitle != null && !lessonTitle.isBlank() ? lessonTitle.trim() : "IELTS Lesson",
                Math.max(1, Math.min(25, cardCount)),
                safeTopic.isBlank() ? lessonTitle : safeTopic,
                safeExclude,
                safeSource.isBlank() ? "(no reading passage; generate based on topic and lesson title)" : safeSource
        );

        RuntimeException lastError = null;
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                if (attempt > 0) {
                    log.warn("Retrying AI flashcard extraction (attempt {})", attempt + 1);
                }
                String raw = llmClient.chat(systemPrompt, userPrompt);
                return parseAndValidate(raw, excludeTerms);
            } catch (LlmTimeoutException | LlmUnavailableException ex) {
                throw ex;
            } catch (WritingGradingException ex) {
                // GeminiLlmClient wraps empty/malformed envelope errors in WritingGradingException
                log.warn("AI flashcard extraction attempt {} failed: {}", attempt + 1, ex.getCode());
                lastError = new BadRequestException("AI_EXTRACTION_FAILED",
                        "AI không thể trích xuất danh sách từ vựng hợp lệ. Vui lòng thử lại.");
            } catch (BadRequestException ex) {
                log.warn("AI flashcard extraction attempt {} failed: {}", attempt + 1, ex.getMessage());
                lastError = ex;
            }
        }
        throw lastError != null ? lastError
                : new BadRequestException("AI_EXTRACTION_FAILED", "AI không thể trích xuất danh sách từ vựng hợp lệ.");
    }

    AiExtractFlashcardsResponse parseAndValidate(String rawResponse, List<String> excludeTerms) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new BadRequestException("AI_EXTRACTION_FAILED", "AI trả về kết quả trống");
        }
        String cleaned = extractJson(rawResponse);
        JsonNode root;
        try {
            root = objectMapper.readTree(cleaned);
        } catch (Exception e) {
            throw new BadRequestException("AI_EXTRACTION_FAILED", "AI trả về JSON không hợp lệ");
        }
        if (!root.isObject()) {
            throw new BadRequestException("AI_EXTRACTION_FAILED", "AI trả về dữ liệu không đúng định dạng đối tượng");
        }

        if (jsonSchema != null) {
            Set<ValidationMessage> errors = jsonSchema.validate(root);
            if (!errors.isEmpty()) {
                String msg = errors.stream().map(ValidationMessage::getMessage).collect(Collectors.joining("; "));
                log.warn("AI flashcard extraction schema error: {}", msg);
                throw new BadRequestException("AI_EXTRACTION_FAILED", "Kết quả AI không đúng cấu trúc schema");
            }
        }

        Set<String> seen = new HashSet<>();
        if (excludeTerms != null) {
            excludeTerms.stream()
                    .filter(t -> t != null && !t.isBlank())
                    .map(t -> t.trim().toLowerCase(Locale.ROOT))
                    .forEach(seen::add);
        }

        List<ExtractedFlashcardDraft> drafts = new ArrayList<>();
        for (JsonNode card : root.path("cards")) {
            String term = card.path("term").asText("").trim();
            String defVi = card.path("definitionVi").asText("").trim();
            if (term.isEmpty() || defVi.isEmpty()) {
                continue;
            }
            String norm = term.toLowerCase(Locale.ROOT);
            if (!seen.add(norm)) {
                continue;
            }
            drafts.add(ExtractedFlashcardDraft.builder()
                    .term(term)
                    .phonetic(blankToNull(card.path("phonetic").asText(null)))
                    .partOfSpeech(blankToNull(card.path("partOfSpeech").asText(null)))
                    .definitionVi(defVi)
                    .definitionEn(blankToNull(card.path("definitionEn").asText(null)))
                    .exampleSentence(blankToNull(card.path("exampleSentence").asText(null)))
                    .collocations(readStringList(card.path("collocations")))
                    .synonyms(readStringList(card.path("synonyms")))
                    .bandLevel(blankToNull(card.path("bandLevel").asText(null)))
                    .build());
        }

        if (drafts.isEmpty()) {
            throw new BadRequestException("AI_EXTRACTION_EMPTY", "AI không tìm thấy từ vựng mới phù hợp.");
        }

        String deckTitle = root.path("deckTitle").asText("AI Vocabulary Deck").trim();
        String topicTag = blankToNull(root.path("topicTag").asText(null));
        return AiExtractFlashcardsResponse.builder()
                .deckTitle(deckTitle.isEmpty() ? "AI Vocabulary Deck" : deckTitle)
                .topicTag(topicTag)
                .cards(drafts)
                .build();
    }

    private static List<String> readStringList(JsonNode node) {
        if (node == null || !node.isArray()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (JsonNode item : node) {
            String v = item.asText("").trim();
            if (!v.isEmpty()) {
                out.add(v);
            }
        }
        return out;
    }

    private static String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed) ? null : trimmed;
    }

    private static String sanitizeAndTrim(String value, String tag, int maxChars) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxChars) {
            trimmed = trimmed.substring(0, maxChars);
        }
        return PromptSanitizer.neutralizeClosingTag(trimmed, tag);
    }

    private static String extractJson(String text) {
        String trimmed = text.trim();
        Matcher matcher = CODE_BLOCK_PATTERN.matcher(trimmed);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return trimmed;
    }
}

