package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.TeacherLessonRequest;
import com.ielts.backend.dto.response.AdminCourseDetailResponse.AdminLessonResponse;
import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.ExerciseType;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.repository.CategoryRepository;
import com.ielts.backend.repository.CourseRepository;
import com.ielts.backend.repository.EnrollmentRepository;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.LessonRepository;
import com.ielts.backend.repository.SectionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.ContentReviewService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeacherCourseManagementFinalTestHostTest {

    @Mock
    UserRepository userRepository;
    @Mock
    CategoryRepository categoryRepository;
    @Mock
    CourseRepository courseRepository;
    @Mock
    SectionRepository sectionRepository;
    @Mock
    LessonRepository lessonRepository;
    @Mock
    ExerciseRepository exerciseRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    UserSubmissionRepository userSubmissionRepository;
    @Mock
    ContentReviewService contentReviewService;

    @InjectMocks
    TeacherCourseManagementServiceImpl service;

    @Test
    void deleteLesson_rehomesHostedFinalTestToAnotherLessonInSection() {
        Users teacher = Users.builder().id(UUID.randomUUID()).username("teacher1").role(Role.TEACHER).build();
        Course course = Course.builder().id(UUID.randomUUID()).teacher(teacher).status(ContentStatus.APPROVED).build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).title("Sec 1").build();
        Lesson draftLesson = Lesson.builder()
                .id(UUID.randomUUID()).section(section).title("Lesson 1").status(ContentStatus.DRAFT).build();
        Lesson otherApproved = Lesson.builder()
                .id(UUID.randomUUID()).section(section).title("Lesson 2").status(ContentStatus.APPROVED).build();
        Exercise finalTest = Exercise.builder()
                .id(UUID.randomUUID())
                .lesson(draftLesson)
                .title("Final Test")
                .exerciseType(ExerciseType.FINAL_TEST)
                .skillType(SkillType.SPEAKING)
                .ordering(1)
                .build();

        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(teacher));
        when(lessonRepository.findByIdWithSectionAndCourse(draftLesson.getId())).thenReturn(Optional.of(draftLesson));
        when(userSubmissionRepository.existsByLessonId(draftLesson.getId())).thenReturn(false);
        when(exerciseRepository.findByLessonIdAndExerciseType(draftLesson.getId(), ExerciseType.FINAL_TEST))
                .thenReturn(List.of(finalTest));
        when(lessonRepository.findBySectionIdOrderByOrderingAsc(section.getId()))
                .thenReturn(List.of(draftLesson, otherApproved));
        when(exerciseRepository.findMaxOrderingByLessonId(otherApproved.getId())).thenReturn(2);

        service.deleteLesson(draftLesson.getId(), "teacher1");

        assertThat(finalTest.getLesson()).isSameAs(otherApproved);
        assertThat(finalTest.getOrdering()).isEqualTo(3);
        verify(exerciseRepository).saveAndFlush(finalTest);
        verify(lessonRepository).delete(draftLesson);
    }

    @Test
    void deleteLesson_onSoleUserDraftLesson_autoCreatesHostLessonAndMovesFinalTest() {
        Users teacher = Users.builder().id(UUID.randomUUID()).username("teacher1").role(Role.TEACHER).build();
        Course course = Course.builder().id(UUID.randomUUID()).teacher(teacher).status(ContentStatus.APPROVED).build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).title("Sec 1").build();
        Lesson soleDraftLesson = Lesson.builder()
                .id(UUID.randomUUID()).section(section).title("User Lesson").status(ContentStatus.DRAFT).build();
        Exercise finalTest = Exercise.builder()
                .id(UUID.randomUUID())
                .lesson(soleDraftLesson)
                .title("Final Test")
                .exerciseType(ExerciseType.FINAL_TEST)
                .skillType(SkillType.SPEAKING)
                .ordering(1)
                .build();
        UUID newHostId = UUID.randomUUID();

        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(teacher));
        when(lessonRepository.findByIdWithSectionAndCourse(soleDraftLesson.getId()))
                .thenReturn(Optional.of(soleDraftLesson));
        when(userSubmissionRepository.existsByLessonId(soleDraftLesson.getId())).thenReturn(false);
        when(exerciseRepository.findByLessonIdAndExerciseType(soleDraftLesson.getId(), ExerciseType.FINAL_TEST))
                .thenReturn(List.of(finalTest));
        when(lessonRepository.findBySectionIdOrderByOrderingAsc(section.getId()))
                .thenReturn(List.of(soleDraftLesson));
        when(lessonRepository.saveAndFlush(any(Lesson.class))).thenAnswer(inv -> {
            Lesson created = inv.getArgument(0);
            created.setId(newHostId);
            return created;
        });
        when(exerciseRepository.findMaxOrderingByLessonId(newHostId)).thenReturn(0);

        service.deleteLesson(soleDraftLesson.getId(), "teacher1");

        ArgumentCaptor<Lesson> hostCaptor = ArgumentCaptor.forClass(Lesson.class);
        verify(lessonRepository).saveAndFlush(hostCaptor.capture());
        Lesson createdHost = hostCaptor.getValue();
        assertThat(createdHost.getTitle()).isEqualTo("Bài kiểm tra cuối chương");
        assertThat(createdHost.getStatus()).isEqualTo(ContentStatus.APPROVED);
        assertThat(finalTest.getLesson()).isSameAs(createdHost);
        verify(exerciseRepository).saveAndFlush(finalTest);
        verify(lessonRepository).delete(soleDraftLesson);
    }

    @Test
    void updateLesson_onApprovedLesson_rehomesFinalTestToOtherApprovedLessonAndExcludesFromExerciseCount() {
        Users teacher = Users.builder().id(UUID.randomUUID()).username("teacher1").role(Role.TEACHER).build();
        Course course = Course.builder().id(UUID.randomUUID()).teacher(teacher).status(ContentStatus.APPROVED).build();
        Section section = Section.builder().id(UUID.randomUUID()).course(course).title("Sec 1").build();
        Lesson lesson1 = Lesson.builder()
                .id(UUID.randomUUID()).section(section).title("Old Title").lessonType("DOCUMENT")
                .status(ContentStatus.APPROVED).build();
        Lesson lesson2 = Lesson.builder()
                .id(UUID.randomUUID()).section(section).title("Lesson 2").lessonType("DOCUMENT")
                .status(ContentStatus.APPROVED).build();
        Exercise finalTest = Exercise.builder()
                .id(UUID.randomUUID())
                .lesson(lesson1)
                .title("Final Test")
                .exerciseType(ExerciseType.FINAL_TEST)
                .skillType(SkillType.SPEAKING)
                .ordering(1)
                .build();

        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(teacher));
        when(lessonRepository.findByIdWithSectionAndCourse(lesson1.getId())).thenReturn(Optional.of(lesson1));
        when(exerciseRepository.findByLessonIdAndExerciseType(lesson1.getId(), ExerciseType.FINAL_TEST))
                .thenReturn(List.of(finalTest));
        when(lessonRepository.findBySectionIdOrderByOrderingAsc(section.getId()))
                .thenReturn(List.of(lesson1, lesson2));
        when(exerciseRepository.findMaxOrderingByLessonId(lesson2.getId())).thenReturn(1);
        when(lessonRepository.saveAndFlush(lesson1)).thenReturn(lesson1);
        when(exerciseRepository.countByLessonIdAndExerciseTypeNot(lesson1.getId(), ExerciseType.FINAL_TEST))
                .thenReturn(3L);

        TeacherLessonRequest req = new TeacherLessonRequest();
        req.setTitle("Updated Title");
        req.setLessonType("DOCUMENT");

        AdminLessonResponse resp = service.updateLesson(lesson1.getId(), "teacher1", req);

        assertThat(finalTest.getLesson()).isSameAs(lesson2);
        assertThat(finalTest.getOrdering()).isEqualTo(2);
        verify(exerciseRepository).saveAndFlush(finalTest);
        verify(contentReviewService).resetLessonToDraftAfterEdit(lesson1);
        assertThat(resp.getExerciseCount()).isEqualTo(3);
    }
}
