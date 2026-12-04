package com.ielts.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Opens (or reopens) a chatbot conversation. SUBMISSION needs the id of one of the learner's graded attempts. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationRequest {

    @NotBlank
    @Pattern(regexp = "GENERAL|SUBMISSION|PERSONALIZATION",
            message = "must be GENERAL, SUBMISSION or PERSONALIZATION")
    private String contextType;

    private UUID contextId;
}
