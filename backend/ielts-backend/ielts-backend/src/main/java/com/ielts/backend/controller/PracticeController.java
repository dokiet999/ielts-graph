package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.request.SavePracticeItemRequest;
import com.ielts.backend.dto.request.UpdatePracticeItemRequest;
import com.ielts.backend.dto.response.PracticeItemResponse;
import com.ielts.backend.dto.response.PracticeLibraryItemResponse;
import com.ielts.backend.service.PracticeItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/practice")
@RequiredArgsConstructor
@Tag(name = "My practice", description = "Practice exercises suggested to the current learner, with their status")
public class PracticeController {

    private final PracticeItemService practiceItemService;

    @GetMapping("/items")
    @Operation(summary = "Practice items of the current learner, newest first (optionally one status)")
    public BaseResponse<List<PracticeItemResponse>> list(@AuthenticationPrincipal UserDetails principal,
                                                         @RequestParam(value = "status", required = false)
                                                         String status) {
        return BaseResponse.ofSuccess(practiceItemService.list(principal.getUsername(), status));
    }

    @GetMapping("/library")
    @Operation(summary = "Every practice exercise of the Knowledge Graph, with the attempts of the current learner")
    public BaseResponse<List<PracticeLibraryItemResponse>> library(@AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(practiceItemService.library(principal.getUsername()));
    }

    @PostMapping("/items")
    @Operation(summary = "Save a suggestion of the personalization page to the practice list")
    public BaseResponse<PracticeItemResponse> save(@AuthenticationPrincipal UserDetails principal,
                                                   @Valid @RequestBody SavePracticeItemRequest request) {
        return BaseResponse.ofSuccess(practiceItemService.save(principal.getUsername(), request));
    }

    @PatchMapping("/items/{id}")
    @Operation(summary = "Hide a practice item (DISMISSED) or bring it back (SUGGESTED)")
    public BaseResponse<PracticeItemResponse> updateStatus(@AuthenticationPrincipal UserDetails principal,
                                                           @PathVariable UUID id,
                                                           @Valid @RequestBody UpdatePracticeItemRequest request) {
        return BaseResponse.ofSuccess(practiceItemService.updateStatus(principal.getUsername(), id, request));
    }
}
