package com.ielts.backend.dto.request;

import com.ielts.backend.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

/** UC01: self registration of a learner or a teacher (admins are seeded, never registered). */
@Data
@NoArgsConstructor
public class RegisterRequest {

    /** 3-50 characters: lowercase letters, digits, '_' or '.' (case is ignored). */
    @NotBlank
    @Size(max = 50)
    private String username;

    @NotBlank
    @Size(min = 8, max = 72)
    private String password;

    @NotBlank
    @Size(max = 255)
    private String fullName;

    /** Required contact address; login is still by username only. */
    @NotBlank
    @Email
    @Size(max = 255)
    private String email;

    /** STUDENT or TEACHER. A teacher account stays PENDING until an admin approves it (FR-1.02). */
    @NotNull
    private Role role;
}
