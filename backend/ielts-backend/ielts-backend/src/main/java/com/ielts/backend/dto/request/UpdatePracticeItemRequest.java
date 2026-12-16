package com.ielts.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Hide a practice item (DISMISSED) or bring it back (SUGGESTED). DONE is only set by a graded attempt. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePracticeItemRequest {

    @NotBlank
    @Pattern(regexp = "SUGGESTED|DISMISSED", message = "must be SUGGESTED or DISMISSED")
    private String status;
}
