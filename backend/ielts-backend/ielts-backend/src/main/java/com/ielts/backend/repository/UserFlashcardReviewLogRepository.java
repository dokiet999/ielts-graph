package com.ielts.backend.repository;

import com.ielts.backend.entity.UserFlashcardReviewLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.UUID;

public interface UserFlashcardReviewLogRepository extends JpaRepository<UserFlashcardReviewLog, UUID> {

    @Query("""
            select count(r) from UserFlashcardReviewLog r
            where r.user.id = :userId and r.reviewedAt >= :since
            """)
    long countReviewedSince(@Param("userId") UUID userId, @Param("since") LocalDateTime since);
}

