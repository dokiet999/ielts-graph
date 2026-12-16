package com.ielts.backend.service;

import com.ielts.backend.dto.request.FlashcardDeckRequest;
import com.ielts.backend.dto.request.FlashcardInputRequest;
import com.ielts.backend.dto.request.QuickSaveFlashcardRequest;
import com.ielts.backend.dto.response.FlashcardDeckSummaryResponse;
import com.ielts.backend.dto.response.FlashcardHubResponse;
import com.ielts.backend.dto.response.FlashcardItemResponse;
import com.ielts.backend.dto.response.FlashcardReviewResponse;
import com.ielts.backend.dto.response.FlashcardStudySessionResponse;
import com.ielts.backend.enums.FlashcardRating;

import java.util.List;
import java.util.UUID;

public interface FlashcardService {

    List<FlashcardDeckSummaryResponse> getSectionDecks(UUID sectionId, String username);

    List<FlashcardDeckSummaryResponse> getLessonDecks(UUID lessonId, String username);

    FlashcardHubResponse getHub(String username);

    FlashcardStudySessionResponse getStudySession(UUID deckId, String mode, String username);

    FlashcardStudySessionResponse getDueStudySession(String username);

    FlashcardReviewResponse reviewCard(UUID cardId, FlashcardRating rating, String username);

    FlashcardDeckSummaryResponse createPersonalDeck(FlashcardDeckRequest request, String username);

    FlashcardDeckSummaryResponse updatePersonalDeck(UUID deckId, FlashcardDeckRequest request, String username);

    void deletePersonalDeck(UUID deckId, String username);

    FlashcardItemResponse addPersonalCard(UUID deckId, FlashcardInputRequest request, String username);

    FlashcardItemResponse updatePersonalCard(UUID cardId, FlashcardInputRequest request, String username);

    void deletePersonalCard(UUID cardId, String username);

    FlashcardItemResponse quickSaveToPersonal(QuickSaveFlashcardRequest request, String username);
}

