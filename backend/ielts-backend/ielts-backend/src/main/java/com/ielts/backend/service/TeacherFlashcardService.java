package com.ielts.backend.service;

import com.ielts.backend.dto.request.AiExtractFlashcardsRequest;
import com.ielts.backend.dto.request.FlashcardBatchRequest;
import com.ielts.backend.dto.request.FlashcardDeckRequest;
import com.ielts.backend.dto.request.FlashcardInputRequest;
import com.ielts.backend.dto.response.AiExtractFlashcardsResponse;
import com.ielts.backend.dto.response.FlashcardItemResponse;
import com.ielts.backend.dto.response.TeacherLessonFlashcardsResponse;
import com.ielts.backend.dto.response.TeacherLessonFlashcardsResponse.TeacherFlashcardDeckResponse;

import java.util.List;
import java.util.UUID;

public interface TeacherFlashcardService {

    TeacherLessonFlashcardsResponse getLessonFlashcards(UUID lessonId, String teacherUsername);

    TeacherFlashcardDeckResponse createDeck(UUID lessonId, FlashcardDeckRequest request, String teacherUsername);

    TeacherFlashcardDeckResponse updateDeck(UUID deckId, FlashcardDeckRequest request, String teacherUsername);

    void deleteDeck(UUID deckId, String teacherUsername);

    List<FlashcardItemResponse> addCards(UUID deckId, FlashcardBatchRequest request, String teacherUsername);

    FlashcardItemResponse updateCard(UUID cardId, FlashcardInputRequest request, String teacherUsername);

    void deleteCard(UUID cardId, String teacherUsername);

    AiExtractFlashcardsResponse aiExtract(UUID lessonId, AiExtractFlashcardsRequest request, String teacherUsername);
}

