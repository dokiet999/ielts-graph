package com.ielts.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A suggestion of the personalization page that the learner saves to "My practice". The name, kind and exercise
 * are read from the Knowledge Graph, not taken from the request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavePracticeItemRequest {

    @NotBlank
    @Size(max = 64)
    private String resourceId;

    @NotBlank
    @Pattern(regexp = "SKILL_W|SKILL_S", message = "must be SKILL_W or SKILL_S")
    private String skill;

    @NotBlank
    @Pattern(regexp = "REPAIR|BAND_UP|TOPIC", message = "must be REPAIR, BAND_UP or TOPIC")
    private String mode;

    /** REPAIR: the error of the weakness; kept only when the Resource FIXES it. */
    @Size(max = 64)
    private String errorType;

    /** The reason shown on the personalization page ("Vì sao"), shown again in the tab. */
    @Size(max = 500)
    private String reasonVi;
}
