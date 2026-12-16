package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.SavePracticeItemRequest;
import com.ielts.backend.dto.request.UpdatePracticeItemRequest;
import com.ielts.backend.dto.response.KgRecommendationResponse;
import com.ielts.backend.dto.response.KgRecommendationResponse.NodeRef;
import com.ielts.backend.dto.response.KgRecommendationResponse.RecommendationItem;
import com.ielts.backend.dto.response.KgRecommendationResponse.RecommendationPath;
import com.ielts.backend.dto.response.PracticeItemResponse;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.LearnerPracticeItem;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.LearnerPracticeItemRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.KgRecommendationService;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.ErrorClassification;
import com.ielts.backend.service.kg.KgGraphClient.CriterionRow;
import com.ielts.backend.service.kg.KgGraphClient.LibraryResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.NodeRow;
import com.ielts.backend.service.kg.KgGraphClient.ResourceRow;
import com.ielts.backend.service.profile.PracticeHistory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PracticeItemServiceImplTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000021");
    private static final UUID SUBMISSION_ID = UUID.fromString("91000000-0000-0000-0000-000000000002");
    private static final UUID DRILL_EXERCISE = UUID.fromString("60000000-0000-0000-0000-000000000001");
    private static final UUID LESSON_EXERCISE = UUID.fromString("87efc488-04e4-5ca0-a6ca-7da19ef1560b");

    private LearnerPracticeItemRepository itemRepository;
    private UserRepository userRepository;
    private UserSubmissionRepository submissionRepository;
    private ExerciseRepository exerciseRepository;
    private KgRecommendationService kgRecommendationService;
    private KgGraphClient kgGraphClient;
    private PracticeHistory practiceHistory;
    private PracticeItemServiceImpl service;
    private Users student;

    @BeforeEach
    void setUp() {
        itemRepository = mock(LearnerPracticeItemRepository.class);
        userRepository = mock(UserRepository.class);
        submissionRepository = mock(UserSubmissionRepository.class);
        exerciseRepository = mock(ExerciseRepository.class);
        kgRecommendationService = mock(KgRecommendationService.class);
        kgGraphClient = mock(KgGraphClient.class);
        practiceHistory = mock(PracticeHistory.class);
        service = new PracticeItemServiceImpl(itemRepository, userRepository, submissionRepository,
                exerciseRepository, kgRecommendationService, kgGraphClient, practiceHistory);

        student = Users.builder().id(USER_ID).username("student_profile").role(Role.STUDENT).build();
        when(userRepository.findByUsername("student_profile")).thenReturn(Optional.of(student));
        when(exerciseRepository.existsById(any())).thenReturn(true);
        when(itemRepository.findByUserIdAndResourceId(any(), anyString())).thenReturn(Optional.empty());
        when(itemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static NodeRef node(String id) {
        return NodeRef.builder().id(id).nameVi(id + " vi").nameEn(id + " en").build();
    }

    private static RecommendationItem rec(String resourceId, String kind, UUID exerciseId, String errorId) {
        return RecommendationItem.builder()
                .resourceId(resourceId)
                .nameVi(resourceId + " vi")
                .nameEn(resourceId + " en")
                .kind(kind)
                .sqlRef("exercises:" + exerciseId)
                .path(RecommendationPath.builder()
                        .errorType(node(errorId))
                        .subSkill(node("SUB_ARTICLE"))
                        .criterion(node("CRIT_W_GRA"))
                        .build())
                .build();
    }

    private UserSubmission gradedWriting(Map<String, Object> feedback, String overallBand) {
        UserSubmission submission = UserSubmission.builder()
                .id(SUBMISSION_ID)
                .user(student)
                .exercise(Exercise.builder().id(UUID.randomUUID()).skillType(SkillType.WRITING).build())
                .status(SubmissionStatus.GRADED)
                .aiStructuredFeedback(feedback)
                .aiScore(overallBand != null ? new BigDecimal(overallBand) : null)
                .build();
        when(submissionRepository.findByIdWithExerciseAndUser(SUBMISSION_ID)).thenReturn(Optional.of(submission));
        return submission;
    }

    private static Map<String, Object> feedbackWith(String... errorCodes) {
        List<Map<String, Object>> evidence = java.util.Arrays.stream(errorCodes)
                .map(code -> Map.<String, Object>of("quote", "q", "error_type", code))
                .toList();
        return Map.of("criteria", Map.of("CRIT_W_GRA", Map.of("band", 5, "evidence", evidence)));
    }

    @SuppressWarnings("unchecked")
    private List<LearnerPracticeItem> savedAll() {
        ArgumentCaptor<List<LearnerPracticeItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(itemRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    @Test
    void gradedAttempt_addsTheRecommendedResourcesOfItsErrors_withTheBandOfTheResultPage() {
        gradedWriting(feedbackWith("ERR_ARTICLE", "ERR_ARTICLE", "ERR_SVA"), "5.5");
        when(kgRecommendationService.getRecommendations("SKILL_W", "ERR_ARTICLE,ERR_SVA", "5", null,
                "student_profile")).thenReturn(KgRecommendationResponse.builder()
                .recommendations(List.of(
                        rec("RES_W_ARTICLE_01", "drill", DRILL_EXERCISE, "ERR_ARTICLE"),
                        rec("RES_LESSON_ARTICLE_01", "lesson", LESSON_EXERCISE, "ERR_ARTICLE")))
                .build());

        service.recordSubmissionSuggestions(SUBMISSION_ID);

        List<LearnerPracticeItem> saved = savedAll();
        assertThat(saved).extracting(LearnerPracticeItem::getResourceId)
                .containsExactly("RES_W_ARTICLE_01", "RES_LESSON_ARTICLE_01");
        LearnerPracticeItem drill = saved.get(0);
        assertThat(drill.getUserId()).isEqualTo(USER_ID);
        assertThat(drill.getExerciseId()).isEqualTo(DRILL_EXERCISE);
        assertThat(drill.getSkill()).isEqualTo("SKILL_W");
        assertThat(drill.getMode()).isEqualTo("REPAIR");
        assertThat(drill.getKind()).isEqualTo("drill");
        assertThat(drill.getSource()).isEqualTo("SUBMISSION");
        assertThat(drill.getSourceRef()).isEqualTo(SUBMISSION_ID);
        assertThat(drill.getStatus()).isEqualTo("SUGGESTED");
        assertThat(drill.getErrorType()).isEqualTo("ERR_ARTICLE");
        assertThat(drill.getSubSkillId()).isEqualTo("SUB_ARTICLE");
        assertThat(drill.getCriterionId()).isEqualTo("CRIT_W_GRA");
    }

    @Test
    void gradedAttempt_withoutErrors_addsNothing() {
        gradedWriting(feedbackWith(), "6.0");

        service.recordSubmissionSuggestions(SUBMISSION_ID);

        verify(kgRecommendationService, never()).getRecommendations(any(), any(), any(), any(), any());
        verify(itemRepository, never()).saveAll(anyList());
    }

    @Test
    void gradedAttempt_doneItemIsSuggestedAgain_hiddenItemStaysHidden() {
        gradedWriting(feedbackWith("ERR_ARTICLE"), "5.0");
        when(kgRecommendationService.getRecommendations(eq("SKILL_W"), eq("ERR_ARTICLE"), eq("5"), isNull(),
                eq("student_profile"))).thenReturn(KgRecommendationResponse.builder()
                .recommendations(List.of(
                        rec("RES_W_ARTICLE_01", "drill", DRILL_EXERCISE, "ERR_ARTICLE"),
                        rec("RES_LESSON_ARTICLE_01", "lesson", LESSON_EXERCISE, "ERR_ARTICLE")))
                .build());
        LearnerPracticeItem done = LearnerPracticeItem.builder().userId(USER_ID).resourceId("RES_W_ARTICLE_01")
                .status("DONE").attemptCount(1).build();
        LearnerPracticeItem hidden = LearnerPracticeItem.builder().userId(USER_ID)
                .resourceId("RES_LESSON_ARTICLE_01").status("DISMISSED").build();
        when(itemRepository.findByUserIdAndResourceId(USER_ID, "RES_W_ARTICLE_01")).thenReturn(Optional.of(done));
        when(itemRepository.findByUserIdAndResourceId(USER_ID, "RES_LESSON_ARTICLE_01"))
                .thenReturn(Optional.of(hidden));

        service.recordSubmissionSuggestions(SUBMISSION_ID);

        assertThat(savedAll()).extracting(LearnerPracticeItem::getStatus).containsExactly("SUGGESTED", "DISMISSED");
        assertThat(done.getAttemptCount()).isEqualTo(1);
    }

    @Test
    void gradedAttempt_skipsAResourceWhoseExerciseIsMissing() {
        gradedWriting(feedbackWith("ERR_ARTICLE"), "5.0");
        when(kgRecommendationService.getRecommendations(any(), any(), any(), any(), any()))
                .thenReturn(KgRecommendationResponse.builder()
                        .recommendations(List.of(rec("RES_W_ARTICLE_01", "drill", DRILL_EXERCISE, "ERR_ARTICLE")))
                        .build());
        when(exerciseRepository.existsById(DRILL_EXERCISE)).thenReturn(false);

        service.recordSubmissionSuggestions(SUBMISSION_ID);

        assertThat(savedAll()).isEmpty();
    }

    @Test
    void attemptOnASuggestedExercise_marksItDoneWithThePercentage() {
        LearnerPracticeItem item = LearnerPracticeItem.builder().userId(USER_ID).resourceId("RES_W_ARTICLE_01")
                .exerciseId(DRILL_EXERCISE).status("SUGGESTED").build();
        when(itemRepository.findByUserIdAndExerciseId(USER_ID, DRILL_EXERCISE)).thenReturn(List.of(item));
        UUID attempt = UUID.randomUUID();

        service.recordAttempt(USER_ID, DRILL_EXERCISE, attempt, new BigDecimal("3"), new BigDecimal("4"));

        assertThat(item.getStatus()).isEqualTo("DONE");
        assertThat(item.getAttemptCount()).isEqualTo(1);
        assertThat(item.getLastSubmissionId()).isEqualTo(attempt);
        assertThat(item.getLastPercentage()).isEqualByComparingTo("75.00");
        assertThat(item.getCompletedAt()).isNotNull();
    }

    @Test
    void save_readsTheResourceFromTheGraph_andKeepsTheErrorOnlyWhenTheResourceFixesIt() {
        when(kgGraphClient.findResource("RES_W_ARTICLE_01")).thenReturn(new ResourceRow("RES_W_ARTICLE_01",
                "Bài tập mạo từ cơ bản", "Basic articles", "drill", "exercises:" + DRILL_EXERCISE, "SKILL_W",
                List.of("ERR_ARTICLE")));
        when(kgGraphClient.classifyErrors("SKILL_W", List.of("ERR_ARTICLE")))
                .thenReturn(List.of(new ErrorClassification("ERR_ARTICLE", "Lỗi mạo từ", "Article", true)));

        PracticeItemResponse fixing = service.save("student_profile", SavePracticeItemRequest.builder()
                .resourceId("RES_W_ARTICLE_01").skill("SKILL_W").mode("REPAIR").errorType("ERR_ARTICLE")
                .reasonVi("Vì lỗi mạo từ lặp lại").build());
        PracticeItemResponse notFixing = service.save("student_profile", SavePracticeItemRequest.builder()
                .resourceId("RES_W_ARTICLE_01").skill("SKILL_W").mode("REPAIR").errorType("ERR_SVA").build());

        assertThat(fixing.getNameVi()).isEqualTo("Bài tập mạo từ cơ bản");
        assertThat(fixing.getExerciseId()).isEqualTo(DRILL_EXERCISE);
        assertThat(fixing.getSource()).isEqualTo("PERSONALIZATION");
        assertThat(fixing.getErrorType().getNameVi()).isEqualTo("Lỗi mạo từ");
        assertThat(fixing.getReasonVi()).isEqualTo("Vì lỗi mạo từ lặp lại");
        assertThat(notFixing.getErrorType()).isNull();
    }

    @Test
    void save_unknownResource_isNotFound_andResourceOfTheOtherSkill_isRejected() {
        when(kgGraphClient.findResource("RES_NOPE")).thenReturn(null);
        when(kgGraphClient.findResource("RES_P_SOUNDS_01")).thenReturn(new ResourceRow("RES_P_SOUNDS_01", null,
                null, "drill", "exercises:" + DRILL_EXERCISE, "SKILL_S", List.of()));

        assertThatThrownBy(() -> service.save("student_profile", SavePracticeItemRequest.builder()
                .resourceId("RES_NOPE").skill("SKILL_W").mode("BAND_UP").build()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.save("student_profile", SavePracticeItemRequest.builder()
                .resourceId("RES_P_SOUNDS_01").skill("SKILL_W").mode("BAND_UP").build()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void bringingBackAHiddenItem_restoresDoneWhenItWasPracticed() {
        UUID itemId = UUID.randomUUID();
        LearnerPracticeItem item = LearnerPracticeItem.builder().id(itemId).userId(USER_ID)
                .resourceId("RES_W_ARTICLE_01").status("DISMISSED").attemptCount(2).build();
        when(itemRepository.findByIdAndUserId(itemId, USER_ID)).thenReturn(Optional.of(item));

        PracticeItemResponse res = service.updateStatus("student_profile", itemId,
                new UpdatePracticeItemRequest("SUGGESTED"));

        assertThat(res.getStatus()).isEqualTo("DONE");
    }

    @Test
    void anotherLearnersItem_isNotFound() {
        UUID itemId = UUID.randomUUID();
        when(itemRepository.findByIdAndUserId(itemId, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatus("student_profile", itemId,
                new UpdatePracticeItemRequest("DISMISSED")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void aTeacherHasNoPracticeList() {
        when(userRepository.findByUsername("teacher_demo")).thenReturn(Optional.of(
                Users.builder().id(UUID.randomUUID()).username("teacher_demo").role(Role.TEACHER).build()));

        assertThatThrownBy(() -> service.list("teacher_demo", null)).isInstanceOf(ForbiddenException.class);
    }

    private static LibraryResourceRow libraryRow(String id, String kind, UUID exerciseId, String skill,
                                                 List<CriterionRow> criteria, List<String> targetSkills,
                                                 List<NodeRow> topics) {
        return new LibraryResourceRow(id, id + " vi", id + " en", kind, "exercises:" + exerciseId, skill,
                List.of(new NodeRow("SUB_ARTICLE", "Mạo từ", null), new NodeRow("SUB_ARTICLE", "Mạo từ", null)),
                criteria, targetSkills, List.of(6, 5, 5), topics, List.of());
    }

    @Test
    void library_listsTheResourcesWithAnExercise_withTheirSkillsAttemptsAndListedItem() {
        UUID topicExercise = UUID.randomUUID();
        UUID missingExercise = UUID.randomUUID();
        CriterionRow writingGra = new CriterionRow("CRIT_W_GRA", null, "Grammatical Range & Accuracy", "SKILL_W");
        CriterionRow speakingGra = new CriterionRow("CRIT_S_GRA", null, "Grammatical Range & Accuracy", "SKILL_S");
        when(kgGraphClient.findLibraryResources()).thenReturn(List.of(
                libraryRow("RES_W_ARTICLE_01", "drill", DRILL_EXERCISE, null,
                        List.of(writingGra, speakingGra, writingGra), List.of(), List.of()),
                libraryRow("RES_TOPIC_EDUCATION_DRILL_01", "drill", topicExercise, null, List.of(), List.of(),
                        List.of(new NodeRow("TOPIC_EDUCATION", "Giáo dục", "Education"))),
                libraryRow("RES_R_TFNG_01", "strategy", missingExercise, null, List.of(), List.of("SKILL_R"),
                        List.of())));
        when(exerciseRepository.findAllById(any())).thenReturn(List.of(
                Exercise.builder().id(DRILL_EXERCISE).build(), Exercise.builder().id(topicExercise).build()));
        when(practiceHistory.gradedAttempts(eq("student_profile"), any())).thenReturn(Map.of(DRILL_EXERCISE, 2));
        UUID listedId = UUID.randomUUID();
        when(itemRepository.findByUserIdOrderByCreatedAtDesc(USER_ID)).thenReturn(List.of(
                LearnerPracticeItem.builder().id(listedId).resourceId("RES_W_ARTICLE_01").status("DONE").build(),
                LearnerPracticeItem.builder().id(UUID.randomUUID()).resourceId("RES_TOPIC_EDUCATION_DRILL_01")
                        .status("DISMISSED").build()));

        var library = service.library("student_profile");

        assertThat(library).extracting(r -> r.getResourceId())
                .containsExactly("RES_W_ARTICLE_01", "RES_TOPIC_EDUCATION_DRILL_01");
        var article = library.get(0);
        assertThat(article.getSkills()).containsExactly("SKILL_W", "SKILL_S");
        assertThat(article.getCriteria()).extracting(c -> c.getId()).containsExactly("CRIT_S_GRA", "CRIT_W_GRA");
        assertThat(article.getSubSkills()).hasSize(1);
        assertThat(article.getBands()).containsExactly(5, 6);
        assertThat(article.getPracticedCount()).isEqualTo(2);
        assertThat(article.getPracticeItemId()).isEqualTo(listedId);
        var topic = library.get(1);
        // A topic word list helps both skills; a hidden item is not shown as suggested
        assertThat(topic.getSkills()).containsExactly("SKILL_W", "SKILL_S");
        assertThat(topic.getPracticeItemId()).isNull();
        assertThat(topic.getPracticedCount()).isZero();
    }

    @Test
    void skillsOf_takesTheSkillOfTheTargetedQuestionType() {
        assertThat(PracticeItemServiceImpl.skillsOf(libraryRow("RES_R_TFNG_01", "strategy", DRILL_EXERCISE, null,
                List.of(), List.of("SKILL_R"), List.of()))).containsExactly("SKILL_R");
        assertThat(PracticeItemServiceImpl.skillsOf(libraryRow("RES_P_SOUNDS_01", "drill", DRILL_EXERCISE,
                "SKILL_S", List.of(), List.of(), List.of()))).containsExactly("SKILL_S");
    }

    @Test
    void reportedErrors_areDistinctInFeedbackOrder() {
        assertThat(PracticeItemServiceImpl.reportedErrors(feedbackWith("ERR_SVA", "ERR_ARTICLE", "ERR_SVA")))
                .containsExactly("ERR_SVA", "ERR_ARTICLE");
        assertThat(PracticeItemServiceImpl.reportedErrors(null)).isEmpty();
        assertThat(PracticeItemServiceImpl.exerciseIdOf("exercises:" + DRILL_EXERCISE)).isEqualTo(DRILL_EXERCISE);
        assertThat(PracticeItemServiceImpl.exerciseIdOf("lessons:x")).isNull();
    }
}
