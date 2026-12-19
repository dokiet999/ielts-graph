package com.ielts.backend.service.implement;

import com.ielts.backend.dto.response.ExerciseSummaryResponse;
import com.ielts.backend.dto.response.FinalTestSessionDto;
import com.ielts.backend.dto.response.FinalTestStatusResponse;
import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.FinalTestGrant;
import com.ielts.backend.entity.FinalTestSession;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.Role;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.mapper.LessonMapper;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.FinalTestGrantRepository;
import com.ielts.backend.repository.FinalTestSessionRepository;
import com.ielts.backend.repository.LessonCompletionRepository;
import com.ielts.backend.repository.LessonRepository;
import com.ielts.backend.repository.SectionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.CourseAccessService;
import com.ielts.backend.service.finaltest.FinalTestGuard;
import com.ielts.backend.service.progress.ExerciseStats;
import com.ielts.backend.service.progress.LearningProgressReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LessonServiceFinalTestGrantTest {

    @Mock
    LessonRepository lessonRepository;
    @Mock
    LessonCompletionRepository lessonCompletionRepository;
    @Mock
    SectionRepository sectionRepository;
    @Mock
    ExerciseRepository exerciseRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    UserSubmissionRepository userSubmissionRepository;
    @Mock
    FinalTestGrantRepository finalTestGrantRepository;
    @Mock
    FinalTestSessionRepository finalTestSessionRepository;
    @Mock
    CourseAccessService courseAccessService;
    @Mock
    LearningProgressReader progressReader;
    @Mock
    LessonMapper lessonMapper;

    @InjectMocks
    LessonServiceImpl lessonService;

    @Test
    void sectionWithoutOwnFinalTest_returnsNullExerciseAndCannotStart_evenWhenAnotherSectionHasFinalTest() {
        UUID courseId = UUID.randomUUID();
        UUID emptySectionId = UUID.randomUUID();
        Course course = Course.builder().id(courseId).title("Speaking Course").build();
        Section emptySection = Section.builder().id(emptySectionId).course(course).build();

        when(sectionRepository.findByIdWithCourse(emptySectionId)).thenReturn(Optional.of(emptySection));
        when(exerciseRepository.findBySectionIdAndType(emptySectionId, ExerciseType.FINAL_TEST))
                .thenReturn(List.of());

        FinalTestStatusResponse status = lessonService.getSectionFinalTest(emptySectionId, "student1");
        assertThat(status.getExercise()).isNull();
        assertThat(status.isUnlocked()).isFalse();
        assertThat(status.isGrantExpired()).isFalse();

        assertThatThrownBy(() -> lessonService.startSectionFinalTest(emptySectionId, "student1"))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(exerciseRepository, never()).findByCourseIdAndType(any(), any());
    }

    @Test
    void sectionWithOwnFinalTest_unlocksAndStartsOnlyWithGrantOnThatSection() {
        UUID courseId = UUID.randomUUID();
        UUID sectionId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID ftId = UUID.randomUUID();

        Course course = Course.builder().id(courseId).title("Speaking Course").build();
        Section section = Section.builder().id(sectionId).course(course).build();
        Users student = Users.builder().id(userId).username("student1").role(Role.STUDENT).build();
        Exercise ownFt = Exercise.builder()
                .id(ftId)
                .title("Speaking Final Test")
                .exerciseType(ExerciseType.FINAL_TEST)
                .timeLimit(180)
                .build();
        FinalTestGrant grant = FinalTestGrant.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .sectionId(sectionId)
                .deadlineDays(7)
                .unlockedAt(LocalDateTime.now().minusMinutes(5))
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        when(sectionRepository.findByIdWithCourse(sectionId)).thenReturn(Optional.of(section));
        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(student));
        when(exerciseRepository.findBySectionIdAndType(sectionId, ExerciseType.FINAL_TEST))
                .thenReturn(List.of(ownFt));
        when(finalTestSessionRepository.findFirstByUserIdAndExerciseIdAndSubmittedAtIsNullOrderByStartedAtDesc(userId, ftId))
                .thenReturn(Optional.empty());
        when(progressReader.exerciseStats(anyList(), eq(userId))).thenReturn(Map.of());
        when(lessonMapper.toExerciseSummary(eq(ownFt), any(ExerciseStats.class)))
                .thenReturn(ExerciseSummaryResponse.builder().id(ftId).build());

        // Without grant on this exact section -> locked and cannot start
        when(finalTestGrantRepository.findByUserIdAndSectionId(userId, sectionId)).thenReturn(Optional.empty());
        assertThat(lessonService.getSectionFinalTest(sectionId, "student1").isUnlocked()).isFalse();
        assertThatThrownBy(() -> lessonService.startSectionFinalTest(sectionId, "student1"))
                .isInstanceOf(ForbiddenException.class);

        // With valid grant on this exact section -> unlocked and starts with sectionId
        when(finalTestGrantRepository.findByUserIdAndSectionId(userId, sectionId)).thenReturn(Optional.of(grant));
        ArgumentCaptor<FinalTestSession> sessionCaptor = ArgumentCaptor.forClass(FinalTestSession.class);
        when(finalTestSessionRepository.saveAndFlush(sessionCaptor.capture()))
                .thenAnswer(inv -> {
                    FinalTestSession s = inv.getArgument(0);
                    s.setId(UUID.randomUUID());
                    return s;
                });

        assertThat(lessonService.getSectionFinalTest(sectionId, "student1").isUnlocked()).isTrue();
        FinalTestSessionDto started = lessonService.startSectionFinalTest(sectionId, "student1");
        assertThat(started.getExerciseId()).isEqualTo(ftId);
        assertThat(started.getRemainingSeconds()).isEqualTo(180);
        assertThat(sessionCaptor.getValue().getSectionId()).isEqualTo(sectionId);
    }

    @Test
    void finalTestGuard_checkCanOpen_requiresValidGrantOnExerciseSection() {
        FinalTestGrantRepository grantRepo = mock(FinalTestGrantRepository.class);
        FinalTestSessionRepository sessionRepo = mock(FinalTestSessionRepository.class);
        CourseAccessService accessService = mock(CourseAccessService.class);
        FinalTestGuard guard = new FinalTestGuard(grantRepo, sessionRepo, accessService);

        UUID userId = UUID.randomUUID();
        UUID sectionId = UUID.randomUUID();
        Users student = Users.builder().id(userId).username("student1").role(Role.STUDENT).build();
        Section section = Section.builder().id(sectionId).course(Course.builder().id(UUID.randomUUID()).build()).build();
        Lesson lesson = Lesson.builder().id(UUID.randomUUID()).section(section).build();
        Exercise finalTest = Exercise.builder().id(UUID.randomUUID()).exerciseType(ExerciseType.FINAL_TEST).lesson(lesson).build();

        when(grantRepo.findByUserIdAndSectionId(userId, sectionId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> guard.checkCanOpen(finalTest, student))
                .isInstanceOf(ForbiddenException.class)
                .satisfies(ex -> assertThat(((ForbiddenException) ex).getCode()).isEqualTo(FinalTestGuard.NOT_UNLOCKED));

        when(grantRepo.findByUserIdAndSectionId(userId, sectionId)).thenReturn(Optional.of(
                FinalTestGrant.builder().userId(userId).sectionId(sectionId)
                        .expiresAt(LocalDateTime.now().minusMinutes(1)).build()));
        assertThatThrownBy(() -> guard.checkCanOpen(finalTest, student))
                .isInstanceOf(ForbiddenException.class)
                .satisfies(ex -> assertThat(((ForbiddenException) ex).getCode()).isEqualTo(FinalTestGuard.NOT_UNLOCKED));

        when(grantRepo.findByUserIdAndSectionId(userId, sectionId)).thenReturn(Optional.of(
                FinalTestGrant.builder().userId(userId).sectionId(sectionId)
                        .expiresAt(LocalDateTime.now().plusDays(1)).build()));
        guard.checkCanOpen(finalTest, student);

        verify(grantRepo, never()).countValidInCourse(any(), any(), any());
    }
}
