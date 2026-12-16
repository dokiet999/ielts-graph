package com.ielts.backend.exception.customException;

import com.ielts.backend.exception.GlobalExceptionHandler;
import lombok.Getter;

/** Mapped to HTTP 429 with a Retry-After header by {@link GlobalExceptionHandler}. */
@Getter
public class TooManyRequestsException extends RuntimeException {

    private final String code;
    private final long retryAfterSeconds;

    public TooManyRequestsException(String code, String message, long retryAfterSeconds) {
        super(message);
        this.code = code;
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
