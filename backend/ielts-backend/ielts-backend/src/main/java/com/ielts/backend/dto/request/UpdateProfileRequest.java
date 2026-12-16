package com.ielts.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** UC03: the signed-in user edits their own profile. A null optional field clears it. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {

    @NotBlank
    @Size(min = 2, max = 255)
    private String fullName;

    @Size(max = 20)
    @Pattern(regexp = "^\\+?\\d[\\d ]{7,18}$")
    private String phone;

    /** Shown as an image source, so only a web address (never a javascript: or data: URL). */
    @Size(max = 512)
    @Pattern(regexp = "^https?://\\S+$")
    private String avatarUrl;

    @Size(max = 500)
    private String bio;
}
