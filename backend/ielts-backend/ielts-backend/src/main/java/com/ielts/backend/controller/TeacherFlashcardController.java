package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.request.AiExtractFlashcardsRequest;
import com.ielts.backend.dto.request.FlashcardBatchRequest;
import com.ielts.backend.dto.request.FlashcardDeckRequest;
import com.ielts.backend.dto.request.FlashcardInputRequest;
import com.ielts.backend.dto.response.AiExtractFlashcardsResponse;
import com.ielts.backend.dto.response.FlashcardItemResponse;
import com.ielts.backend.dto.response.TeacherLessonFlashcardsResponse;
import com.ielts.backend.dto.response.TeacherLessonFlashcardsResponse.TeacherFlashcardDeckResponse;
import com.ielts.backend.service.TeacherFlashcardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/teacher")
@RequiredArgsConstructor
@Tag(name = "Teacher - Flashcards", description = "Teacher flashcard deck authoring and AI vocabulary extraction")
public class TeacherFlashcardController {

    private final TeacherFlashcardService teacherFlashcardService;

    @GetMapping("/lessons/{lessonId}/flashcards")
    @Operation(summary = "List flashcard decks and cards inside an owned lesson")
    public BaseResponse<TeacherLessonFlashcardsResponse> getLessonFlashcards(
            @PathVariable UUID lessonId,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(teacherFlashcardService.getLessonFlashcards(lessonId, principal.getUsername()));
    }

    @PostMapping("/lessons/{lessonId}/flashcard-decks")
    @Operation(summary = "Create a course flashcard deck attached to an owned lesson")
    public ResponseEntity<BaseResponse<TeacherFlashcardDeckResponse>> createDeck(
            @PathVariable UUID lessonId,
            @RequestBody @Valid FlashcardDeckRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(
                        teacherFlashcardService.createDeck(lessonId, request, principal.getUsername())));
    }

    @PutMapping("/flashcard-decks/{deckId}")
    @Operation(summary = "Update a course flashcard deck")
    public BaseResponse<TeacherFlashcardDeckResponse> updateDeck(
            @PathVariable UUID deckId,
            @RequestBody @Valid FlashcardDeckRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(teacherFlashcardService.updateDeck(deckId, request, principal.getUsername()));
    }

    @DeleteMapping("/flashcard-decks/{deckId}")
    @Operation(summary = "Delete a course flashcard deck")
    public BaseResponse<Void> deleteDeck(
            @PathVariable UUID deckId,
            @AuthenticationPrincipal UserDetails principal) {
        teacherFlashcardService.deleteDeck(deckId, principal.getUsername());
        return BaseResponse.ofDeleteSuccess();
    }

    @PostMapping("/flashcard-decks/{deckId}/cards")
    @Operation(summary = "Add one or more flashcards to an owned course deck")
    public ResponseEntity<BaseResponse<List<FlashcardItemResponse>>> addCards(
            @PathVariable UUID deckId,
            @RequestBody @Valid FlashcardBatchRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(
                        teacherFlashcardService.addCards(deckId, request, principal.getUsername())));
    }

    @PutMapping("/flashcards/{cardId}")
    @Operation(summary = "Update a flashcard inside an owned course deck")
    public BaseResponse<FlashcardItemResponse> updateCard(
            @PathVariable UUID cardId,
            @RequestBody @Valid FlashcardInputRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(teacherFlashcardService.updateCard(cardId, request, principal.getUsername()));
    }

    @DeleteMapping("/flashcards/{cardId}")
    @Operation(summary = "Delete a flashcard inside an owned course deck")
    public BaseResponse<Void> deleteCard(
            @PathVariable UUID cardId,
            @AuthenticationPrincipal UserDetails principal) {
        teacherFlashcardService.deleteCard(cardId, principal.getUsername());
        return BaseResponse.ofDeleteSuccess();
    }

    @PostMapping("/lessons/{lessonId}/flashcard-decks/ai-extract")
    @Operation(summary = "Use AI to extract IELTS vocabulary flashcards from lesson content or a custom topic (draft only)")
    public BaseResponse<AiExtractFlashcardsResponse> aiExtract(
            @PathVariable UUID lessonId,
            @RequestBody @Valid AiExtractFlashcardsRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(teacherFlashcardService.aiExtract(lessonId, request, principal.getUsername()));
    }
}

