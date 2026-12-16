package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.config.ConversationConfig;
import com.ielts.backend.dto.response.ConversationSessionDetailResponse;
import com.ielts.backend.dto.response.ScenarioDetailResponse;
import com.ielts.backend.dto.response.ScenarioSummaryResponse;
import com.ielts.backend.dto.response.WsTicketResponse;
import com.ielts.backend.service.conversation.ConversationQueryService;
import com.ielts.backend.service.conversation.ticket.WsTicketStore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Realtime Speaking", description = "WebSocket ticket issuance, Roleplay Scenarios (F2), and Conversation History (F2/F3)")
public class ConversationController {

    private final WsTicketStore wsTicketStore;
    private final ConversationConfig conversationConfig;
    private final ConversationQueryService queryService;

    @PostMapping("/ws/ticket")
    @Operation(summary = "Issue a short-lived single-use ticket for WebSocket handshake authentication (NFR-10)")
    public BaseResponse<WsTicketResponse> issueWsTicket(@AuthenticationPrincipal UserDetails principal) {
        int ttl = conversationConfig.getTicket().getTtlSeconds();
        String ticket = wsTicketStore.issueTicket(principal.getUsername(), ttl);
        return BaseResponse.ofSuccess(new WsTicketResponse(ticket, ttl));
    }

    @GetMapping("/scenarios")
    @Operation(summary = "List active roleplay scenarios")
    public BaseResponse<List<ScenarioSummaryResponse>> listScenarios(
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String difficulty,
            @AuthenticationPrincipal UserDetails principal
    ) {
        String username = principal != null ? principal.getUsername() : null;
        return BaseResponse.ofSuccess(queryService.listScenarios(username, topic, difficulty));
    }

    @GetMapping("/scenarios/{id}")
    @Operation(summary = "Get scenario details, tasks, and suggested vocabulary")
    public BaseResponse<ScenarioDetailResponse> getScenario(@PathVariable UUID id) {
        return BaseResponse.ofSuccess(queryService.getScenarioDetail(id));
    }

    @GetMapping("/conversations/history")
    @Operation(summary = "List current student's realtime speaking sessions")
    public BaseResponse<List<ConversationSessionDetailResponse>> history(@AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(queryService.getMyHistory(principal.getUsername()));
    }

    @GetMapping("/conversations/{id}")
    @Operation(summary = "Get full transcript and grammar/vocabulary feedback for a session")
    public BaseResponse<ConversationSessionDetailResponse> detail(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return BaseResponse.ofSuccess(queryService.getSessionDetail(id, principal.getUsername()));
    }

    @PostMapping("/conversations/{id}/hint")
    @Operation(summary = "Generate 2 contextual English response hints when the learner is stuck (FR-S-06)")
    public BaseResponse<Map<String, List<String>>> hint(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return BaseResponse.ofSuccess(Map.of("hints", queryService.generateHints(id, principal.getUsername())));
    }

    @PostMapping("/conversations/{id}/finish")
    @Operation(summary = "Finalize a conversation session and generate a non-scored summary")
    public BaseResponse<ConversationSessionDetailResponse> finish(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return BaseResponse.ofSuccess(queryService.finishSession(id, principal.getUsername()));
    }
}
