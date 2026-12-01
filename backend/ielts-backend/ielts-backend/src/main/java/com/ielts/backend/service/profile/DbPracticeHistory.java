package com.ielts.backend.service.profile;

import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.security.DbUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Graded attempts of a learner from user_submissions. */
@Component
@RequiredArgsConstructor
public class DbPracticeHistory implements PracticeHistory {

    private final UserRepository userRepository;
    private final UserSubmissionRepository userSubmissionRepository;

    @Override
    public Map<UUID, Integer> gradedAttempts(String username, Collection<UUID> exerciseIds) {
        Map<UUID, Integer> counts = new HashMap<>();
        if (username == null || exerciseIds.isEmpty()) {
            return counts;
        }
        userRepository.findByUsername(DbUserDetailsService.normalize(username)).ifPresent(user -> {
            for (UserSubmissionRepository.SubmissionScore score
                    : userSubmissionRepository.findScoresByUserIdAndExerciseIds(user.getId(), exerciseIds)) {
                if (score.getStatus() == SubmissionStatus.GRADED) {
                    counts.merge(score.getExerciseId(), 1, Integer::sum);
                }
            }
        });
        return counts;
    }
}
