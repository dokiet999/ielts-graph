package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.request.ChatConversationRequest;
import com.ielts.backend.dto.request.ChatMessageRequest;
import com.ielts.backend.dto.response.ChatConversationResponse;
import com.ielts.backend.dto.response.SendChatMessageResponse;
import com.ielts.backend.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Tag(name = "Chatbot", description = "IELTS practice assistant: answers from the learner data and the Knowledge Graph")
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/conversations")
    @Operation(summary = "Open the conversation of a context (a graded attempt, the personalization page or general)")
    public BaseResponse<ChatConversationResponse> open(@AuthenticationPrincipal UserDetails principal,
                                                       @Valid @RequestBody ChatConversationRequest request) {
        return BaseResponse.ofSuccess(chatService.openConversation(principal.getUsername(), request));
    }

    @GetMapping("/conversations/{id}")
    @Operation(summary = "A conversation of the current learner with its messages")
    public BaseResponse<ChatConversationResponse> get(@AuthenticationPrincipal UserDetails principal,
                                                      @PathVariable UUID id) {
        return BaseResponse.ofSuccess(chatService.getConversation(principal.getUsername(), id));
    }

    @PostMapping("/conversations/{id}/messages")
    @Operation(summary = "Ask the assistant: the answer cites its sources and suggests practice")
    public BaseResponse<SendChatMessageResponse> send(@AuthenticationPrincipal UserDetails principal,
                                                      @PathVariable UUID id,
                                                      @Valid @RequestBody ChatMessageRequest request) {
        return BaseResponse.ofSuccess(chatService.send(principal.getUsername(), id, request.getText()));
    }
}
