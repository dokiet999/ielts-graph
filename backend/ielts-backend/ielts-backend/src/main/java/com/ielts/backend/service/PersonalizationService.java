package com.ielts.backend.service;

import com.ielts.backend.dto.request.TargetBandRequest;
import com.ielts.backend.dto.response.DiagnosisResponse;
import com.ielts.backend.dto.response.PersonalizationResponse;

import java.util.UUID;

/**
 * The personalization tab (W7): weaknesses of the current learner across their graded Writing and Speaking attempts.
 */
public interface PersonalizationService {

    PersonalizationResponse getPersonalization(String username);

    /** Saves the target band of one skill and returns the updated personalization. */
    PersonalizationResponse setTargetBand(String username, TargetBandRequest request);

    /**
     * Why one graded Writing or Speaking attempt of the learner is not at the band aimed at. Null when the attempt
     * has no structured feedback (not graded yet, or not Writing/Speaking).
     */
    DiagnosisResponse getDiagnosis(String username, UUID submissionId);
}
