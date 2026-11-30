package com.ielts.backend.repository;

import com.ielts.backend.entity.UserDeckProgress;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.FlashcardDeckType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserDeckProgressRepository extends JpaRepository<UserDeckProgress, UUID> {

    Optional<UserDeckProgress> findByUserIdAndDeckId(UUID userId, UUID deckId);

    List<UserDeckProgress> findByUserIdAndDeckIdIn(UUID userId, Collection<UUID> deckIds);

    @Query("""
            select p.deck.id from UserDeckProgress p
            where p.user.id = :userId
              and p.deck.id in :deckIds
              and p.completedAt is not null
            """)
    List<UUID> findCompletedDeckIds(@Param("userId") UUID userId, @Param("deckIds") Collection<UUID> deckIds);

    @Query("""
            select p.user.id as userId,
                   p.deck.id as deckId,
                   p.learnedCards as learnedCards,
                   p.masteredCards as masteredCards,
                   p.completedAt as completedAt,
                   p.lastStudiedAt as lastStudiedAt
            from UserDeckProgress p
            join p.deck d
            join d.lesson l
            join l.section s
            where s.course.id = :courseId
              and d.deckType = :deckType
              and d.isActive = true
              and l.status = :approvedStatus
            """)
    List<CourseDeckProgressRow> findCourseDeckProgressRows(@Param("courseId") UUID courseId,
                                                           @Param("deckType") FlashcardDeckType deckType,
                                                           @Param("approvedStatus") ContentStatus approvedStatus);

    @Query("""
            select p.deck.id as deckId, count(p) as total
            from UserDeckProgress p
            where p.deck.id in :deckIds and p.completedAt is not null
            group by p.deck.id
            """)
    List<DeckLearnerCount> countCompletedLearnersByDeckIds(@Param("deckIds") Collection<UUID> deckIds);

    interface DeckLearnerCount {
        UUID getDeckId();

        long getTotal();
    }

    interface CourseDeckProgressRow {
        UUID getUserId();

        UUID getDeckId();

        int getLearnedCards();

        int getMasteredCards();

        LocalDateTime getCompletedAt();

        LocalDateTime getLastStudiedAt();
    }
}

