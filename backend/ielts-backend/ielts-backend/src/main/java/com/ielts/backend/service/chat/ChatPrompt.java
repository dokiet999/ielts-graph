package com.ielts.backend.service.chat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.entity.ChatMessage;
import com.ielts.backend.service.chat.ContextRetriever.CandidateResource;
import com.ielts.backend.service.chat.ContextRetriever.ChatContext;
import com.ielts.backend.service.chat.ContextRetriever.ContextChunk;
import com.ielts.backend.service.grading.PromptSanitizer;

import java.util.ArrayList;
import java.util.List;

/** The user prompt of {@code ai/prompts/chat_answer_v1.system.txt}, and the parsing of the JSON answer. */
public final class ChatPrompt {

    public static final String SYSTEM_PROMPT_PATH = "ai/prompts/chat_answer_v1.system.txt";
    public static final String PROMPT_VERSION = "chat-v1";
    private static final int MAX_HISTORY_CHARS = 600;

    private ChatPrompt() {
    }

    /** The model's answer, before it is checked against the context. */
    public record Answer(String intent, String answer, List<String> citations, List<String> suggestedResources) {}

    /**
     * Every text that comes from a learner (question, history, quotes in the learner data) has the closing tag of
     * its section neutralised, so it cannot close the section and add instructions.
     */
    public static String userPrompt(String contextType, List<ChatMessage> history, ChatContext context,
                                    String question, ObjectMapper objectMapper) {
        StringBuilder p = new StringBuilder();
        p.append("<conversation_context>").append(contextType).append("</conversation_context>\n\n");

        p.append("<history>\n");
        for (ChatMessage m : history) {
            String text = m.getContent() == null ? "" : m.getContent();
            if (text.length() > MAX_HISTORY_CHARS) {
                text = text.substring(0, MAX_HISTORY_CHARS) + "...";
            }
            p.append('[').append(m.getRole()).append("] ")
                    .append(PromptSanitizer.neutralizeClosingTag(text, "history")).append('\n');
        }
        p.append("</history>\n\n");

        String learnerJson;
        try {
            learnerJson = objectMapper.writeValueAsString(context.learnerData());
        } catch (JsonProcessingException e) {
            learnerJson = "{}";
        }
        p.append("<learner_data>")
                .append(PromptSanitizer.neutralizeClosingTag(learnerJson, "learner_data"))
                .append("</learner_data>\n\n");

        for (ContextChunk c : context.chunks()) {
            p.append("<context id=\"").append(attr(c.id())).append("\" source=\"").append(attr(c.sourceType()))
                    .append("\" title=\"").append(attr(c.title())).append("\">\n")
                    .append(PromptSanitizer.neutralizeClosingTag(c.text(), "context"))
                    .append("\n</context>\n");
        }
        if (context.chunks().isEmpty()) {
            p.append("<context id=\"none\" source=\"NONE\" title=\"\">No passage of the knowledge base matched "
                    + "this question.</context>\n");
        }
        p.append('\n');

        p.append("<practice_options>\n");
        for (CandidateResource r : context.resources().values()) {
            p.append(r.resourceId()).append(" | ")
                    .append(r.nameVi() != null ? r.nameVi() : r.nameEn()).append(" | ")
                    .append(r.kind() != null ? r.kind() : "").append(" | ")
                    .append(r.errorName() != null ? r.errorName() : "").append('\n');
        }
        p.append("</practice_options>\n\n");

        p.append("<question>").append(PromptSanitizer.neutralizeClosingTag(question, "question"))
                .append("</question>");
        return p.toString();
    }

    /** The JSON answer, or null when it is not the expected object. */
    public static Answer parse(String raw, ObjectMapper objectMapper) {
        if (raw == null) {
            return null;
        }
        String json = raw.strip();
        // Tolerate a fenced block
        if (json.startsWith("```")) {
            int start = json.indexOf('{');
            int end = json.lastIndexOf('}');
            json = start >= 0 && end > start ? json.substring(start, end + 1) : json;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            String answer = root.path("answer").asText("").strip();
            if (!root.isObject() || answer.isEmpty()) {
                return null;
            }
            String intent = root.path("intent").asText("");
            return new Answer(IntentRouter.ANSWER_INTENTS.contains(intent) ? intent : null, answer,
                    strings(root.path("citations")), strings(root.path("suggestedResources")));
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        if (array.isArray()) {
            array.forEach(v -> {
                if (v.isTextual() && !v.asText().isBlank() && !values.contains(v.asText().strip())) {
                    values.add(v.asText().strip());
                }
            });
        }
        return values;
    }

    private static String attr(String value) {
        return value == null ? "" : value.replace("\"", "'").replace("<", "(").replace(">", ")");
    }
}
