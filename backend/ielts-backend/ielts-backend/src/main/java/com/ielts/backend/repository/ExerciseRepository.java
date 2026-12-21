package com.ielts.backend.repository;

import com.ielts.backend.entity.Exercise;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.SkillType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExerciseRepository extends JpaRepository<Exercise, UUID>, JpaSpecificationExecutor<Exercise> {

    List<Exercise> findByLessonIdOrderByOrderingAsc(UUID lessonId);

    long countByLessonId(UUID lessonId);

    long countByLessonIdAndExerciseTypeNot(UUID lessonId, ExerciseType excludedType);

    List<Exercise> findByLessonIdAndExerciseType(UUID lessonId, ExerciseType exerciseType);

    List<Exercise> findByLessonIdAndExerciseTypeNotOrderByOrderingAsc(UUID lessonId, ExerciseType excludedType);

    List<Exercise> findByLessonIdAndExerciseTypeNotInOrderByOrderingAsc(UUID lessonId, Collection<ExerciseType> excludedTypes);

    Page<Exercise> findBySkillType(SkillType skillType, Pageable pageable);

    Page<Exercise> findByExerciseType(ExerciseType exerciseType, Pageable pageable);

    Page<Exercise> findBySkillTypeAndExerciseType(SkillType skillType, ExerciseType exerciseType, Pageable pageable);

    Optional<Exercise> findByIdAndSkillType(UUID id, SkillType skillType);

    @Query("""
            select e from Exercise e
            left join fetch e.lesson l
            left join fetch l.section s
            left join fetch s.course c
            where e.id = :id
            """)
    Optional<Exercise> findByIdWithLessonAndCourse(@Param("id") UUID id);

    @Query("""
            select e from Exercise e
            left join fetch e.lesson l
            left join fetch l.section s
            left join fetch s.course c
            left join fetch c.teacher
            where e.id = :id
            """)
    Optional<Exercise> findByIdWithFullHierarchy(@Param("id") UUID id);

    @Query("select coalesce(max(e.ordering), 0) from Exercise e where e.lesson.id = :lessonId")
    int findMaxOrderingByLessonId(@Param("lessonId") UUID lessonId);

    @Query("""
            select e.lesson.id as lessonId, count(e) as total
            from Exercise e
            where e.lesson.id in :lessonIds
            group by e.lesson.id
            """)
    List<LessonExerciseCount> countByLessonIds(@Param("lessonIds") Collection<UUID> lessonIds);

    interface LessonExerciseCount {
        UUID getLessonId();

        long getTotal();
    }

    @Query("""
            select e from Exercise e
            join fetch e.lesson l
            join fetch l.section s
            where s.course.id = :courseId and l.status = :lessonStatus
            order by s.ordering asc, l.ordering asc, e.ordering asc
            """)
    List<Exercise> findAllByCourseIdAndLessonStatus(@Param("courseId") UUID courseId,
                                                    @Param("lessonStatus") ContentStatus lessonStatus);

    @Query("""
            select e from Exercise e
            join fetch e.lesson l
            join fetch l.section s
            join fetch s.course c
            where c.id = :courseId and l.status = :lessonStatus and e.exerciseType not in :excludedTypes
            order by s.ordering asc, l.ordering asc, e.ordering asc
            """)
    List<Exercise> findAllByCourseIdAndLessonStatusExcludingTypes(
            @Param("courseId") UUID courseId,
            @Param("lessonStatus") ContentStatus lessonStatus,
            @Param("excludedTypes") Collection<ExerciseType> excludedTypes);

    /** Exercises of every approved lesson in a section, except mock/final tests, ordered by lesson then exercise. */
    default List<Exercise> findBySectionIdOrdered(UUID sectionId) {
        return findBySectionIdExcludingTypes(sectionId, ExerciseType.TEST_TYPES, ContentStatus.APPROVED);
    }

    @Query("""
            select e from Exercise e
            join fetch e.lesson l
            join fetch l.section s
            where s.id = :sectionId and l.status = :approvedStatus and e.exerciseType not in :excludedTypes
            order by l.ordering asc, e.ordering asc
            """)
    List<Exercise> findBySectionIdExcludingTypes(@Param("sectionId") UUID sectionId,
                                                 @Param("excludedTypes") Collection<ExerciseType> excludedTypes,
                                                 @Param("approvedStatus") ContentStatus approvedStatus);

    default List<Exercise> findBySectionIdAndType(UUID sectionId, ExerciseType exerciseType) {
        return findBySectionIdAndTypeAndLessonStatus(sectionId, exerciseType, ContentStatus.APPROVED);
    }

    @Query("""
            select e from Exercise e
            join fetch e.lesson l
            join fetch l.section s
            where s.id = :sectionId and l.status = :approvedStatus and e.exerciseType = :exerciseType
            order by l.ordering asc, e.ordering asc
            """)
    List<Exercise> findBySectionIdAndTypeAndLessonStatus(@Param("sectionId") UUID sectionId,
                                                         @Param("exerciseType") ExerciseType exerciseType,
                                                         @Param("approvedStatus") ContentStatus approvedStatus);

    default List<Exercise> findByCourseIdAndType(UUID courseId, ExerciseType exerciseType) {
        return findByCourseIdAndTypeAndLessonStatus(courseId, exerciseType, ContentStatus.APPROVED);
    }

    @Query("""
            select e from Exercise e
            join fetch e.lesson l
            join fetch l.section s
            where s.course.id = :courseId and l.status = :approvedStatus and e.exerciseType = :exerciseType
            order by s.ordering asc, l.ordering asc, e.ordering asc
            """)
    List<Exercise> findByCourseIdAndTypeAndLessonStatus(@Param("courseId") UUID courseId,
                                                        @Param("exerciseType") ExerciseType exerciseType,
                                                        @Param("approvedStatus") ContentStatus approvedStatus);

    @Query("""
            select e from Exercise e
            join fetch e.lesson l
            join fetch l.section s
            where s.course.id = :courseId and e.exerciseType = :exerciseType
            order by s.ordering asc, l.ordering asc, e.ordering asc
            """)
    List<Exercise> findAllByCourseIdAndExerciseType(
            @Param("courseId") UUID courseId,
            @Param("exerciseType") ExerciseType exerciseType);

    @Query("""
            select count(e) > 0 from Exercise e
            join e.lesson l
            where l.section.id = :sectionId and e.exerciseType = :exerciseType
            """)
    boolean existsBySectionIdAndExerciseType(
            @Param("sectionId") UUID sectionId,
            @Param("exerciseType") ExerciseType exerciseType);

    @Query("""
            select e.lesson.id as lessonId, count(e) as total
            from Exercise e
            where e.lesson.id in :lessonIds and e.exerciseType <> :excludedType
            group by e.lesson.id
            """)
    List<LessonExerciseCount> countByLessonIdsExcludingType(
            @Param("lessonIds") Collection<UUID> lessonIds,
            @Param("excludedType") ExerciseType excludedType);

    /**
     * Exercises that count towards course progress: inside an approved lesson of one of the courses,
     * with at least one question, and not a mock or final test.
     */
    default List<CountableExercise> findCountableByCourseIds(Collection<UUID> courseIds) {
        return findCountableByCourseIdsExcludingTypes(courseIds, ExerciseType.TEST_TYPES, ContentStatus.APPROVED);
    }

    @Query("""
            select e.id as exerciseId, l.id as lessonId, s.id as sectionId, s.course.id as courseId
            from Exercise e
            join e.lesson l
            join l.section s
            where s.course.id in :courseIds
              and l.status = :approvedStatus
              and e.exerciseType not in :excludedTypes
              and exists (select q.id from Question q where q.exercise = e)
            """)
    List<CountableExercise> findCountableByCourseIdsExcludingTypes(@Param("courseIds") Collection<UUID> courseIds,
                                                                   @Param("excludedTypes") Collection<ExerciseType> excludedTypes,
                                                                   @Param("approvedStatus") ContentStatus approvedStatus);

    interface CountableExercise {
        UUID getExerciseId();

        UUID getLessonId();

        UUID getSectionId();

        UUID getCourseId();
    }

    interface SectionExerciseCount {
        UUID getSectionId();

        long getTotal();
    }

    /** Exercises of one type per section of a course, in approved lessons (e.g. the mock tests of each section). */
    @Query("""
            select l.section.id as sectionId, count(e) as total
            from Exercise e join e.lesson l
            where l.section.course.id = :courseId and e.exerciseType = :type and l.status = :status
            group by l.section.id
            """)
    List<SectionExerciseCount> countByCourseSectionsAndType(@Param("courseId") UUID courseId,
                                                            @Param("type") ExerciseType type,
                                                            @Param("status") ContentStatus status);

    /** A practice prompt of a band section tagged with a KG Topic (exercises.content.topic). */
    interface TopicPromptRow {
        UUID getExerciseId();

        String getTitle();

        String getTopicId();

        java.math.BigDecimal getBandMin();

        java.math.BigDecimal getBandMax();
    }

    @Query(value = """
            select e.id as exerciseId, e.title as title, e.content ->> 'topic' as topicId,
                   s.band_min as bandMin, s.band_max as bandMax
            from exercises e
            join lessons l on l.id = e.lesson_id
            join sections s on s.id = l.section_id
            join courses c on c.id = s.course_id
            where e.skill_type::text = :skill and e.exercise_type::text = 'PRACTICE'
              and e.content ->> 'topic' is not null and s.band_min is not null
              and l.status = 'APPROVED' and c.is_active and c.published_at is not null
            order by s.band_min, e.ordering
            """, nativeQuery = true)
    List<TopicPromptRow> findTopicPrompts(@Param("skill") String skill);

    @Query("""
            select e from Exercise e
            join fetch e.lesson l
            join fetch l.section s
            join fetch s.course c
            where e.dueAt is not null
              and e.dueAt > :from
              and e.dueAt <= :to
              and l.status = :approvedStatus
              and c.status = :approvedStatus
              and c.isActive = true
              and c.publishedAt is not null
            """)
    List<Exercise> findDueInWindow(@Param("from") LocalDateTime from,
                                   @Param("to") LocalDateTime to,
                                   @Param("approvedStatus") ContentStatus approvedStatus);
}
