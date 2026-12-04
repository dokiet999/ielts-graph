package com.ielts.backend.security;

import com.ielts.backend.exception.customException.BadRequestException;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Rules shared by registration and password change. */
public final class PasswordPolicy {

    public static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-z0-9_.]{3,50}$");

    /** BCrypt only reads the first 72 bytes, and Spring Security rejects longer input. */
    private static final int MAX_BYTES = 72;
    private static final int MIN_LENGTH = 8;
    private static final Pattern HAS_LETTER = Pattern.compile("\\p{L}");
    private static final Pattern HAS_DIGIT = Pattern.compile("\\d");

    private PasswordPolicy() {
    }

    public static void checkUsername(String normalizedUsername) {
        if (normalizedUsername == null || !USERNAME_PATTERN.matcher(normalizedUsername).matches()) {
            throw new BadRequestException("INVALID_USERNAME",
                    "Username must be 3-50 characters using lowercase letters, digits, '_' or '.'");
        }
    }

    public static void checkPassword(String password) {
        if (password == null
                || password.length() < MIN_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES
                || !HAS_LETTER.matcher(password).find()
                || !HAS_DIGIT.matcher(password).find()) {
            throw new BadRequestException("INVALID_PASSWORD",
                    "Password must be 8-72 characters and contain at least one letter and one digit");
        }
    }
}
