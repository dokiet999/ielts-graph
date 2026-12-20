package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.TeacherExerciseRequest;
import com.ielts.backend.dto.response.TeacherExerciseDetailResponse;
import com.ielts.backend.dto.response.TeacherLessonExercisesResponse;
import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ConflictException;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.LessonRepository;
import com.ielts.backend.repository.QuestionGroupRepository;
import com.ielts.backend.repository.QuestionOptionRepository;
import com.ielts.backend.repository.QuestionRepository;
import com.ielts.backend.repository.SectionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeacherSectionFinalTestAuthoringTest {

    @Mock
    UserRepository userRepository;
    @Mock
    SectionRepository sectionRepository;
    @Mock
    LessonRepository lessonRepository;
    @Mock
    ExerciseRepository exerciseRepository;
    @Mock
    QuestionGroupRepository questionGroupRepository;
    @Mock
    QuestionRepository questionRepository;
    @Mock
    QuestionOptionRepository questionOptionRepository;
    @Mock
    UserSubmissionRepository userSubmissionRepository;

    @InjectMocks
    TeacherExerciseServiceImpl service;

    @Test
    void createSectionFinalTest_onEmptySection_autoCreatesHostLessonAndSavesFinalTest() {
        UUID teacherId = UUID.randomUUID();
        UUID courseId = UUID.randomUUID();
        UUID sectionId = UUID.randomUUID();
        UUID hostLessonId = UUID.randomUUID();
        UUID ftId = UUID.randomUUID();

        Users teacher = Users.builder().id(teacherId).username("teacher1").role(Role.TEACHER).build();
        Course course = Course.builder()
                .id(courseId)
                .title("Speaking Course")
                .teacher(teacher)
                .status(ContentStatus.APPROVED)
                .build();
        Section section = Section.builder().id(sectionId).course(course).title("Band dưới 4.0").build();

        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(teacher));
        when(sectionRepository.findByIdWithCourse(sectionId)).thenReturn(Optional.of(section));
        when(exerciseRepository.existsBySectionIdAndExerciseType(sectionId, ExerciseType.FINAL_TEST))
                .thenReturn(false);
        when(lessonRepository.findBySectionIdOrderByOrderingAsc(sectionId)).thenReturn(List.of());
        when(lessonRepository.saveAndFlush(any(Lesson.class))).thenAnswer(inv -> {
            Lesson l = inv.getArgument(0);
            l.setId(hostLessonId);
            return l;
        });
        when(exerciseRepository.findMaxOrderingByLessonId(hostLessonId)).thenReturn(0);
        when(exerciseRepository.saveAndFlush(any(Exercise.class))).thenAnswer(inv -> {
            Exercise e = inv.getArgument(0);
            e.setId(ftId);
            return e;
        });
        when(questionGroupRepository.findByExerciseIdOrderByOrderingAsc(ftId)).thenReturn(List.of());
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(ftId)).thenReturn(List.of());
        when(userSubmissionRepository.countByExerciseId(ftId)).thenReturn(0L);

        TeacherExerciseRequest req = new TeacherExerciseRequest();
        req.setTitle("Speaking Final Test - Chương 1");
        req.setSkillType(SkillType.SPEAKING);
        req.setExerciseType(ExerciseType.FINAL_TEST);
        req.setPassingScore(null);

        TeacherExerciseDetailResponse resp = service.createSectionFinalTest(sectionId, "teacher1", req);

        assertThat(resp.getId()).isEqualTo(ftId);
        assertThat(resp.getLessonId()).isEqualTo(hostLessonId);
        assertThat(resp.getExerciseType()).isEqualTo(ExerciseType.FINAL_TEST);
        assertThat(resp.getSkillType()).isEqualTo(SkillType.SPEAKING);
        assertThat(resp.getTimeLimit()).isEqualTo(180);
        assertThat(resp.getPassingScore()).isEqualByComparingTo(BigDecimal.valueOf(6.0));

        ArgumentCaptor<Lesson> lessonCaptor = ArgumentCaptor.forClass(Lesson.class);
        verify(lessonRepository).saveAndFlush(lessonCaptor.capture());
        assertThat(lessonCaptor.getValue().getStatus()).isEqualTo(ContentStatus.APPROVED);
        assertThat(lessonCaptor.getValue().getSection()).isSameAs(section);
    }

    @Test
    void createSectionFinalTest_whenSectionAlreadyHasFinalTest_throwsConflict() {
        UUID teacherId = UUID.randomUUID();
        UUID sectionId = UUID.randomUUID();
        Users teacher = Users.builder().id(teacherId).username("teacher1").role(Role.TEACHER).build();
        Course course = Course.builder()
                .id(UUID.randomUUID())
                .teacher(teacher)
                .status(ContentStatus.APPROVED)
                .build();
        Section section = Section.builder().id(sectionId).course(course).build();

        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(teacher));
        when(sectionRepository.findByIdWithCourse(sectionId)).thenReturn(Optional.of(section));
        when(exerciseRepository.existsBySectionIdAndExerciseType(sectionId, ExerciseType.FINAL_TEST))
                .thenReturn(true);

        TeacherExerciseRequest req = new TeacherExerciseRequest();
        req.setTitle("Duplicate FT");
        req.setSkillType(SkillType.SPEAKING);
        req.setExerciseType(ExerciseType.FINAL_TEST);

        assertThatThrownBy(() -> service.createSectionFinalTest(sectionId, "teacher1", req))
                .isInstanceOf(ConflictException.class)
                .satisfies(ex -> assertThat(((ConflictException) ex).getCode())
                        .isEqualTo("FINAL_TEST_ALREADY_EXISTS"));
    }

    @Test
    void createExercise_rejectsFinalTestType_andGetLessonExercises_excludesFinalTest() {
        UUID teacherId = UUID.randomUUID();
        UUID lessonId = UUID.randomUUID();
        Users teacher = Users.builder().id(teacherId).username("teacher1").role(Role.TEACHER).build();
        Course course = Course.builder()
                .id(UUID.randomUUID())
                .title("Speaking Course")
                .teacher(teacher)
                .status(ContentStatus.APPROVED)
                .build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).title("Sec 1").build();
        Lesson lesson = Lesson.builder()
                .id(lessonId)
                .section(section)
                .title("Lesson 1")
                .status(ContentStatus.APPROVED)
                .build();

        TeacherExerciseRequest ftReq = new TeacherExerciseRequest();
        ftReq.setTitle("Should Fail");
        ftReq.setSkillType(SkillType.SPEAKING);
        ftReq.setExerciseType(ExerciseType.FINAL_TEST);

        assertThatThrownBy(() -> service.createExercise(lessonId, "teacher1", ftReq))
                .isInstanceOf(BadRequestException.class)
                .satisfies(ex -> assertThat(((BadRequestException) ex).getCode())
                        .isEqualTo("USE_FINAL_TEST_ENDPOINT"));

        Exercise practiceEx = Exercise.builder()
                .id(UUID.randomUUID())
                .lesson(lesson)
                .title("Practice 1")
                .exerciseType(ExerciseType.PRACTICE)
                .skillType(SkillType.SPEAKING)
                .ordering(1)
                .build();
        Exercise finalTestEx = Exercise.builder()
                .id(UUID.randomUUID())
                .lesson(lesson)
                .title("Final Test 1")
                .exerciseType(ExerciseType.FINAL_TEST)
                .skillType(SkillType.SPEAKING)
                .ordering(2)
                .build();

        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(teacher));
        when(lessonRepository.findByIdWithSectionAndCourse(lessonId)).thenReturn(Optional.of(lesson));
        when(exerciseRepository.findByLessonIdOrderByOrderingAsc(lessonId))
                .thenReturn(List.of(practiceEx, finalTestEx));
        when(questionRepository.summarizeByExerciseIds(anyList())).thenReturn(List.of());
        when(userSubmissionRepository.countByExerciseIds(anyList())).thenReturn(List.of());

        TeacherLessonExercisesResponse resp = service.getLessonExercises(lessonId, "teacher1");
        assertThat(resp.getExercises()).hasSize(1);
        assertThat(resp.getExercises().get(0).getTitle()).isEqualTo("Practice 1");
    }

    @Test
    void updateExercise_onFinalTestWithNullTimeLimit_preservesExistingPositiveTimeLimit() {
        UUID teacherId = UUID.randomUUID();
        UUID ftId = UUID.randomUUID();
        Users teacher = Users.builder().id(teacherId).username("teacher1").role(Role.TEACHER).build();
        Course course = Course.builder()
                .id(UUID.randomUUID())
                .title("Speaking Course")
                .teacher(teacher)
                .status(ContentStatus.APPROVED)
                .build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).title("Sec 1").build();
        Lesson lesson = Lesson.builder()
                .id(UUID.randomUUID())
                .section(section)
                .title("Host Lesson")
                .status(ContentStatus.APPROVED)
                .build();
        Exercise existing = Exercise.builder()
                .id(ftId)
                .lesson(lesson)
                .title("Speaking Final Test")
                .exerciseType(ExerciseType.FINAL_TEST)
                .skillType(SkillType.SPEAKING)
                .timeLimit(300)
                .maxAttempts(1)
                .passingScore(BigDecimal.valueOf(6.0))
                .ordering(1)
                .build();

        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(teacher));
        when(exerciseRepository.findByIdWithFullHierarchy(ftId)).thenReturn(Optional.of(existing));
        when(userSubmissionRepository.existsByExerciseId(ftId)).thenReturn(false);
        when(exerciseRepository.saveAndFlush(existing)).thenReturn(existing);
        when(questionGroupRepository.findByExerciseIdOrderByOrderingAsc(ftId)).thenReturn(List.of());
        when(questionRepository.findByExerciseIdOrderByOrderingAsc(ftId)).thenReturn(List.of());
        when(userSubmissionRepository.countByExerciseId(ftId)).thenReturn(0L);

        TeacherExerciseRequest req = new TeacherExerciseRequest();
        req.setTitle("Speaking Final Test Updated");
        req.setSkillType(SkillType.SPEAKING);
        req.setExerciseType(ExerciseType.FINAL_TEST);
        req.setTimeLimit(null);

        TeacherExerciseDetailResponse resp = service.updateExercise(ftId, "teacher1", req);

        assertThat(existing.getTimeLimit()).isEqualTo(300);
        assertThat(resp.getTimeLimit()).isEqualTo(300);
    }
}
