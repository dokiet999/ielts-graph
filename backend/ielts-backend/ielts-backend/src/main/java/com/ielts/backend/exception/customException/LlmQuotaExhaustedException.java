package com.ielts.backend.exception.customException;

/**
 * Thrown when all configured LLM API keys have exhausted their quota or are invalid/unauthorized.
 * Extends {@link LlmUnavailableException} so HTTP callers map it to 503 while async workers can fail fast
 * and alert admins.
 */
public class LlmQuotaExhaustedException extends LlmUnavailableException {

    public static final String QUOTA_EXHAUSTED = "LLM_QUOTA_EXHAUSTED";
    public static final String API_KEY_INVALID = "LLM_API_KEY_INVALID";

    private final String code;

    public LlmQuotaExhaustedException(String code, String message) {
        super(message);
        this.code = code != null && !code.isBlank() ? code : QUOTA_EXHAUSTED;
    }

    public LlmQuotaExhaustedException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code != null && !code.isBlank() ? code : QUOTA_EXHAUSTED;
    }

    public String getCode() {
        return code;
    }
}
