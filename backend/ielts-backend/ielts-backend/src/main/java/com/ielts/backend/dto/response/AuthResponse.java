package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result of a login, a registration or a password change. {@code accessToken} is null for a teacher
 * who just registered: the account waits for admin approval and cannot log in yet.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    private String accessToken;

    /** Always "Bearer" when a token is present. */
    private String tokenType;

    /** Seconds until the token expires. */
    private Long expiresIn;

    private UserResponse user;
}
