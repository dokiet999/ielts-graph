package com.ielts.backend.repository;

import com.ielts.backend.entity.LearnerPracticeItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LearnerPracticeItemRepository extends JpaRepository<LearnerPracticeItem, UUID> {

    List<LearnerPracticeItem> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<LearnerPracticeItem> findByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, String status);

    Optional<LearnerPracticeItem> findByUserIdAndResourceId(UUID userId, String resourceId);

    List<LearnerPracticeItem> findByUserIdAndExerciseId(UUID userId, UUID exerciseId);

    Optional<LearnerPracticeItem> findByIdAndUserId(UUID id, UUID userId);
}
