package com.ielts.backend.service.implement;

import com.ielts.backend.dto.response.*;
import com.ielts.backend.entity.*;
import com.ielts.backend.enums.Role;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ConflictException;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.mapper.ExerciseMapper;
import com.ielts.backend.mapper.SubmissionMapper;
import com.ielts.backend.repository.QuestionAnswerRepository.SubmissionAnswerCount;
import com.ielts.backend.repository.*;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.SubmissionService;
import com.ielts.backend.service.finaltest.FinalTestGuard;
import com.ielts.backend.service.grading.BandConverter;
import com.ielts.backend.service.storage.PresignedAudioUrl;
import com.ielts.backend.service.storage.SpeakingAudioArchive;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SubmissionServiceImpl implements SubmissionService {

    private final UserRepository userRepository;
    private final ExerciseRepository exerciseRepository;
    private final UserSubmissionRepository userSubmissionRepository;
    private final QuestionAnswerRepository questionAnswerRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final QuestionGroupRepository questionGroupRepository;
    private final SubmissionMapper submissionMapper;
    private final ExerciseMapper exerciseMapper;
    private final BandConverter bandConverter;
    private final FinalTestGuard finalTestGuard;
    private final SpeakingAudioArchive speakingAudioArchive;

    @Override
    @Transactional(readOnly = true)
    public List<SubmissionResponse> getSubmissionHistory(UUID exerciseId, String username) {
        Users users = findUser(username);
        if (!exerciseRepository.existsById(exerciseId)) {
            throw new ResourceNotFoundException("Exercise", exerciseId);
        }

        List<UserSubmission> submissions = userSubmissionRepository
                .findByUserIdAndExerciseIdOrderByAttemptNumberDesc(users.getId(), exerciseId);

        return submissions.stream()
                .map(sub -> {
                    List<QuestionAnswer> answers = questionAnswerRepository.findBySubmissionIdOrderByCreatedAtAsc(sub.getId());
                    return submissionMapper.toResponse(sub, answers);
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SubmissionResponse getSubmissionDetail(UUID submissionId, String username) {
        Users users = findUser(username);
        UserSubmission submission = userSubmissionRepository.findByIdWithFullCourseHierarchy(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));

        ensureSubmissionAccess(submission, users);

        List<QuestionAnswer> answers = questionAnswerRepository.findBySubmissionIdOrderByCreatedAtAsc(submissionId);
        return submissionMapper.toResponse(submission, answers);
    }

    @Override
    @Transactional(readOnly = true)
    public SubmissionReviewResponse getSubmissionReview(UUID submissionId, String username) {
        Users users = findUser(username);
        UserSubmission submission = userSubmissionRepository.findByIdWithFullCourseHierarchy(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));

        ensureSubmissionAccess(submission, users);

        Exercise exercise = submission.getExercise();
        List<QuestionAnswer> qaList = questionAnswerRepository.findBySubmissionIdOrderByCreatedAtAsc(submissionId);
        List<Question> questions = questionRepository.findByExerciseIdOrderByOrderingAsc(exercise.getId());

        List<UUID> questionIds = questions.stream().map(Question::getId).toList();
        List<QuestionOption> options = questionOptionRepository.findByQuestionIdInOrderByOrderingAsc(questionIds);

        Map<UUID, List<QuestionOption>> optionsByQuestion = new HashMap<>();
        for (QuestionOption opt : options) {
            optionsByQuestion.computeIfAbsent(opt.getQuestion().getId(), k -> new ArrayList<>()).add(opt);
        }

        Map<UUID, QuestionAnswer> qaByQuestion = new HashMap<>();
        for (QuestionAnswer qa : qaList) {
            qaByQuestion.put(qa.getQuestion().getId(), qa);
        }

        List<QuestionResultResponse> questionResults = new ArrayList<>();
        int correctCount = 0;

        for (Question q : questions) {
            QuestionAnswer qa = qaByQuestion.get(q.getId());
            List<QuestionOption> qOptions = optionsByQuestion.getOrDefault(q.getId(), Collections.emptyList());

            List<String> correctOptionsDisplay = qOptions.stream()
                    .filter(opt -> Boolean.TRUE.equals(opt.getIsCorrect()))
                    .map(QuestionOption::getOptionText)
                    .toList();

            boolean isCorrect = qa != null && Boolean.TRUE.equals(qa.getIsCorrect());
            if (isCorrect) {
                correctCount++;
            }

            Object userAnswer = null;
            if (qa != null) {
                if (qa.getAnswerText() != null && !qa.getAnswerText().isBlank()) {
                    userAnswer = qa.getAnswerText();
                } else if (qa.getSelectedOptions() != null && qa.getSelectedOptions().length > 0) {
                    userAnswer = Arrays.asList(qa.getSelectedOptions());
                }
            }

            questionResults.add(QuestionResultResponse.builder()
                    .questionId(q.getId())
                    .questionText(q.getQuestionText())
                    .questionType(q.getQuestionType())
                    .userAnswer(userAnswer)
                    .correctAnswer(String.join(" / ", correctOptionsDisplay))
                    .isCorrect(isCorrect)
                    .pointsEarned(qa != null ? qa.getPointsEarned() : BigDecimal.ZERO)
                    .maxPoints(q.getPoints() != null ? q.getPoints() : BigDecimal.ONE)
                    .explanation(q.getExplanation())
                    .build());
        }

        int totalQuestions = questions.size();

        BigDecimal percentage = BigDecimal.ZERO;
        if (submission.getMaxScore() != null && submission.getMaxScore().compareTo(BigDecimal.ZERO) > 0) {
            percentage = submission.getScore().multiply(BigDecimal.valueOf(100))
                    .divide(submission.getMaxScore(), 2, RoundingMode.HALF_UP);
        }

        boolean passed = exercise.getPassingScore() == null
                || submission.getScore().compareTo(exercise.getPassingScore()) >= 0;

        SubmissionResultResponse result = SubmissionResultResponse.builder()
                .submissionId(submission.getId())
                .exerciseId(exercise.getId())
                .exerciseTitle(exercise.getTitle())
                .attemptNumber(submission.getAttemptNumber())
                .score(submission.getScore())
                .maxScore(submission.getMaxScore())
                .percentage(percentage)
                // Practice is not converted to a band (SRS 2.2.2.1); mock & final tests compute IELTS band score
                .bandScore(exercise.getExerciseType().isTestWithBand()
                        ? bandConverter.convert(exercise.getSkillType(), correctCount, totalQuestions)
                        : null)
                .correctCount(correctCount)
                .totalQuestions(totalQuestions)
                .passed(passed)
                .gradingMethod(submission.getGradingMethod())
                .status(submission.getStatus())
                .timeSpent(submission.getTimeSpent())
                .submittedAt(submission.getSubmittedAt())
                .details(questionResults)
                .build();

        return SubmissionReviewResponse.builder()
                .submission(result)
                .audioUrl(exercise.getAudioUrl())
                .content(exercise.getContent())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubmissionSummaryResponse> getMySubmissions(String username) {
        Users users = findUser(username);
        List<UserSubmission> submissions = userSubmissionRepository.findByUserIdWithExercise(users.getId());
        if (submissions.isEmpty()) {
            return List.of();
        }

        // One grouped query for the correct / total counts of every submission
        Map<UUID, SubmissionAnswerCount> counts = questionAnswerRepository
                .countBySubmissionIds(submissions.stream().map(UserSubmission::getId).toList()).stream()
                .collect(Collectors.toMap(SubmissionAnswerCount::getSubmissionId, Function.identity()));

        return submissions.stream()
                .map(s -> {
                    SubmissionAnswerCount c = counts.get(s.getId());
                    return submissionMapper.toSummary(s,
                            c != null ? Math.toIntExact(c.getQuestionCount()) : 0,
                            c != null ? Math.toIntExact(c.getCorrectCount()) : 0);
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SubmissionDetailResponse getSubmissionResult(UUID submissionId, String username) {
        Users users = findUser(username);
        UserSubmission submission = userSubmissionRepository.findByIdWithFullCourseHierarchy(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));

        ensureSubmissionAccess(submission, users);

        Exercise exercise = submission.getExercise();
        List<QuestionGroup> groups = questionGroupRepository.findByExerciseIdOrderByOrderingAsc(exercise.getId());
        List<Question> questions = questionRepository.findByExerciseIdOrderByOrderingAsc(exercise.getId());
        Map<UUID, List<QuestionOption>> optionsByQuestion = questionOptionRepository
                .findByQuestionIdInOrderByOrderingAsc(questions.stream().map(Question::getId).toList()).stream()
                .collect(Collectors.groupingBy(o -> o.getQuestion().getId()));
        Map<UUID, List<Question>> questionsByGroup = questions.stream()
                .filter(q -> q.getQuestionGroup() != null)
                .collect(Collectors.groupingBy(q -> q.getQuestionGroup().getId()));

        // Results follow the question order; a question without a stored answer counts as wrong
        Map<UUID, QuestionAnswer> answerByQuestion = questionAnswerRepository
                .findBySubmissionIdOrderByCreatedAtAsc(submissionId).stream()
                .collect(Collectors.toMap(qa -> qa.getQuestion().getId(), Function.identity(), (a, b) -> a));
        List<QuestionScoreResponse> results = questions.stream()
                .map(q -> {
                    QuestionAnswer qa = answerByQuestion.get(q.getId());
                    return QuestionScoreResponse.builder()
                            .questionId(q.getId())
                            .correct(qa != null && Boolean.TRUE.equals(qa.getIsCorrect()))
                            .earned(qa != null ? qa.getPointsEarned() : BigDecimal.ZERO)
                            .build();
                })
                .toList();

        return submissionMapper.toDetail(submission, results,
                exerciseMapper.toReviewResponse(exercise, groups, questionsByGroup, optionsByQuestion));
    }

    @Override
    @Transactional(readOnly = true)
    public SubmissionAudioResponse getSubmissionAudio(UUID submissionId, String username) {
        Users users = findUser(username);
        UserSubmission submission = userSubmissionRepository.findByIdWithFullCourseHierarchy(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));

        ensureSubmissionAccess(submission, users);

        String objectKey = submission.getAudioObjectKey();
        if (!speakingAudioArchive.isEnabled() || objectKey == null || objectKey.isBlank()) {
            throw ResourceNotFoundException.withCode(
                    "AUDIO_NOT_AVAILABLE", "Bản ghi âm không khả dụng cho lượt nộp này");
        }
        PresignedAudioUrl presigned = speakingAudioArchive.presignGet(objectKey.trim());
        return SubmissionAudioResponse.builder()
                .url(presigned.url())
                .expiresAt(presigned.expiresAt())
                .build();
    }

    @Override
    @Transactional
    public SubmissionDetailResponse retryGrading(UUID submissionId, String username) {
        Users users = findUser(username);
        UserSubmission submission = userSubmissionRepository.findByIdWithFullCourseHierarchy(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));

        ensureSubmissionAccess(submission, users);

        Exercise exercise = submission.getExercise();
        if (exercise.getSkillType() != SkillType.WRITING && exercise.getSkillType() != SkillType.SPEAKING) {
            throw new BadRequestException("INVALID_EXERCISE",
                    "Chỉ hỗ trợ chấm lại bài Writing hoặc Speaking");
        }
        if (submission.getStatus() != SubmissionStatus.FAILED) {
            throw new ConflictException("SUBMISSION_NOT_RETRYABLE",
                    "Chỉ có thể chấm lại bài nộp đang ở trạng thái lỗi chấm");
        }
        String failedCode = submission.getGradingErrorCode() != null
                ? submission.getGradingErrorCode()
                : submission.getAiFeedback();
        if ("AUDIO_TOO_SHORT".equals(failedCode) || "AUDIO_STORAGE_FAILED".equals(failedCode)) {
            throw new BadRequestException("AUDIO_NOT_RETRYABLE",
                    "Bản ghi âm không hợp lệ hoặc quá ngắn, vui lòng ghi âm và nộp lượt mới");
        }

        long usedAttempts = userSubmissionRepository
                .findByUserIdAndExerciseIdOrderByAttemptNumberDesc(submission.getUser().getId(), exercise.getId())
                .stream()
                .filter(s -> s.getStatus() != SubmissionStatus.FAILED)
                .count();
        if (exercise.getMaxAttempts() != null && exercise.getMaxAttempts() > 0
                && usedAttempts >= exercise.getMaxAttempts()) {
            throw new ConflictException("MAX_ATTEMPTS_REACHED",
                    "Maximum attempts (" + exercise.getMaxAttempts() + ") reached for this exercise");
        }

        if (FinalTestGuard.isFinalTest(exercise)) {
            finalTestGuard.closeOpenSessionIfPresent(exercise, submission.getUser(), submission.getId());
        }

        submission.setStatus(SubmissionStatus.PENDING);
        submission.setGradingAttempts(0);
        submission.setNextGradeAt(LocalDateTime.now());
        submission.setGradingStartedAt(null);
        submission.setGradingErrorCode(null);
        submission.setAiFeedback(null);
        userSubmissionRepository.saveAndFlush(submission);

        return getSubmissionResult(submissionId, username);
    }

    private Users findUser(String username) {
        return userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
    }

    /**
     * The learner who submitted, an admin, or the teacher who owns the course of the exercise
     * (permission matrix note 3). Standalone practice exercises have no owning teacher.
     */
    private void ensureSubmissionAccess(UserSubmission submission, Users users) {
        boolean isOwner = submission.getUser().getId().equals(users.getId());
        boolean isAdmin = users.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin && !isCourseTeacher(submission.getExercise(), users)) {
            throw new ForbiddenException("Access denied to this submission");
        }
    }

    private boolean isCourseTeacher(Exercise exercise, Users users) {
        if (users.getRole() != Role.TEACHER || exercise.getLesson() == null) {
            return false;
        }
        return exercise.getLesson().getSection().getCourse().getTeacher().getId().equals(users.getId());
    }
}
