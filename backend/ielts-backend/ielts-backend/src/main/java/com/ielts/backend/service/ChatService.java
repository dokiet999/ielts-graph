package com.ielts.backend.service;

import com.ielts.backend.dto.request.ChatConversationRequest;
import com.ielts.backend.dto.response.ChatConversationResponse;
import com.ielts.backend.dto.response.SendChatMessageResponse;

import java.util.UUID;

/** Chatbot of the learner (GraphRAG over the IELTS Knowledge Graph). */
public interface ChatService {

    /**
     * The conversation of a context, with its messages: the one about this graded attempt, or the learner's latest
     * GENERAL / PERSONALIZATION conversation of the last day; a new one otherwise.
     */
    ChatConversationResponse openConversation(String username, ChatConversationRequest request);

    ChatConversationResponse getConversation(String username, UUID conversationId);

    /** Stores the question, answers it from the learner data and the knowledge base, and stores the answer. */
    SendChatMessageResponse send(String username, UUID conversationId, String text);
}
