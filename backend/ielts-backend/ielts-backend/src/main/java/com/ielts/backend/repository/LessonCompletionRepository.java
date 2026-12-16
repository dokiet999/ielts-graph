package com.ielts.backend.repository;

import com.ielts.backend.entity.LessonCompletion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LessonCompletionRepository extends JpaRepository<LessonCompletion, UUID> {

    boolean existsByUserIdAndLessonId(UUID userId, UUID lessonId);

    Optional<LessonCompletion> findByUserIdAndLessonId(UUID userId, UUID lessonId);

    void deleteByUserIdAndLessonId(UUID userId, UUID lessonId);

    @Query("""
            select lc.lessonId from LessonCompletion lc
            join Lesson l on l.id = lc.lessonId
            where lc.userId = :userId and l.section.course.id = :courseId
            """)
    List<UUID> findCompletedLessonIdsByUserIdAndCourseId(@Param("userId") UUID userId,
                                                         @Param("courseId") UUID courseId);
}
