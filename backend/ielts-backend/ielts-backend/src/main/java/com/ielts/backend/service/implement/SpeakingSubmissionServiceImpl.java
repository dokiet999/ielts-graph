package com.ielts.backend.service.implement;

import com.ielts.backend.dto.response.SpeakingSubmissionResultResponse;
import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.FinalTestSession;
import com.ielts.backend.entity.Question;
import com.ielts.backend.entity.QuestionAnswer;
import com.ielts.backend.entity.Users;
import com.ielts.backend.entity.UserSubmission;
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
import com.ielts.backend.exception.customException.SpeakingAsrException;
import com.ielts.backend.exception.customException.SpeakingGradingException;
import com.ielts.backend.exception.customException.UnauthorizedException;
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
import com.ielts.backend.service.SpeakingSubmissionService;
import com.ielts.backend.service.finaltest.FinalTestGuard;
import com.ielts.backend.service.grading.SpeakingGrader;
import com.ielts.backend.service.grading.SpeakingGradingResult;
import com.ielts.backend.service.llm.LlmClient;
import com.ielts.backend.service.progress.EnrollmentProgressSyncService;
import com.ielts.backend.service.speaking.SpeakingAsrClient;
import com.ielts.backend.service.speaking.SpeakingAsrResult;
import com.ielts.backend.service.storage.SpeakingAudioArchive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class SpeakingSubmissionServiceImpl implements SpeakingSubmissionService {

    private static final String ATTEMPT_CONSTRAINT = "uq_submission_attempt";
    static final String AUDIO_STORAGE_FAILED = "AUDIO_STORAGE_FAILED";
    static final String PERSIST_FAILED = "PERSIST_FAILED";
    private static final BigDecimal MAX_BAND = BigDecimal.valueOf(9.0);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("webm", "ogg", "mp3", "wav", "m4a");
    private static final Map<String, String> CONTENT_TYPE_TO_EXT = Map.of(
            "audio/webm", "webm",
            "video/webm", "webm",
            "audio/ogg", "ogg",
            "application/ogg", "ogg",
            "audio/mpeg", "mp3",
            "audio/mp3", "mp3",
            "audio/wav", "wav",
            "audio/x-wav", "wav",
            "audio/mp4", "m4a",
            "audio/x-m4a", "m4a"
    );
    private static final Map<String, String> EXT_TO_CONTENT_TYPE = Map.of(
            "webm", "audio/webm",
            "ogg", "audio/ogg",
            "mp3", "audio/mpeg",
            "wav", "audio/wav",
            "m4a", "audio/mp4"
    );

    private final ExerciseRepository exerciseRepository;
    private final QuestionRepository questionRepository;
    private final QuestionAnswerRepository questionAnswerRepository;
    private final UserSubmissionRepository userSubmissionRepository;
    private final UserRepository userRepository;
    private final CourseAccessService courseAccessService;
    private final SpeakingAsrClient speakingAsrClient;
    private final SpeakingGrader speakingGrader;
    private final LlmClient llmClient;
    private final TransactionTemplate transactionTemplate;
    private final EnrollmentProgressSyncService enrollmentProgressSyncService;
    private final LearnerProfileService learnerProfileService;
    private final PracticeItemService practiceItemService;
    private final FinalTestGuard finalTestGuard;
    private final ApplicationEventPublisher eventPublisher;
    private final SpeakingAudioArchive speakingAudioArchive;

    @Value("${app.speaking.audio-dir:${java.io.tmpdir}/ielts-graph-speaking}")
    private String audioStorageDir;

    @Value("${app.speaking.max-file-size-bytes:31457280}")
    private long maxFileSizeBytes = 30L * 1024 * 1024;

    @Value("${app.speaking.min-file-size-bytes:100}")
    private long minFileSizeBytes = 100L;

    @Value("${app.speaking.min-duration-seconds:2.0}")
    private double minDurationSeconds = 2.0;

    @Value("${app.speaking.min-transcript-words:10}")
    private int minTranscriptWords = 10;

    private record QueuedSpeakingSubmission(
            UUID submissionId, UUID exerciseId, String exerciseTitle, int attemptNumber,
            String part, String audioFilename, Integer timeSpent, LocalDateTime submittedAt,
            String aiModel, String aiPromptVersion) {
    }

    private record QueuedSpeakingContext(
            UUID submissionId, UUID userId, String studentName, UUID exerciseId, String exerciseTitle,
            boolean finalTest, String part, String questionPrompt, UUID questionId,
            String audioFilename, String audioObjectKey, Integer timeSpent,
            UUID courseId, String courseTitle, UUID teacherId) {
    }

    @Override
    public SpeakingSubmissionResultResponse submit(UUID exerciseId, String username, MultipartFile audio, Integer timeSpent) {
        if (timeSpent != null && (timeSpent < 0 || timeSpent > 86400)) {
            throw new BadRequestException("BAD_REQUEST", "timeSpent must be between 0 and 86400 seconds");
        }

        // Step 1a: validate and insert PENDING with nextGradeAt=null until audio file is safely written
        QueuedSpeakingSubmission queued = transactionTemplate.execute(
                status -> createPendingSubmission(exerciseId, username, audio, timeSpent));

        // Step 1b: persist audio synchronously before Tomcat disposes of the multipart temp file
        try {
            saveAudioFile(audio, queued.audioFilename());
        } catch (RuntimeException ex) {
            transactionTemplate.executeWithoutResult(status -> markStorageFailed(queued.submissionId(), ex));
            throw ex;
        }

        // Step 1c: audio is safely on disk -> mark ready for AiGradingWorkerJob
        transactionTemplate.executeWithoutResult(status -> markReadyForQueue(queued.submissionId()));

        return SpeakingSubmissionResultResponse.builder()
                .submissionId(queued.submissionId())
                .exerciseId(queued.exerciseId())
                .exerciseTitle(queued.exerciseTitle())
                .attemptNumber(queued.attemptNumber())
                .part(queued.part())
                .status(SubmissionStatus.PENDING)
                .gradingMethod(GradingMethod.AI)
                .timeSpent(queued.timeSpent())
                .submittedAt(queued.submittedAt())
                .aiModel(queued.aiModel())
                .aiPromptVersion(queued.aiPromptVersion())
                .build();
    }

    @Override
    public void processQueuedSubmission(UUID submissionId, int attemptNumber, int maxAttempts) {
        QueuedSpeakingContext ctx = transactionTemplate.execute(status -> loadQueuedContext(submissionId));
        if (ctx == null) {
            return;
        }

        long startNanos = System.nanoTime();
        SpeakingAsrResult asrResult = null;
        SpeakingGradingResult gradingResult = null;
        Exception failure = null;
        Path savedAudioPath = null;
        String archivedKey = hasText(ctx.audioObjectKey()) ? ctx.audioObjectKey().trim() : null;
        boolean missingUnarchivedLocalAudio = false;

        try {
            savedAudioPath = resolveAudioPath(ctx.audioFilename());
            if (!Files.isRegularFile(savedAudioPath)) {
                if (archivedKey != null && speakingAudioArchive.isEnabled()) {
                    log.info("Local audio missing for submission {}; restoring from R2 key {}",
                            submissionId, archivedKey);
                    speakingAudioArchive.download(archivedKey, savedAudioPath);
                } else {
                    missingUnarchivedLocalAudio = true;
                    throw new SpeakingGradingException(AUDIO_STORAGE_FAILED,
                            "Stored audio file is no longer available on disk");
                }
            }
            if (ctx.finalTest() && archivedKey == null && speakingAudioArchive.isEnabled()) {
                archivedKey = tryArchiveFinalTestAudio(ctx, savedAudioPath);
            }
            asrResult = speakingAsrClient.transcribe(savedAudioPath, ctx.audioFilename());
            validateAsrOutput(asrResult);
            gradingResult = speakingGrader.grade(ctx.part(), ctx.questionPrompt(), asrResult);
        } catch (Exception ex) {
            failure = ex;
        }
        int latencyMs = (int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

        if (failure != null) {
            boolean nonRetryableAudioInput = failure instanceof BadRequestException bre
                    && "AUDIO_TOO_SHORT".equals(bre.getCode());
            boolean terminalFailure = handleGradingFailure(
                    ctx, asrResult, failure, latencyMs, attemptNumber, maxAttempts, missingUnarchivedLocalAudio);
            if (terminalFailure && savedAudioPath != null
                    && ((ctx.finalTest() && archivedKey != null) || (!ctx.finalTest() && nonRetryableAudioInput))) {
                deleteLocalAudioQuietly(savedAudioPath);
            }
            return;
        }

        SpeakingAsrResult finalAsr = asrResult;
        SpeakingGradingResult finalGraded = gradingResult;
        String finalArchivedKey = archivedKey;
        try {
            transactionTemplate.executeWithoutResult(
                    status -> markGraded(ctx, finalArchivedKey, finalAsr, finalGraded, latencyMs));
        } catch (RuntimeException persistError) {
            log.error("Could not store the Speaking grade of submission {}", submissionId, persistError);
            try {
                transactionTemplate.executeWithoutResult(status ->
                        markFailed(ctx, finalAsr, PERSIST_FAILED, latencyMs, false));
                if (ctx.finalTest() && archivedKey != null && savedAudioPath != null) {
                    deleteLocalAudioQuietly(savedAudioPath);
                }
            } catch (RuntimeException ex) {
                log.warn("Could not mark submission {} as FAILED, it is left to StaleGradingJob: {}",
                        submissionId, ex.getMessage());
            }
            return;
        }

        if (savedAudioPath != null) {
            if (!ctx.finalTest() || !speakingAudioArchive.isEnabled() || archivedKey != null) {
                deleteLocalAudioQuietly(savedAudioPath);
            } else {
                log.warn("Keeping local audio file for Final Test submission {} because R2 archive key is not stored",
                        submissionId);
            }
        }

        updateLearnerProfile(submissionId);
        recordPracticeSuggestions(submissionId);
        try {
            enrollmentProgressSyncService.syncForUserAndExercise(ctx.userId(), ctx.exerciseId());
        } catch (Exception ex) {
            log.warn("Enrollment progress not synced for submission {}: {}", submissionId, ex.getMessage());
        }
    }

    private QueuedSpeakingSubmission createPendingSubmission(
            UUID exerciseId, String username, MultipartFile audio, Integer timeSpent) {
        Exercise exercise = exerciseRepository.findById(exerciseId)
                .orElseThrow(() -> new ResourceNotFoundException("Exercise", exerciseId));

        if (exercise.getSkillType() != SkillType.SPEAKING) {
            throw new BadRequestException("INVALID_EXERCISE", "This exercise is not a Speaking exercise");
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

        String extension = validateAudioFile(audio, timeSpent);
        String audioFilename = UUID.randomUUID() + "." + extension;
        int attemptNumber = previous.isEmpty() ? 1 : previous.get(0).getAttemptNumber() + 1;

        LocalDateTime now = LocalDateTime.now();
        UserSubmission submission = saveSubmission(UserSubmission.builder()
                .user(users)
                .exercise(exercise)
                .attemptNumber(attemptNumber)
                .answers(Map.of("audioFilename", audioFilename))
                .score(BigDecimal.ZERO)
                .maxScore(MAX_BAND)
                .aiModel(llmClient.getModelName())
                .aiPromptVersion(SpeakingGrader.PROMPT_VERSION)
                .status(SubmissionStatus.PENDING)
                .gradingAttempts(0)
                .nextGradeAt(null)
                .gradingMethod(GradingMethod.AI)
                .timeSpent(timeSpent)
                .submittedAt(now)
                .build());
        finalTestGuard.closeSession(finalTestSession, submission.getId());

        return new QueuedSpeakingSubmission(
                submission.getId(),
                exercise.getId(),
                exercise.getTitle(),
                attemptNumber,
                partOf(exercise),
                audioFilename,
                timeSpent,
                submission.getSubmittedAt(),
                submission.getAiModel(),
                submission.getAiPromptVersion());
    }

    private void markReadyForQueue(UUID submissionId) {
        UserSubmission submission = userSubmissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));
        if (submission.getStatus() == SubmissionStatus.PENDING && submission.getNextGradeAt() == null) {
            submission.setNextGradeAt(LocalDateTime.now());
            userSubmissionRepository.saveAndFlush(submission);
        }
    }

    private void markStorageFailed(UUID submissionId, Exception ex) {
        UserSubmission submission = userSubmissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));
        String code = failureCode(ex);
        submission.setStatus(SubmissionStatus.FAILED);
        submission.setAiFeedback(code);
        submission.setGradingErrorCode(code);
        submission.setNextGradeAt(null);
        userSubmissionRepository.saveAndFlush(submission);
        finalTestGuard.reopenAfterFailure(submissionId);
    }

    private QueuedSpeakingContext loadQueuedContext(UUID submissionId) {
        UserSubmission submission = userSubmissionRepository.findByIdWithFullCourseHierarchy(submissionId)
                .orElse(null);
        if (submission == null || submission.getStatus() != SubmissionStatus.GRADING) {
            return null;
        }
        Exercise exercise = submission.getExercise();
        Users user = submission.getUser();
        String audioFilename = submission.getAnswers() != null && submission.getAnswers().get("audioFilename") != null
                ? String.valueOf(submission.getAnswers().get("audioFilename"))
                : "";
        List<Question> questions = questionRepository.findByExerciseIdOrderByOrderingAsc(exercise.getId());
        Question question = questions.isEmpty() ? null : questions.get(0);
        String questionPrompt = resolvePrompt(exercise, question);

        Course course = exercise.getLesson() != null ? exercise.getLesson().getSection().getCourse() : null;
        UUID courseId = course != null ? course.getId() : null;
        String courseTitle = course != null ? course.getTitle() : null;
        UUID teacherId = course != null && course.getTeacher() != null ? course.getTeacher().getId() : null;

        return new QueuedSpeakingContext(
                submission.getId(),
                user.getId(),
                user.getFullName(),
                exercise.getId(),
                exercise.getTitle(),
                FinalTestGuard.isFinalTest(exercise),
                partOf(exercise),
                questionPrompt,
                question != null ? question.getId() : null,
                audioFilename,
                submission.getAudioObjectKey(),
                submission.getTimeSpent(),
                courseId,
                courseTitle,
                teacherId);
    }

    private String tryArchiveFinalTestAudio(QueuedSpeakingContext ctx, Path savedAudioPath) {
        String ext = extractExtension(ctx.audioFilename(), null);
        if (ext == null || ext.isBlank()) {
            ext = "webm";
        }
        String contentType = EXT_TO_CONTENT_TYPE.getOrDefault(ext, "application/octet-stream");
        String objectKey = SpeakingAudioArchive.buildFinalTestKey(
                ctx.exerciseId(), ctx.userId(), ctx.submissionId(), ext);
        try {
            speakingAudioArchive.upload(objectKey, savedAudioPath, contentType);
            transactionTemplate.executeWithoutResult(status ->
                    userSubmissionRepository.findById(ctx.submissionId()).ifPresent(sub -> {
                        sub.setAudioObjectKey(objectKey);
                        userSubmissionRepository.saveAndFlush(sub);
                    }));
            return objectKey;
        } catch (Exception ex) {
            log.warn("Could not archive Final Test audio for submission {} to R2 (grading will proceed): {}",
                    ctx.submissionId(), ex.getMessage());
            return null;
        }
    }

    private boolean handleGradingFailure(
            QueuedSpeakingContext ctx, SpeakingAsrResult partialAsr, Exception failure,
            int latencyMs, int attemptNumber, int maxAttempts, boolean missingUnarchivedLocalAudio) {
        String errorCode = failureCode(failure);
        boolean nonRetryableInput = missingUnarchivedLocalAudio
                || failure instanceof BadRequestException
                || (failure instanceof SpeakingGradingException sge && "INVALID_PART".equals(sge.getCode()));
        boolean quotaOrKeyFailure = failure instanceof LlmQuotaExhaustedException;

        if (!nonRetryableInput && !quotaOrKeyFailure && attemptNumber < maxAttempts) {
            long delaySec = attemptNumber <= 1 ? 15L : 45L;
            log.warn("Speaking grading attempt {}/{} failed for submission {} ({}); retrying in {}s",
                    attemptNumber, maxAttempts, ctx.submissionId(), errorCode, delaySec);
            transactionTemplate.executeWithoutResult(status ->
                    reschedulePending(ctx, partialAsr, errorCode, latencyMs, LocalDateTime.now().plusSeconds(delaySec)));
            return false;
        }

        if (failure instanceof BadRequestException) {
            log.warn("Speaking submission rejected for submission {}: {}", ctx.submissionId(), failure.getMessage());
        } else {
            log.error("Speaking grading failed for submission {} (attempt {}/{}, code {}): {}",
                    ctx.submissionId(), attemptNumber, maxAttempts, errorCode, failure.getMessage());
        }

        transactionTemplate.executeWithoutResult(status ->
                markFailed(ctx, partialAsr, errorCode, latencyMs, quotaOrKeyFailure));
        return true;
    }

    private void reschedulePending(
            QueuedSpeakingContext ctx, SpeakingAsrResult partialAsr, String errorCode,
            int latencyMs, LocalDateTime nextGradeAt) {
        UserSubmission submission = userSubmissionRepository.findById(ctx.submissionId())
                .orElseThrow(() -> new ResourceNotFoundException("Submission", ctx.submissionId()));
        if (partialAsr != null) {
            submission.setAnswers(buildAnswersMap(ctx.audioFilename(), partialAsr));
        }
        submission.setStatus(SubmissionStatus.PENDING);
        submission.setGradingErrorCode(errorCode);
        submission.setNextGradeAt(nextGradeAt);
        submission.setAiLatencyMs(latencyMs);
        userSubmissionRepository.saveAndFlush(submission);
    }

    private void markFailed(
            QueuedSpeakingContext ctx, SpeakingAsrResult asr, String errorCode,
            int latencyMs, boolean quotaOrKeyFailure) {
        UserSubmission submission = userSubmissionRepository.findByIdWithExerciseAndUser(ctx.submissionId())
                .orElseThrow(() -> new ResourceNotFoundException("Submission", ctx.submissionId()));
        if (asr != null) {
            submission.setAnswers(buildAnswersMap(ctx.audioFilename(), asr));
        }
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
                SkillType.SPEAKING,
                errorCode));

        if (quotaOrKeyFailure) {
            eventPublisher.publishEvent(new AiQuotaAlertEvent(SkillType.SPEAKING, errorCode, ctx.submissionId()));
            if (ctx.teacherId() != null) {
                eventPublisher.publishEvent(new SubmissionCreatedEvent(
                        ctx.submissionId(),
                        ctx.userId(),
                        ctx.studentName(),
                        ctx.exerciseId(),
                        ctx.exerciseTitle(),
                        SkillType.SPEAKING,
                        ctx.courseId(),
                        ctx.courseTitle(),
                        ctx.teacherId()));
            }
        }
    }

    private void markGraded(
            QueuedSpeakingContext ctx, String archivedKey, SpeakingAsrResult asr,
            SpeakingGradingResult result, int latencyMs) {
        UserSubmission submission = userSubmissionRepository.findById(ctx.submissionId())
                .orElseThrow(() -> new ResourceNotFoundException("Submission", ctx.submissionId()));

        Map<String, Object> answersMap = buildAnswersMap(ctx.audioFilename(), asr);
        Integer effectiveTimeSpent = ctx.timeSpent() != null
                ? ctx.timeSpent()
                : (asr.features() != null ? (int) Math.round(asr.features().durationSec()) : null);

        submission.setAnswers(answersMap);
        if (hasText(archivedKey)) {
            submission.setAudioObjectKey(archivedKey);
        }
        submission.setScore(result.getOverallBand());
        submission.setAiScore(result.getOverallBand());
        submission.setAiFeedback(result.getSummary());
        submission.setAiStructuredFeedback(result.getFeedbackMap());
        submission.setAiLatencyMs(latencyMs);
        submission.setTimeSpent(effectiveTimeSpent);
        submission.setStatus(SubmissionStatus.GRADED);
        submission.setGradedAt(LocalDateTime.now());
        submission.setNextGradeAt(null);
        submission.setGradingErrorCode(null);
        userSubmissionRepository.saveAndFlush(submission);

        if (ctx.questionId() != null) {
            String mediaUrl = hasText(archivedKey) ? archivedKey : ctx.audioFilename();
            questionRepository.findById(ctx.questionId()).ifPresent(question ->
                    questionAnswerRepository.saveAndFlush(QuestionAnswer.builder()
                            .submission(submission)
                            .question(question)
                            .answerText(asr.transcript())
                            .mediaUrl(mediaUrl)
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
                SkillType.SPEAKING,
                result.getOverallBand()));
        if (ctx.teacherId() != null) {
            eventPublisher.publishEvent(new SubmissionCreatedEvent(
                    submission.getId(),
                    ctx.userId(),
                    ctx.studentName(),
                    ctx.exerciseId(),
                    ctx.exerciseTitle(),
                    SkillType.SPEAKING,
                    ctx.courseId(),
                    ctx.courseTitle(),
                    ctx.teacherId()));
        }
    }

    private Path resolveAudioPath(String audioFilename) {
        if (!hasText(audioFilename)) {
            throw new SpeakingGradingException(AUDIO_STORAGE_FAILED, "Missing audio filename");
        }
        Path baseDir = Paths.get(audioStorageDir).toAbsolutePath().normalize();
        Path target = baseDir.resolve(audioFilename).normalize();
        if (!target.startsWith(baseDir) || target.equals(baseDir)) {
            throw new BadRequestException("INVALID_AUDIO_FILENAME", "Invalid audio target path");
        }
        return target;
    }

    private void deleteLocalAudioQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            log.warn("Could not delete temporary speaking audio file {}: {}", path, ex.getMessage());
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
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

    private String validateAudioFile(MultipartFile audio, Integer timeSpent) {
        if (audio == null || audio.isEmpty()) {
            throw new BadRequestException("AUDIO_TOO_SHORT", "Audio file must not be empty");
        }
        long size = audio.getSize();
        if (size > maxFileSizeBytes) {
            throw new BadRequestException("AUDIO_TOO_LARGE",
                    "Audio file exceeds maximum size of " + (maxFileSizeBytes / (1024 * 1024)) + " MB");
        }

        String ext = extractExtension(audio.getOriginalFilename(), audio.getContentType());
        if (ext == null || !ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException("UNSUPPORTED_AUDIO",
                    "Unsupported audio format. Allowed formats: webm, ogg, mp3, wav, m4a");
        }

        if (size < minFileSizeBytes) {
            throw new BadRequestException("AUDIO_TOO_SHORT", "Audio recording is too short");
        }
        if (timeSpent != null && timeSpent > 0 && timeSpent < minDurationSeconds) {
            throw new BadRequestException("AUDIO_TOO_SHORT",
                    "Audio recording must be at least " + (int) Math.ceil(minDurationSeconds) + " seconds long");
        }
        if ("wav".equals(ext)) {
            Double wavDuration = estimateWavDurationSeconds(audio, size);
            if (wavDuration != null && wavDuration < minDurationSeconds) {
                throw new BadRequestException("AUDIO_TOO_SHORT",
                        "Audio recording must be at least " + (int) Math.ceil(minDurationSeconds) + " seconds long");
            }
        }
        return ext;
    }

    private static String extractExtension(String originalFilename, String contentType) {
        if (originalFilename != null && !originalFilename.isBlank()) {
            String cleanName = originalFilename.replace('\\', '/');
            int slashIdx = cleanName.lastIndexOf('/');
            if (slashIdx >= 0) {
                cleanName = cleanName.substring(slashIdx + 1);
            }
            int dotIdx = cleanName.lastIndexOf('.');
            if (dotIdx >= 0 && dotIdx < cleanName.length() - 1) {
                return cleanName.substring(dotIdx + 1).toLowerCase(Locale.ROOT).trim();
            }
        }
        if (contentType != null && !contentType.isBlank()) {
            String baseType = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            return CONTENT_TYPE_TO_EXT.get(baseType);
        }
        return null;
    }

    private static Double estimateWavDurationSeconds(MultipartFile audio, long totalBytes) {
        if (totalBytes < 44) {
            return 0.0;
        }
        try (InputStream is = audio.getInputStream()) {
            byte[] header = is.readNBytes(44);
            if (header.length < 44) {
                return null;
            }
            String riff = new String(header, 0, 4, StandardCharsets.US_ASCII);
            String wave = new String(header, 8, 4, StandardCharsets.US_ASCII);
            if (!"RIFF".equals(riff) || !"WAVE".equals(wave)) {
                return null;
            }
            int byteRate = ByteBuffer.wrap(header, 28, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
            if (byteRate <= 0) {
                return null;
            }
            return Math.max(0.0, (double) (totalBytes - 44) / byteRate);
        } catch (IOException e) {
            return null;
        }
    }

    private Path saveAudioFile(MultipartFile audio, String generatedFilename) {
        try {
            Path baseDir = Paths.get(audioStorageDir).toAbsolutePath().normalize();
            Files.createDirectories(baseDir);
            Path target = baseDir.resolve(generatedFilename).normalize();
            if (!target.startsWith(baseDir)) {
                throw new BadRequestException("INVALID_AUDIO_FILENAME", "Invalid audio target path");
            }
            try (InputStream is = audio.getInputStream()) {
                Files.copy(is, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return target;
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            log.error("Failed to save uploaded audio file {}", generatedFilename, ex);
            throw new SpeakingGradingException(AUDIO_STORAGE_FAILED, "Could not store the uploaded audio file");
        }
    }

    private void validateAsrOutput(SpeakingAsrResult asr) {
        if (asr == null) {
            throw new SpeakingAsrException("ASR_BAD_RESPONSE", "ASR service returned empty result");
        }
        if (asr.features() != null
                && asr.features().durationSec() > 0
                && asr.features().durationSec() < minDurationSeconds) {
            throw new BadRequestException("AUDIO_TOO_SHORT",
                    "Audio recording must be at least " + (int) Math.ceil(minDurationSeconds) + " seconds long");
        }
        if (asr.transcript() == null || asr.transcript().isBlank()) {
            throw new BadRequestException("AUDIO_TOO_SHORT", "No speech was detected in the audio recording");
        }
        int words = asr.transcript().trim().split("\\s+").length;
        if (words < minTranscriptWords) {
            throw new BadRequestException("AUDIO_TOO_SHORT",
                    "Too little speech was detected. Please speak for longer (at least " + minTranscriptWords + " words)");
        }
    }

    private static Map<String, Object> buildAnswersMap(String audioFilename, SpeakingAsrResult asr) {
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("audioFilename", audioFilename);
        if (asr != null) {
            answers.put("transcript", asr.transcript());
            answers.put("asrModel", asr.asrModel());
            answers.put("language", asr.language());
            answers.put("features", asr.toFeaturesMap());
            answers.put("pronunciation", asr.toPronunciationMap());
        }
        return answers;
    }

    private static String partOf(Exercise exercise) {
        Map<String, Object> content = exercise.getContent();
        return content != null && content.get("part") instanceof String part ? part : "QT_S_PART2";
    }

    private static String resolvePrompt(Exercise exercise, Question question) {
        Map<String, Object> content = exercise.getContent();
        if (content != null && content.get("prompt") instanceof String prompt && !prompt.isBlank()) {
            return prompt;
        }
        if (question != null && question.getQuestionText() != null && !question.getQuestionText().isBlank()) {
            return question.getQuestionText();
        }
        return exercise.getInstruction() != null && !exercise.getInstruction().isBlank()
                ? exercise.getInstruction()
                : exercise.getTitle();
    }

    private static String failureCode(Exception ex) {
        if (ex instanceof LlmQuotaExhaustedException qex) {
            return qex.getCode();
        }
        if (ex instanceof LlmBusyException) {
            return "LLM_BUSY";
        }
        if (ex instanceof BadRequestException bre) {
            return bre.getCode();
        }
        if (ex instanceof SpeakingGradingException sge) {
            return sge.getCode();
        }
        if (ex instanceof SpeakingAsrException sae) {
            return sae.getCode();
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
            throw new ConflictException("SUBMISSION_CONFLICT",
                    "Another submission for this exercise is being saved, please retry");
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
