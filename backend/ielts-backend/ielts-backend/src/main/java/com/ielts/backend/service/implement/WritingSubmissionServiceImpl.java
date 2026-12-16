package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.WritingSubmissionRequest;
import com.ielts.backend.dto.response.WritingSubmissionResultResponse;
import com.ielts.backend.entity.*;
import com.ielts.backend.enums.GradingMethod;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ConflictException;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.LlmBusyException;
import com.ielts.backend.exception.customException.LlmQuotaExhaustedException;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.exception.customException.LlmUnavailableException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.exception.customException.WritingGradingException;
import com.ielts.backend.notification.event.AiQuotaAlertEvent;
import com.ielts.backend.notification.event.GradingFailedEvent;
import com.ielts.backend.notification.event.SubmissionCreatedEvent;
import com.ielts.backend.notification.event.SubmissionGradedEvent;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.QuestionAnswerRepository;
import com.ielts.backend.repository.QuestionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.CourseAccessService;
import com.ielts.backend.service.LearnerProfileService;
import com.ielts.backend.service.PracticeItemService;
import com.ielts.backend.service.WritingSubmissionService;
import com.ielts.backend.service.finaltest.FinalTestGuard;
import com.ielts.backend.service.grading.WritingEssayGrader;
import com.ielts.backend.service.grading.WritingGradingResult;
import com.ielts.backend.service.llm.LlmClient;
import com.ielts.backend.service.progress.EnrollmentProgressSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Submitting IELTS Writing essays and queueing them for asynchronous AI grading (FR-8.02).
 * <p>
 * {@link #submit} validates input and attempts, persists a {@code PENDING} row, and returns immediately (HTTP 202).
 * {@link #processQueuedSubmission} is invoked by {@link com.ielts.backend.job.AiGradingWorkerJob} to grade via LLM
 * outside any transaction and store {@code GRADED}, reschedule {@code PENDING} on transient failures, or mark
 * {@code FAILED} (giving the attempt and Final Test session back).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WritingSubmissionServiceImpl implements WritingSubmissionService {

    private static final String ATTEMPT_CONSTRAINT = "uq_submission_attempt";
    /** The LLM graded the essay but the result could not be stored. */
    static final String PERSIST_FAILED = "PERSIST_FAILED";
    /** Shorter essays are rejected before any LLM call (Task 2 asks for 250 words; below 250 gets a warning). */
    private static final int MIN_WORDS = 50;
    private static final BigDecimal MAX_BAND = BigDecimal.valueOf(9.0);

    private final ExerciseRepository exerciseRepository;
    private final QuestionRepository questionRepository;
    private final QuestionAnswerRepository questionAnswerRepository;
    private final UserSubmissionRepository userSubmissionRepository;
    private final UserRepository userRepository;
    private final CourseAccessService courseAccessService;
    private final WritingEssayGrader essayGrader;
    private final LlmClient llmClient;
    private final TransactionTemplate transactionTemplate;
    private final EnrollmentProgressSyncService enrollmentProgressSyncService;
    private final LearnerProfileService learnerProfileService;
    private final PracticeItemService practiceItemService;
    private final FinalTestGuard finalTestGuard;
    private final ApplicationEventPublisher eventPublisher;

    private record QueuedWritingContext(UUID submissionId, UUID userId, String studentName, UUID exerciseId,
                                        String exerciseTitle, String task, String questionPrompt,
                                        String essayText, int wordCount, UUID questionId,
                                        UUID courseId, String courseTitle, UUID teacherId) {
    }

    @Override
    public WritingSubmissionResultResponse submit(UUID exerciseId, String username, WritingSubmissionRequest request) {
        String essay = request.getEssayText();
        int wordCount = WritingEssayGrader.countWords(essay);
        if (wordCount < MIN_WORDS) {
            throw new BadRequestException("ESSAY_TOO_SHORT", "Essay must have at least " + MIN_WORDS + " words");
        }

        return transactionTemplate.execute(status -> enqueueSubmission(exerciseId, username, request));
    }

    @Override
    public void processQueuedSubmission(UUID submissionId, int attemptNumber, int maxAttempts) {
        QueuedWritingContext ctx = transactionTemplate.execute(status -> loadQueuedContext(submissionId));
        if (ctx == null) {
            return;
        }

        long startNanos = System.nanoTime();
        WritingGradingResult gradingResult = null;
        Exception failure = null;
        try {
            gradingResult = essayGrader.grade(ctx.task(), ctx.questionPrompt(), ctx.essayText(), ctx.wordCount());
        } catch (Exception ex) {
            failure = ex;
        }
        int latencyMs = (int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

        if (failure != null) {
            handleGradingFailure(ctx, failure, latencyMs, attemptNumber, maxAttempts);
            return;
        }

        WritingGradingResult graded = gradingResult;
        try {
            transactionTemplate.executeWithoutResult(status -> markGraded(ctx, graded, latencyMs));
        } catch (RuntimeException persistError) {
            log.error("Could not store the Writing grade of submission {}", submissionId, persistError);
            WritingGradingException persistFailure = new WritingGradingException(PERSIST_FAILED,
                    "The grading result could not be saved. Please submit again", persistError);
            markFailedQuietly(submissionId, persistFailure, latencyMs);
            return;
        }

        updateLearnerProfile(submissionId);
        recordPracticeSuggestions(submissionId);
        try {
            enrollmentProgressSyncService.syncForUserAndExercise(ctx.userId(), ctx.exerciseId());
        } catch (Exception ex) {
            log.warn("Enrollment progress not synced for submission {}: {}", submissionId, ex.getMessage());
        }
    }

    private WritingSubmissionResultResponse enqueueSubmission(
            UUID exerciseId, String username, WritingSubmissionRequest request) {
        Exercise exercise = exerciseRepository.findById(exerciseId)
                .orElseThrow(() -> new ResourceNotFoundException("Exercise", exerciseId));

        if (exercise.getSkillType() != SkillType.WRITING) {
            throw new BadRequestException("INVALID_EXERCISE", "This exercise is not a Writing exercise");
        }

        Users users = userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));

        if (users.getRole() != Role.STUDENT) {
            throw new ForbiddenException("Only students can submit exercises");
        }

        courseAccessService.checkExerciseSubmittable(exercise, username);
        FinalTestSession finalTestSession = finalTestGuard.requireOpenSession(exercise, users);

        List<UserSubmission> previous = userSubmissionRepository
                .findByUserIdAndExerciseIdOrderByAttemptNumberDesc(users.getId(), exerciseId);
        long usedAttempts = previous.stream().filter(s -> s.getStatus() != SubmissionStatus.FAILED).count();
        if (exercise.getMaxAttempts() != null && exercise.getMaxAttempts() > 0
                && usedAttempts >= exercise.getMaxAttempts()) {
            throw new ConflictException("MAX_ATTEMPTS_REACHED",
                    "Maximum attempts (" + exercise.getMaxAttempts() + ") reached for this exercise");
        }
        int attemptNumber = previous.isEmpty() ? 1 : previous.get(0).getAttemptNumber() + 1;

        LocalDateTime now = LocalDateTime.now();
        UserSubmission submission = saveSubmission(UserSubmission.builder()
                .user(users)
                .exercise(exercise)
                .attemptNumber(attemptNumber)
                .answers(Map.of("essayText", request.getEssayText()))
                .score(BigDecimal.ZERO)
                .maxScore(MAX_BAND)
                .aiModel(llmClient.getModelName())
                .aiPromptVersion(WritingEssayGrader.isTask1(taskOf(exercise))
                        ? WritingEssayGrader.TASK_1_PROMPT_VERSION : WritingEssayGrader.PROMPT_VERSION)
                .status(SubmissionStatus.PENDING)
                .gradingAttempts(0)
                .nextGradeAt(now)
                .gradingMethod(GradingMethod.AI)
                .timeSpent(request.getTimeSpent())
                .submittedAt(now)
                .build());
        finalTestGuard.closeSession(finalTestSession, submission.getId());

        return WritingSubmissionResultResponse.builder()
                .submissionId(submission.getId())
                .exerciseId(exercise.getId())
                .exerciseTitle(exercise.getTitle())
                .attemptNumber(attemptNumber)
                .status(SubmissionStatus.PENDING)
                .gradingMethod(GradingMethod.AI)
                .timeSpent(submission.getTimeSpent())
                .submittedAt(submission.getSubmittedAt())
                .taskType(taskOf(exercise))
                .aiModel(submission.getAiModel())
                .aiPromptVersion(submission.getAiPromptVersion())
                .build();
    }

    private QueuedWritingContext loadQueuedContext(UUID submissionId) {
        UserSubmission submission = userSubmissionRepository.findByIdWithFullCourseHierarchy(submissionId)
                .orElse(null);
        if (submission == null || submission.getStatus() != SubmissionStatus.GRADING) {
            return null;
        }
        Exercise exercise = submission.getExercise();
        Users user = submission.getUser();
        String essayText = submission.getAnswers() != null && submission.getAnswers().get("essayText") != null
                ? String.valueOf(submission.getAnswers().get("essayText"))
                : "";
        int wordCount = WritingEssayGrader.countWords(essayText);

        List<Question> questions = questionRepository.findByExerciseIdOrderByOrderingAsc(exercise.getId());
        Question question = questions.isEmpty() ? null : questions.get(0);
        String questionPrompt;
        if (question != null) {
            questionPrompt = question.getQuestionText();
        } else {
            questionPrompt = exercise.getInstruction() != null && !exercise.getInstruction().isBlank()
                    ? exercise.getInstruction()
                    : exercise.getTitle();
        }
        String chartText = chartTextOf(exercise);
        if (WritingEssayGrader.isTask1(taskOf(exercise)) && chartText != null) {
            questionPrompt = questionPrompt + "\n\nChart data:\n" + chartText;
        }

        Course course = exercise.getLesson() != null ? exercise.getLesson().getSection().getCourse() : null;
        UUID courseId = course != null ? course.getId() : null;
        String courseTitle = course != null ? course.getTitle() : null;
        UUID teacherId = course != null && course.getTeacher() != null ? course.getTeacher().getId() : null;

        return new QueuedWritingContext(
                submission.getId(),
                user.getId(),
                user.getFullName(),
                exercise.getId(),
                exercise.getTitle(),
                taskOf(exercise),
                questionPrompt,
                essayText,
                wordCount,
                question != null ? question.getId() : null,
                courseId,
                courseTitle,
                teacherId);
    }

    private void handleGradingFailure(
            QueuedWritingContext ctx, Exception failure, int latencyMs, int attemptNumber, int maxAttempts) {
        String errorCode = failureCode(failure);
        boolean quotaOrKeyFailure = isQuotaOrKeyFailure(failure);
        if (!quotaOrKeyFailure && attemptNumber < maxAttempts) {
            long delaySec = attemptNumber <= 1 ? 15L : 45L;
            log.warn("Writing grading attempt {}/{} failed for submission {} ({}); retrying in {}s",
                    attemptNumber, maxAttempts, ctx.submissionId(), errorCode, delaySec);
            transactionTemplate.executeWithoutResult(status ->
                    reschedulePending(ctx.submissionId(), errorCode, latencyMs, LocalDateTime.now().plusSeconds(delaySec)));
            return;
        }

        log.error("Writing grading failed for submission {} (attempt {}/{}, code {}): {}",
                ctx.submissionId(), attemptNumber, maxAttempts, errorCode, failure.getMessage());
        transactionTemplate.executeWithoutResult(status ->
                markFailed(ctx, errorCode, latencyMs, quotaOrKeyFailure));
    }

    private void reschedulePending(UUID submissionId, String errorCode, int latencyMs, LocalDateTime nextGradeAt) {
        UserSubmission submission = userSubmissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));
        submission.setStatus(SubmissionStatus.PENDING);
        submission.setGradingErrorCode(errorCode);
        submission.setNextGradeAt(nextGradeAt);
        submission.setAiLatencyMs(latencyMs);
        userSubmissionRepository.saveAndFlush(submission);
    }

    private void markFailedQuietly(UUID submissionId, Exception cause, int latencyMs) {
        try {
            transactionTemplate.executeWithoutResult(status ->
                    markFailedSimple(submissionId, failureCode(cause), latencyMs));
        } catch (RuntimeException ex) {
            log.warn("Could not mark submission {} as FAILED, it is left to StaleGradingJob: {}",
                    submissionId, ex.getMessage());
        }
    }

    private void markFailedSimple(UUID submissionId, String errorCode, int latencyMs) {
        UserSubmission submission = userSubmissionRepository.findByIdWithExerciseAndUser(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));
        submission.setStatus(SubmissionStatus.FAILED);
        submission.setAiFeedback(errorCode);
        submission.setGradingErrorCode(errorCode);
        submission.setNextGradeAt(null);
        submission.setAiLatencyMs(latencyMs);
        userSubmissionRepository.saveAndFlush(submission);
        finalTestGuard.reopenAfterFailure(submissionId);
        eventPublisher.publishEvent(new GradingFailedEvent(
                submission.getId(),
                submission.getUser().getId(),
                submission.getExercise().getId(),
                submission.getExercise().getTitle(),
                SkillType.WRITING,
                errorCode));
    }

    private void markFailed(QueuedWritingContext ctx, String errorCode, int latencyMs, boolean quotaOrKeyFailure) {
        UserSubmission submission = userSubmissionRepository.findByIdWithExerciseAndUser(ctx.submissionId())
                .orElseThrow(() -> new ResourceNotFoundException("Submission", ctx.submissionId()));
        submission.setStatus(SubmissionStatus.FAILED);
        submission.setAiFeedback(errorCode);
        submission.setGradingErrorCode(errorCode);
        submission.setNextGradeAt(null);
        submission.setAiLatencyMs(latencyMs);
        userSubmissionRepository.saveAndFlush(submission);
        finalTestGuard.reopenAfterFailure(ctx.submissionId());

        eventPublisher.publishEvent(new GradingFailedEvent(
                ctx.submissionId(),
                ctx.userId(),
                ctx.exerciseId(),
                ctx.exerciseTitle(),
                SkillType.WRITING,
                errorCode));

        if (quotaOrKeyFailure) {
            eventPublisher.publishEvent(new AiQuotaAlertEvent(SkillType.WRITING, errorCode, ctx.submissionId()));
            if (ctx.teacherId() != null) {
                eventPublisher.publishEvent(new SubmissionCreatedEvent(
                        ctx.submissionId(),
                        ctx.userId(),
                        ctx.studentName(),
                        ctx.exerciseId(),
                        ctx.exerciseTitle(),
                        SkillType.WRITING,
                        ctx.courseId(),
                        ctx.courseTitle(),
                        ctx.teacherId()));
            }
        }
    }

    private void markGraded(QueuedWritingContext ctx, WritingGradingResult result, int latencyMs) {
        UserSubmission submission = userSubmissionRepository.findById(ctx.submissionId())
                .orElseThrow(() -> new ResourceNotFoundException("Submission", ctx.submissionId()));
        submission.setScore(result.getOverallBand());
        submission.setAiScore(result.getOverallBand());
        submission.setAiFeedback(result.getSummary());
        submission.setAiStructuredFeedback(result.getFeedbackMap());
        submission.setAiLatencyMs(latencyMs);
        if (result.getPromptVersion() != null) {
            // says whether the bands came from the scoring rules or, as a fallback, from the feedback prompt
            submission.setAiPromptVersion(result.getPromptVersion());
        }
        submission.setStatus(SubmissionStatus.GRADED);
        submission.setGradedAt(LocalDateTime.now());
        submission.setNextGradeAt(null);
        submission.setGradingErrorCode(null);
        userSubmissionRepository.saveAndFlush(submission);

        if (ctx.questionId() != null) {
            questionRepository.findById(ctx.questionId()).ifPresent(question ->
                    questionAnswerRepository.saveAndFlush(QuestionAnswer.builder()
                            .submission(submission)
                            .question(question)
                            .answerText(ctx.essayText())
                            .aiPoints(result.getOverallBand())
                            .aiFeedback(result.getSummary())
                            .pointsEarned(result.getOverallBand())
                            .build()));
        }

        eventPublisher.publishEvent(new SubmissionGradedEvent(
                submission.getId(),
                ctx.userId(),
                ctx.exerciseId(),
                ctx.exerciseTitle(),
                SkillType.WRITING,
                result.getOverallBand()));
        if (ctx.teacherId() != null) {
            eventPublisher.publishEvent(new SubmissionCreatedEvent(
                    submission.getId(),
                    ctx.userId(),
                    ctx.studentName(),
                    ctx.exerciseId(),
                    ctx.exerciseTitle(),
                    SkillType.WRITING,
                    ctx.courseId(),
                    ctx.courseTitle(),
                    ctx.teacherId()));
        }
    }

    private void recordPracticeSuggestions(UUID submissionId) {
        try {
            practiceItemService.recordSubmissionSuggestions(submissionId);
        } catch (Exception ex) {
            log.warn("Practice suggestions not recorded for submission {}: {}", submissionId, ex.getMessage());
        }
    }

    private void updateLearnerProfile(UUID submissionId) {
        try {
            learnerProfileService.applySubmission(submissionId);
        } catch (Exception ex) {
            log.warn("Learner profile not updated for submission {}: {}", submissionId, ex.getMessage());
        }
    }

    private static String taskOf(Exercise exercise) {
        Map<String, Object> content = exercise.getContent();
        return content != null && content.get("task") instanceof String task ? task : null;
    }

    private static String chartTextOf(Exercise exercise) {
        Map<String, Object> content = exercise.getContent();
        return content != null && content.get("chartText") instanceof String text && !text.isBlank() ? text : null;
    }

    private static boolean isQuotaOrKeyFailure(Exception ex) {
        return ex instanceof LlmQuotaExhaustedException;
    }

    private static String failureCode(Exception ex) {
        if (ex instanceof LlmQuotaExhaustedException qex) {
            return qex.getCode();
        }
        if (ex instanceof LlmBusyException) {
            return "LLM_BUSY";
        }
        if (ex instanceof WritingGradingException wge) {
            return wge.getCode();
        }
        if (ex instanceof LlmTimeoutException) {
            return "LLM_TIMEOUT";
        }
        if (ex instanceof LlmUnavailableException) {
            return "LLM_UNAVAILABLE";
        }
        return "GRADING_FAILED";
    }

    private UserSubmission saveSubmission(UserSubmission submission) {
        try {
            return userSubmissionRepository.saveAndFlush(submission);
        } catch (DataIntegrityViolationException ex) {
            if (!isAttemptConflict(ex)) {
                throw ex;
            }
            throw new ConflictException("SUBMISSION_CONFLICT", "Another submission for this exercise is being saved, please retry");
        }
    }

    private static boolean isAttemptConflict(DataIntegrityViolationException ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t.getMessage() != null && t.getMessage().contains(ATTEMPT_CONSTRAINT)) {
                return true;
            }
        }
        return false;
    }
}
