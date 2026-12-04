package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationResponse {

    private UUID id;
    /** GENERAL, SUBMISSION or PERSONALIZATION. */
    private String contextType;
    private UUID contextId;
    private String title;
    private List<ChatMessageResponse> messages;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
