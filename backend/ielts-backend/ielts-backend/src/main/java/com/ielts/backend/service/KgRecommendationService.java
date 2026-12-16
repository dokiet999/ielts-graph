package com.ielts.backend.service;

import com.ielts.backend.dto.response.KgRecommendationResponse;

public interface KgRecommendationService {

    KgRecommendationResponse getRecommendations(String skill, String errors, String band, String limitPerError);

    /**
     * Same, for a learner: a drill the learner has already done for an error that is still there ranks after the
     * lesson (KG v1 loop guard). {@code username} may be null.
     */
    KgRecommendationResponse getRecommendations(String skill, String errors, String band, String limitPerError,
                                                String username);
}

