package com.ielts.backend.service;

import com.ielts.backend.service.profile.ProfileEvent;

import java.util.List;
import java.util.UUID;

/**
 * Updates a learner's SubSkill mastery profile from graded submissions and realtime conversations (W6, Issue 2).
 */
public interface LearnerProfileService {

    /**
     * Applies the events of a graded submission to the learner's profile and marks
     * {@code user_submissions.profile_applied_at}.
     * <p>
     * Idempotent: if the submission does not exist, is not {@code GRADED}, or already has
     * {@code profile_applied_at} set, this method returns without error.
     *
     * @param submissionId ID of the submission in {@code user_submissions}
     */
    void applySubmission(UUID submissionId);

    /**
     * Applies pre-built {@link ProfileEvent} instances (for example from a completed realtime conversation session)
     * directly inside a serialized row-locking transaction.
     */
    void applyDirectEvents(UUID userId, List<ProfileEvent> events);
}

