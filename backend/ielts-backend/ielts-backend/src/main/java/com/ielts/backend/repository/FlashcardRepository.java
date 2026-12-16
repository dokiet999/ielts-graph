package com.ielts.backend.repository;

import com.ielts.backend.entity.Flashcard;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FlashcardRepository extends JpaRepository<Flashcard, UUID> {

    List<Flashcard> findByDeckIdOrderByOrderingAscCreatedAtAsc(UUID deckId);

    List<Flashcard> findByDeckIdInOrderByOrderingAscCreatedAtAsc(Collection<UUID> deckIds);

    long countByDeckId(UUID deckId);

    boolean existsByDeckIdAndTermIgnoreCase(UUID deckId, String term);

    @Query("select coalesce(max(f.ordering), 0) from Flashcard f where f.deck.id = :deckId")
    int findMaxOrderingByDeckId(@Param("deckId") UUID deckId);

    @Query("""
            select f from Flashcard f
            join fetch f.deck d
            left join fetch d.lesson l
            left join fetch l.section s
            left join fetch s.course c
            left join fetch c.teacher
            left join fetch d.ownerUser
            where f.id = :id
            """)
    Optional<Flashcard> findByIdWithDeckHierarchy(@Param("id") UUID id);

    @Query("""
            select f.deck.id as deckId, count(f) as total
            from Flashcard f
            where f.deck.id in :deckIds
            group by f.deck.id
            """)
    List<DeckCardCount> countByDeckIds(@Param("deckIds") Collection<UUID> deckIds);

    interface DeckCardCount {
        UUID getDeckId();

        long getTotal();
    }
}

