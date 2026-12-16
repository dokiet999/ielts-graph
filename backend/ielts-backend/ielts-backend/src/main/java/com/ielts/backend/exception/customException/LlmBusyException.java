package com.ielts.backend.exception.customException;

/**
 * The LLM refused for now: rate limit (429) or overload (503, "model is experiencing high demand"). Worth trying
 * again a bit later or with another model. Still a {@link LlmUnavailableException}, so it maps to HTTP 503.
 */
public class LlmBusyException extends LlmUnavailableException {

    public LlmBusyException(String message) {
        super(message);
    }

    public LlmBusyException(String message, Throwable cause) {
        super(message, cause);
    }
}
