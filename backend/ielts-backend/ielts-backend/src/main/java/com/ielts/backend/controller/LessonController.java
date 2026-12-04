package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.response.FlashcardDeckSummaryResponse;
import com.ielts.backend.dto.response.LessonCompletionResponse;
import com.ielts.backend.dto.response.LessonDetailResponse;
import com.ielts.backend.service.FlashcardService;
import com.ielts.backend.service.LessonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/lessons")
@RequiredArgsConstructor
@Tag(name = "Lessons", description = "Lesson detail and its exercises")
public class LessonController {

    private final LessonService lessonService;
    private final FlashcardService flashcardService;

    @GetMapping("/{id}")
    @Operation(summary = "Lesson detail. Preview lessons are public; others require enrollment (FR-2.01)")
    public BaseResponse<LessonDetailResponse> getLessonDetail(@PathVariable UUID id,
                                                             @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(lessonService.getLessonDetail(id, principal != null ? principal.getUsername() : null));
    }

    @GetMapping("/{id}/flashcard-decks")
    @Operation(summary = "Flashcard decks of a lesson with user progress. Preview lessons are public; others require enrollment")
    public BaseResponse<List<FlashcardDeckSummaryResponse>> getLessonFlashcardDecks(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(flashcardService.getLessonDecks(
                id, principal != null ? principal.getUsername() : null));
    }

    @PostMapping("/{id}/complete")
    @Operation(summary = "Mark a lesson as completed for the current user")
    public BaseResponse<LessonCompletionResponse> completeLesson(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(lessonService.completeLesson(id, principal != null ? principal.getUsername() : null));
    }

    @DeleteMapping("/{id}/complete")
    @Operation(summary = "Unmark lesson completion for the current user")
    public BaseResponse<LessonCompletionResponse> uncompleteLesson(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(lessonService.uncompleteLesson(id, principal != null ? principal.getUsername() : null));
    }
}
