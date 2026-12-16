package com.ielts.backend.repository;

import com.ielts.backend.entity.UserFlashcardProgress;
import com.ielts.backend.enums.FlashcardMasteryStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserFlashcardProgressRepository extends JpaRepository<UserFlashcardProgress, UUID> {

    Optional<UserFlashcardProgress> findByUserIdAndCardId(UUID userId, UUID cardId);

    List<UserFlashcardProgress> findByUserIdAndCardIdIn(UUID userId, Collection<UUID> cardIds);

    @Query("""
            select count(p) from UserFlashcardProgress p
            where p.user.id = :userId
              and p.card.deck.id = :deckId
              and p.repetitions >= 1
            """)
    long countLearnedInDeck(@Param("userId") UUID userId, @Param("deckId") UUID deckId);

    @Query("""
            select count(p) from UserFlashcardProgress p
            where p.user.id = :userId
              and p.card.deck.id = :deckId
              and p.status = :masteredStatus
            """)
    long countMasteredInDeck(@Param("userId") UUID userId,
                             @Param("deckId") UUID deckId,
                             @Param("masteredStatus") FlashcardMasteryStatus masteredStatus);

    @Query("""
            select p.card.deck.id as deckId,
                   sum(case when p.repetitions >= 1 then 1 else 0 end) as learnedCount,
                   sum(case when p.status = :masteredStatus then 1 else 0 end) as masteredCount,
                   sum(case when p.nextReviewAt is not null and p.nextReviewAt <= :now then 1 else 0 end) as dueCount,
                   sum(case when p.lapses > 0 or p.status = :learningStatus then 1 else 0 end) as wrongCount,
                   count(p) as touchedCount
            from UserFlashcardProgress p
            where p.user.id = :userId and p.card.deck.id in :deckIds
            group by p.card.deck.id
            """)
    List<DeckCardStats> summarizeByUserIdAndDeckIds(@Param("userId") UUID userId,
                                                    @Param("deckIds") Collection<UUID> deckIds,
                                                    @Param("masteredStatus") FlashcardMasteryStatus masteredStatus,
                                                    @Param("learningStatus") FlashcardMasteryStatus learningStatus,
                                                    @Param("now") LocalDateTime now);

    interface DeckCardStats {
        UUID getDeckId();

        long getLearnedCount();

        long getMasteredCount();

        long getDueCount();

        long getWrongCount();

        long getTouchedCount();
    }
}

