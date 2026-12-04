package com.ielts.backend.service;

import com.ielts.backend.dto.request.SavePracticeItemRequest;
import com.ielts.backend.dto.request.UpdatePracticeItemRequest;
import com.ielts.backend.dto.response.PracticeItemResponse;
import com.ielts.backend.dto.response.PracticeLibraryItemResponse;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * "My practice" tab: the practice exercises suggested to the learner, in one list with their status.
 */
public interface PracticeItemService {

    /** The items of the learner, newest first; {@code status} null for every status. */
    List<PracticeItemResponse> list(String username, String status);

    /**
     * The practice library: every KG Resource whose exercise exists, with the attempts of the learner and whether it
     * is in the learner's list. Reads the Knowledge Graph (503 when it is down).
     */
    List<PracticeLibraryItemResponse> library(String username);

    /** Saves a suggestion of the personalization page (source PERSONALIZATION), read from the Knowledge Graph. */
    PracticeItemResponse save(String username, SavePracticeItemRequest request);

    /**
     * A practice exercise suggested by the chatbot (source CHAT, {@code messageId} as reference): added to the list,
     * or kept as it is when already there (a hidden one stays hidden). Returns null when the Resource has no
     * exercise. Reads the Knowledge Graph.
     */
    PracticeItemResponse recordChatSuggestion(UUID userId, String resourceId, String skill, String errorType,
                                              UUID messageId);

    /** Hides an item (DISMISSED) or brings it back. */
    PracticeItemResponse updateStatus(String username, UUID itemId, UpdatePracticeItemRequest request);

    /**
     * Adds the Resources recommended for the errors of a graded Writing or Speaking attempt (source SUBMISSION),
     * the same list as the "Recommended practice" section of its result page. Queries the Knowledge Graph and may
     * throw when it is down: callers treat it as secondary to the grade.
     */
    void recordSubmissionSuggestions(UUID submissionId);

    /** A graded attempt on an exercise: its items become DONE with the score. */
    void recordAttempt(UUID userId, UUID exerciseId, UUID submissionId, BigDecimal score, BigDecimal maxScore);
}
