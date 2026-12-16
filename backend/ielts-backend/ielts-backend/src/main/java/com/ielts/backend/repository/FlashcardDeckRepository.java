package com.ielts.backend.repository;

import com.ielts.backend.entity.FlashcardDeck;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.FlashcardDeckType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FlashcardDeckRepository extends JpaRepository<FlashcardDeck, UUID> {

    List<FlashcardDeck> findByLessonIdAndDeckTypeAndIsActiveTrueOrderByOrderingAscCreatedAtAsc(
            UUID lessonId, FlashcardDeckType deckType);

    List<FlashcardDeck> findByLessonIdAndDeckTypeOrderByOrderingAscCreatedAtAsc(
            UUID lessonId, FlashcardDeckType deckType);

    List<FlashcardDeck> findByOwnerUserIdAndDeckTypeAndIsActiveTrueOrderByUpdatedAtDesc(
            UUID ownerUserId, FlashcardDeckType deckType);

    Optional<FlashcardDeck> findFirstByOwnerUserIdAndDeckTypeAndTitleAndIsActiveTrue(
            UUID ownerUserId, FlashcardDeckType deckType, String title);

    @Query("select coalesce(max(d.ordering), 0) from FlashcardDeck d where d.lesson.id = :lessonId")
    int findMaxOrderingByLessonId(@Param("lessonId") UUID lessonId);

    @Query("""
            select d from FlashcardDeck d
            left join fetch d.lesson l
            left join fetch l.section s
            left join fetch s.course c
            left join fetch c.teacher
            left join fetch d.ownerUser
            where d.id = :id
            """)
    Optional<FlashcardDeck> findByIdWithHierarchy(@Param("id") UUID id);

    @Query("""
            select d from FlashcardDeck d
            join fetch d.lesson l
            join fetch l.section s
            join fetch s.course c
            where s.id = :sectionId
              and d.deckType = :deckType
              and d.isActive = true
              and l.status = :approvedStatus
            order by l.ordering asc, d.ordering asc, d.createdAt asc
            """)
    List<FlashcardDeck> findActiveCourseDecksBySectionId(@Param("sectionId") UUID sectionId,
                                                         @Param("deckType") FlashcardDeckType deckType,
                                                         @Param("approvedStatus") ContentStatus approvedStatus);

    @Query("""
            select d from FlashcardDeck d
            join fetch d.lesson l
            join fetch l.section s
            join fetch s.course c
            where c.id in :courseIds
              and d.deckType = :deckType
              and d.isActive = true
              and l.status = :approvedStatus
              and c.isActive = true
              and c.publishedAt is not null
            order by c.title asc, s.ordering asc, l.ordering asc, d.ordering asc
            """)
    List<FlashcardDeck> findActiveCourseDecksByCourseIds(@Param("courseIds") Collection<UUID> courseIds,
                                                         @Param("deckType") FlashcardDeckType deckType,
                                                         @Param("approvedStatus") ContentStatus approvedStatus);

    @Query("""
            select d from FlashcardDeck d
            join fetch d.lesson l
            join fetch l.section s
            where s.course.id = :courseId
              and d.deckType = :deckType
              and d.isActive = true
              and l.status = :approvedStatus
            order by s.ordering asc, l.ordering asc, d.ordering asc
            """)
    List<FlashcardDeck> findAllByCourseIdAndLessonStatus(@Param("courseId") UUID courseId,
                                                         @Param("deckType") FlashcardDeckType deckType,
                                                         @Param("approvedStatus") ContentStatus approvedStatus);

    /**
     * Course decks that count towards course progress: active COURSE decks in an approved lesson
     * with at least one flashcard.
     */
    default List<CountableDeck> findCountableCourseDecks(Collection<UUID> courseIds) {
        return findCountableCourseDecks(courseIds, FlashcardDeckType.COURSE, ContentStatus.APPROVED);
    }

    @Query("""
            select d.id as deckId, l.id as lessonId, s.id as sectionId, s.course.id as courseId
            from FlashcardDeck d
            join d.lesson l
            join l.section s
            where s.course.id in :courseIds
              and d.deckType = :deckType
              and d.isActive = true
              and l.status = :approvedStatus
              and exists (select f.id from Flashcard f where f.deck = d)
            """)
    List<CountableDeck> findCountableCourseDecks(@Param("courseIds") Collection<UUID> courseIds,
                                                 @Param("deckType") FlashcardDeckType deckType,
                                                 @Param("approvedStatus") ContentStatus approvedStatus);

    interface CountableDeck {
        UUID getDeckId();

        UUID getLessonId();

        UUID getSectionId();

        UUID getCourseId();
    }
}

