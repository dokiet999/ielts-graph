package com.ielts.backend.service.llm;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Abstraction over LLM providers (Google Gemini, OpenAI, etc.).
 */
public interface LlmClient {

    record ChatMessage(String role, String text) {
    }

    /**
     * Send a user prompt to the LLM and return raw response text.
     *
     * @param prompt prompt text
     * @return raw response string
     */
    String chat(String prompt);

    /**
     * Send a system instruction and user prompt to the LLM and return raw response text.
     *
     * @param systemInstruction system instruction text
     * @param userPrompt user prompt text
     * @return raw response string
     */
    default String chat(String systemInstruction, String userPrompt) {
        if (systemInstruction == null || systemInstruction.isBlank()) {
            return chat(userPrompt);
        }
        return chat(systemInstruction + "\n\n" + userPrompt);
    }

    /**
     * Same, with another model than the configured one (a provider that has one model ignores it).
     */
    default String chat(String systemInstruction, String userPrompt, String model) {
        return chat(systemInstruction, userPrompt);
    }

    /**
     * Stream a conversational multi-turn response chunk by chunk. Supports barge-in cancellation via {@code cancelled}.
     */
    default String streamChat(
            String systemInstruction,
            List<ChatMessage> history,
            Consumer<String> onDelta,
            BooleanSupplier cancelled
    ) {
        StringBuilder sb = new StringBuilder();
        if (history != null) {
            for (ChatMessage msg : history) {
                sb.append(msg.role()).append(": ").append(msg.text()).append('\n');
            }
        }
        String reply = chat(systemInstruction, sb.toString());
        if (!cancelled.getAsBoolean() && reply != null && !reply.isBlank()) {
            onDelta.accept(reply);
        }
        return reply;
    }

    /**
     * Returns the name/id of the model used, e.g. "gemini-2.5-flash".
     */
    String getModelName();
}
