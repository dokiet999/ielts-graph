package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.request.FlashcardDeckRequest;
import com.ielts.backend.dto.request.FlashcardInputRequest;
import com.ielts.backend.dto.request.FlashcardReviewRequest;
import com.ielts.backend.dto.request.QuickSaveFlashcardRequest;
import com.ielts.backend.dto.response.FlashcardDeckSummaryResponse;
import com.ielts.backend.dto.response.FlashcardHubResponse;
import com.ielts.backend.dto.response.FlashcardItemResponse;
import com.ielts.backend.dto.response.FlashcardReviewResponse;
import com.ielts.backend.dto.response.FlashcardStudySessionResponse;
import com.ielts.backend.service.FlashcardService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/flashcards")
@RequiredArgsConstructor
@Tag(name = "Flashcards", description = "Spaced repetition flashcard review and personal vocabulary decks")
public class FlashcardController {

    private final FlashcardService flashcardService;

    @GetMapping("/hub")
    @Operation(summary = "Learner flashcard hub: due counts, course decks, and personal decks")
    public BaseResponse<FlashcardHubResponse> getHub(@AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(flashcardService.getHub(principal.getUsername()));
    }

    @GetMapping("/due")
    @Operation(summary = "Get due flashcards across enrolled courses and personal decks")
    public BaseResponse<FlashcardStudySessionResponse> getDueStudySession(
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(flashcardService.getDueStudySession(principal.getUsername()));
    }

    @GetMapping("/decks/{deckId}/study")
    @Operation(summary = "Load a deck study session filtered by mode (DUE, ALL, UNLEARNED)")
    public BaseResponse<FlashcardStudySessionResponse> getStudySession(
            @PathVariable UUID deckId,
            @RequestParam(defaultValue = "DUE") String mode,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(flashcardService.getStudySession(deckId, mode, principal.getUsername()));
    }

    @PostMapping("/cards/{cardId}/review")
    @Operation(summary = "Record SM-2 rating for a flashcard and sync course progress")
    public BaseResponse<FlashcardReviewResponse> reviewCard(
            @PathVariable UUID cardId,
            @RequestBody @Valid FlashcardReviewRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(flashcardService.reviewCard(cardId, request.getRating(), principal.getUsername()));
    }

    @PostMapping("/personal/decks")
    @Operation(summary = "Create a personal flashcard deck")
    public ResponseEntity<BaseResponse<FlashcardDeckSummaryResponse>> createPersonalDeck(
            @RequestBody @Valid FlashcardDeckRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(flashcardService.createPersonalDeck(request, principal.getUsername())));
    }

    @PutMapping("/personal/decks/{deckId}")
    @Operation(summary = "Update a personal flashcard deck")
    public BaseResponse<FlashcardDeckSummaryResponse> updatePersonalDeck(
            @PathVariable UUID deckId,
            @RequestBody @Valid FlashcardDeckRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(flashcardService.updatePersonalDeck(deckId, request, principal.getUsername()));
    }

    @DeleteMapping("/personal/decks/{deckId}")
    @Operation(summary = "Delete a personal flashcard deck")
    public BaseResponse<Void> deletePersonalDeck(
            @PathVariable UUID deckId,
            @AuthenticationPrincipal UserDetails principal) {
        flashcardService.deletePersonalDeck(deckId, principal.getUsername());
        return BaseResponse.ofDeleteSuccess();
    }

    @PostMapping("/personal/decks/{deckId}/cards")
    @Operation(summary = "Add a card to a personal flashcard deck")
    public ResponseEntity<BaseResponse<FlashcardItemResponse>> addPersonalCard(
            @PathVariable UUID deckId,
            @RequestBody @Valid FlashcardInputRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(flashcardService.addPersonalCard(deckId, request, principal.getUsername())));
    }

    @PutMapping("/personal/cards/{cardId}")
    @Operation(summary = "Update a card in a personal flashcard deck")
    public BaseResponse<FlashcardItemResponse> updatePersonalCard(
            @PathVariable UUID cardId,
            @RequestBody @Valid FlashcardInputRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return BaseResponse.ofSuccess(flashcardService.updatePersonalCard(cardId, request, principal.getUsername()));
    }

    @DeleteMapping("/personal/cards/{cardId}")
    @Operation(summary = "Delete a card in a personal flashcard deck")
    public BaseResponse<Void> deletePersonalCard(
            @PathVariable UUID cardId,
            @AuthenticationPrincipal UserDetails principal) {
        flashcardService.deletePersonalCard(cardId, principal.getUsername());
        return BaseResponse.ofDeleteSuccess();
    }

    @PostMapping("/personal/quick-save")
    @Operation(summary = "Quick-save a vocabulary word from reading lookup into a personal deck")
    public ResponseEntity<BaseResponse<FlashcardItemResponse>> quickSave(
            @RequestBody @Valid QuickSaveFlashcardRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(flashcardService.quickSaveToPersonal(request, principal.getUsername())));
    }
}
