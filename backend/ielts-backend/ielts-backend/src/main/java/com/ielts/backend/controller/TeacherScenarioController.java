package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.request.ScenarioInputRequest;
import com.ielts.backend.dto.response.ScenarioDetailResponse;
import com.ielts.backend.service.conversation.ConversationQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/teacher/scenarios")
@RequiredArgsConstructor
@Tag(name = "Teacher - Scenarios", description = "Create and manage realtime speaking roleplay scenarios")
public class TeacherScenarioController {

    private final ConversationQueryService queryService;

    @PostMapping
    @Operation(summary = "Create a new roleplay scenario and its tasks")
    public ResponseEntity<BaseResponse<ScenarioDetailResponse>> create(
            @Valid @RequestBody ScenarioInputRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(queryService.createScenario(request, principal.getUsername())));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing roleplay scenario")
    public BaseResponse<ScenarioDetailResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody ScenarioInputRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return BaseResponse.ofSuccess(queryService.updateScenario(id, request, principal.getUsername()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft-delete a roleplay scenario")
    public BaseResponse<Void> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal
    ) {
        queryService.deleteScenario(id, principal.getUsername());
        return BaseResponse.ofDeleteSuccess();
    }
}
