package com.ielts.backend.exception.customException;

import lombok.Getter;

@Getter
public class ResourceNotFoundException extends RuntimeException {

    private final String code;

    public ResourceNotFoundException(String resource, Object id) {
        super(resource + " not found: " + id);
        this.code = "NOT_FOUND";
    }

    private ResourceNotFoundException(String code, String message, boolean custom) {
        super(message);
        this.code = code;
    }

    public static ResourceNotFoundException withCode(String code, String message) {
        return new ResourceNotFoundException(code, message, true);
    }
}
