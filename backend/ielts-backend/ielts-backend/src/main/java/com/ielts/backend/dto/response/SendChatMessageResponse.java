package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The stored question and the answer. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendChatMessageResponse {

    private ChatMessageResponse userMessage;
    private ChatMessageResponse assistantMessage;
}
