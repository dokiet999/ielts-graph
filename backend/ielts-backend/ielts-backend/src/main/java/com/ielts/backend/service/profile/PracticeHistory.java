package com.ielts.backend.service.profile;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** How many times a learner has done the exercises behind KG Resources (graded attempts), for the loop guard. */
public interface PracticeHistory {

    /** No history: every Resource counts as not practiced. */
    PracticeHistory NONE = (username, exerciseIds) -> Map.of();

    Map<UUID, Integer> gradedAttempts(String username, Collection<UUID> exerciseIds);
}
