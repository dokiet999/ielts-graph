package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.SavePracticeItemRequest;
import com.ielts.backend.dto.request.UpdatePracticeItemRequest;
import com.ielts.backend.dto.response.KgRecommendationResponse;
import com.ielts.backend.dto.response.KgRecommendationResponse.NodeRef;
import com.ielts.backend.dto.response.KgRecommendationResponse.RecommendationItem;
import com.ielts.backend.dto.response.PracticeItemResponse;
import com.ielts.backend.dto.response.PracticeLibraryItemResponse;
import com.ielts.backend.dto.response.PracticeLibraryItemResponse.CriterionRef;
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
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.LearnerPracticeItemRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.KgRecommendationService;
import com.ielts.backend.service.PracticeItemService;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.CriterionRow;
import com.ielts.backend.service.kg.KgGraphClient.ErrorClassification;
import com.ielts.backend.service.kg.KgGraphClient.LibraryResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.NodeRow;
import com.ielts.backend.service.kg.KgGraphClient.ResourceRow;
import com.ielts.backend.service.profile.PracticeHistory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.ielts.backend.entity.LearnerPracticeItem.MODE_REPAIR;
import static com.ielts.backend.entity.LearnerPracticeItem.SOURCE_PERSONALIZATION;
import static com.ielts.backend.entity.LearnerPracticeItem.SOURCE_SUBMISSION;
import static com.ielts.backend.entity.LearnerPracticeItem.STATUS_DISMISSED;
import static com.ielts.backend.entity.LearnerPracticeItem.STATUS_DONE;
import static com.ielts.backend.entity.LearnerPracticeItem.STATUS_SUGGESTED;

@Service
@RequiredArgsConstructor
public class PracticeItemServiceImpl implements PracticeItemService {

    private static final String SQL_REF_PREFIX = "exercises:";
    /** Same cap as GET /api/kg/recommendations (and KG_MAX_ERRORS on the result page). */
    private static final int MAX_ERRORS = 10;
    private static final Set<String> STATUSES = Set.of(STATUS_SUGGESTED, STATUS_DONE, STATUS_DISMISSED);
    private static final List<String> SKILL_ORDER = List.of("SKILL_W", "SKILL_S", "SKILL_R", "SKILL_L");

    private final LearnerPracticeItemRepository practiceItemRepository;
    private final UserRepository userRepository;
    private final UserSubmissionRepository userSubmissionRepository;
    private final ExerciseRepository exerciseRepository;
    private final KgRecommendationService kgRecommendationService;
    private final KgGraphClient kgGraphClient;
    private final PracticeHistory practiceHistory;

    @Override
    @Transactional(readOnly = true)
    public List<PracticeItemResponse> list(String username, String status) {
        Users user = requireStudent(username);
        List<LearnerPracticeItem> items;
        if (status == null || status.isBlank()) {
            items = practiceItemRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        } else {
            if (!STATUSES.contains(status)) {
                throw new BadRequestException("PRACTICE_INVALID_STATUS",
                        "Parameter 'status' must be SUGGESTED, DONE or DISMISSED");
            }
            items = practiceItemRepository.findByUserIdAndStatusOrderByCreatedAtDesc(user.getId(), status);
        }
        return items.stream().map(PracticeItemServiceImpl::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PracticeLibraryItemResponse> library(String username) {
        Users user = requireStudent(username);
        List<LibraryResourceRow> rows = kgGraphClient.findLibraryResources();

        // Only Resources whose exercise exists in the database can be opened
        Map<String, UUID> exerciseByResource = new LinkedHashMap<>();
        for (LibraryResourceRow row : rows) {
            UUID exerciseId = exerciseIdOf(row.sqlRef());
            if (exerciseId != null) {
                exerciseByResource.put(row.id(), exerciseId);
            }
        }
        Set<UUID> existing = exerciseRepository.findAllById(new LinkedHashSet<>(exerciseByResource.values())).stream()
                .map(Exercise::getId)
                .collect(Collectors.toSet());
        Map<UUID, Integer> attempts = existing.isEmpty()
                ? Map.of()
                : practiceHistory.gradedAttempts(user.getUsername(), existing);
        Map<String, UUID> listed = new HashMap<>();
        for (LearnerPracticeItem item : practiceItemRepository.findByUserIdOrderByCreatedAtDesc(user.getId())) {
            if (!STATUS_DISMISSED.equals(item.getStatus())) {
                listed.putIfAbsent(item.getResourceId(), item.getId());
            }
        }

        List<PracticeLibraryItemResponse> library = new ArrayList<>();
        for (LibraryResourceRow row : rows) {
            UUID exerciseId = exerciseByResource.get(row.id());
            if (exerciseId == null || !existing.contains(exerciseId)) {
                continue;
            }
            List<CriterionRef> criteria = distinctById(row.criteria(), CriterionRow::id).stream()
                    .map(c -> CriterionRef.builder().id(c.id()).nameVi(c.nameVi()).nameEn(c.nameEn())
                            .skill(c.skill()).build())
                    .toList();
            library.add(PracticeLibraryItemResponse.builder()
                    .resourceId(row.id())
                    .exerciseId(exerciseId)
                    .nameVi(row.nameVi())
                    .nameEn(row.nameEn())
                    .kind(row.kind())
                    .skills(skillsOf(row))
                    .subSkills(nodeRefs(row.subSkills()))
                    .criteria(criteria)
                    .bands(new ArrayList<>(new TreeSet<>(row.bands())))
                    .topics(nodeRefs(row.topics()))
                    .fixes(nodeRefs(row.fixes()))
                    .practicedCount(attempts.getOrDefault(exerciseId, 0))
                    .practiceItemId(listed.get(row.id()))
                    .build());
        }
        return library;
    }

    /**
     * Its own skill, the skills of the criteria it trains and of the question types it targets. A Resource linked to
     * none of them (a topic word list) helps both Writing and Speaking.
     */
    static List<String> skillsOf(LibraryResourceRow row) {
        Set<String> skills = new LinkedHashSet<>();
        if (row.skill() != null) {
            skills.add(row.skill());
        }
        row.criteria().stream().map(CriterionRow::skill).filter(s -> s != null).forEach(skills::add);
        row.targetSkills().stream().filter(s -> s != null).forEach(skills::add);
        if (skills.isEmpty()) {
            skills.add("SKILL_W");
            skills.add("SKILL_S");
        }
        return skills.stream()
                .sorted(Comparator.comparingInt(s -> SKILL_ORDER.contains(s) ? SKILL_ORDER.indexOf(s) : 99))
                .toList();
    }

    private static <T> List<T> distinctById(Collection<T> rows, Function<T, String> id) {
        Map<String, T> byId = new LinkedHashMap<>();
        for (T row : rows) {
            byId.putIfAbsent(id.apply(row), row);
        }
        return byId.values().stream().sorted(Comparator.comparing(id)).toList();
    }

    private static List<NodeRef> nodeRefs(List<NodeRow> rows) {
        return distinctById(rows, NodeRow::id).stream()
                .map(n -> NodeRef.builder().id(n.id()).nameVi(n.nameVi()).nameEn(n.nameEn()).build())
                .toList();
    }

    @Override
    @Transactional
    public PracticeItemResponse save(String username, SavePracticeItemRequest request) {
        Users user = requireStudent(username);
        ResourceRow resource = kgGraphClient.findResource(request.getResourceId());
        if (resource == null) {
            throw new ResourceNotFoundException("Resource", request.getResourceId());
        }
        if (resource.skill() != null && !resource.skill().equals(request.getSkill())) {
            throw new BadRequestException("PRACTICE_SKILL_MISMATCH",
                    "Resource " + resource.id() + " is not a resource of " + request.getSkill());
        }
        UUID exerciseId = exerciseIdOf(resource.sqlRef());
        if (exerciseId == null || !exerciseRepository.existsById(exerciseId)) {
            throw new BadRequestException("PRACTICE_NO_EXERCISE",
                    "Resource " + resource.id() + " has no practice exercise");
        }

        // The error is kept only when the Resource really FIXES it (the request is not trusted for the KG path)
        String errorType = request.getErrorType();
        ErrorClassification error = null;
        if (errorType != null && resource.fixes().contains(errorType)) {
            error = kgGraphClient.classifyErrors(request.getSkill(), List.of(errorType)).stream()
                    .findFirst().orElse(null);
        }

        LearnerPracticeItem item = practiceItemRepository.findByUserIdAndResourceId(user.getId(), resource.id())
                .orElse(null);
        if (item == null) {
            item = LearnerPracticeItem.builder()
                    .userId(user.getId())
                    .resourceId(resource.id())
                    .source(SOURCE_PERSONALIZATION)
                    .status(STATUS_SUGGESTED)
                    .build();
        } else if (STATUS_DISMISSED.equals(item.getStatus())) {
            // Saved again on purpose: shown again
            item.setStatus(item.getAttemptCount() > 0 ? STATUS_DONE : STATUS_SUGGESTED);
        }
        item.setExerciseId(exerciseId);
        item.setSkill(request.getSkill());
        item.setMode(request.getMode());
        item.setKind(resource.kind());
        item.setNameVi(resource.nameVi());
        item.setNameEn(resource.nameEn());
        if (request.getReasonVi() != null && !request.getReasonVi().isBlank()) {
            item.setReasonVi(request.getReasonVi().strip());
        }
        if (error != null) {
            item.setErrorType(error.id());
            item.setErrorNameVi(error.nameVi());
            item.setErrorNameEn(error.nameEn());
        }
        return toResponse(practiceItemRepository.save(item));
    }

    @Override
    @Transactional
    public PracticeItemResponse recordChatSuggestion(UUID userId, String resourceId, String skill, String errorType,
                                                     UUID messageId) {
        ResourceRow resource = kgGraphClient.findResource(resourceId);
        if (resource == null) {
            return null;
        }
        UUID exerciseId = exerciseIdOf(resource.sqlRef());
        if (exerciseId == null || !exerciseRepository.existsById(exerciseId)) {
            return null;
        }
        String itemSkill = resource.skill() != null ? resource.skill() : skill;
        LearnerPracticeItem existing = practiceItemRepository.findByUserIdAndResourceId(userId, resource.id())
                .orElse(null);
        if (existing != null) {
            return toResponse(existing);
        }
        ErrorClassification error = null;
        if (errorType != null && resource.fixes().contains(errorType)) {
            error = kgGraphClient.classifyErrors(itemSkill, List.of(errorType)).stream().findFirst().orElse(null);
        }
        LearnerPracticeItem item = LearnerPracticeItem.builder()
                .userId(userId)
                .resourceId(resource.id())
                .exerciseId(exerciseId)
                .skill(itemSkill)
                .mode(error != null ? MODE_REPAIR : "BAND_UP")
                .kind(resource.kind())
                .nameVi(resource.nameVi())
                .nameEn(resource.nameEn())
                .errorType(error != null ? error.id() : null)
                .errorNameVi(error != null ? error.nameVi() : null)
                .errorNameEn(error != null ? error.nameEn() : null)
                .source(LearnerPracticeItem.SOURCE_CHAT)
                .sourceRef(messageId)
                .status(STATUS_SUGGESTED)
                .build();
        return toResponse(practiceItemRepository.save(item));
    }

    @Override
    @Transactional
    public PracticeItemResponse updateStatus(String username, UUID itemId, UpdatePracticeItemRequest request) {
        Users user = requireStudent(username);
        LearnerPracticeItem item = practiceItemRepository.findByIdAndUserId(itemId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Practice item", itemId));
        if (STATUS_DISMISSED.equals(request.getStatus())) {
            item.setStatus(STATUS_DISMISSED);
        } else if (STATUS_DISMISSED.equals(item.getStatus())) {
            // Brought back: done before if it has a graded attempt
            item.setStatus(item.getAttemptCount() > 0 ? STATUS_DONE : STATUS_SUGGESTED);
        }
        return toResponse(practiceItemRepository.save(item));
    }

    @Override
    public void recordSubmissionSuggestions(UUID submissionId) {
        UserSubmission submission = userSubmissionRepository.findByIdWithExerciseAndUser(submissionId).orElse(null);
        if (submission == null || submission.getStatus() != SubmissionStatus.GRADED
                || submission.getUser() == null || submission.getExercise() == null) {
            return;
        }
        Exercise exercise = submission.getExercise();
        String skill;
        if (exercise.getSkillType() == SkillType.WRITING) {
            skill = "SKILL_W";
        } else if (exercise.getSkillType() == SkillType.SPEAKING) {
            skill = "SKILL_S";
        } else {
            return;
        }
        List<String> errors = reportedErrors(submission.getAiStructuredFeedback());
        if (errors.isEmpty()) {
            return;
        }
        // The band of the result page: the overall band rounded down
        String band = submission.getAiScore() != null
                ? String.valueOf(submission.getAiScore().setScale(0, RoundingMode.FLOOR).intValue())
                : null;
        Users user = submission.getUser();
        KgRecommendationResponse recommendations = kgRecommendationService.getRecommendations(
                skill, String.join(",", errors), band, null, user.getUsername());
        if (recommendations.getRecommendations() == null) {
            return;
        }

        List<LearnerPracticeItem> toSave = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (RecommendationItem rec : recommendations.getRecommendations()) {
            if (!seen.add(rec.getResourceId())) {
                continue;   // one row per Resource: the first error it was recommended for
            }
            UUID exerciseId = exerciseIdOf(rec.getSqlRef());
            if (exerciseId == null || !exerciseRepository.existsById(exerciseId)) {
                continue;
            }
            LearnerPracticeItem item = practiceItemRepository.findByUserIdAndResourceId(user.getId(),
                    rec.getResourceId()).orElse(null);
            if (item == null) {
                item = LearnerPracticeItem.builder()
                        .userId(user.getId())
                        .resourceId(rec.getResourceId())
                        .status(STATUS_SUGGESTED)
                        .build();
            } else if (STATUS_DONE.equals(item.getStatus())) {
                // Done before, but the error is still there: to do again. A hidden item stays hidden.
                item.setStatus(STATUS_SUGGESTED);
            }
            item.setExerciseId(exerciseId);
            item.setSkill(skill);
            item.setMode(MODE_REPAIR);
            item.setKind(rec.getKind());
            item.setNameVi(rec.getNameVi());
            item.setNameEn(rec.getNameEn());
            item.setSource(SOURCE_SUBMISSION);
            item.setSourceRef(submission.getId());
            item.setReasonVi(null);
            if (rec.getPath() != null) {
                NodeRef err = rec.getPath().getErrorType();
                NodeRef sub = rec.getPath().getSubSkill();
                NodeRef crit = rec.getPath().getCriterion();
                item.setErrorType(err != null ? err.getId() : null);
                item.setErrorNameVi(err != null ? err.getNameVi() : null);
                item.setErrorNameEn(err != null ? err.getNameEn() : null);
                item.setSubSkillId(sub != null ? sub.getId() : null);
                item.setSubSkillNameVi(sub != null ? sub.getNameVi() : null);
                item.setCriterionId(crit != null ? crit.getId() : null);
                item.setCriterionNameEn(crit != null ? crit.getNameEn() : null);
            }
            toSave.add(item);
        }
        practiceItemRepository.saveAll(toSave);
    }

    @Override
    @Transactional
    public void recordAttempt(UUID userId, UUID exerciseId, UUID submissionId, BigDecimal score,
                              BigDecimal maxScore) {
        if (userId == null || exerciseId == null) {
            return;
        }
        List<LearnerPracticeItem> items = practiceItemRepository.findByUserIdAndExerciseId(userId, exerciseId);
        if (items.isEmpty()) {
            return;
        }
        BigDecimal percentage = score != null && maxScore != null && maxScore.signum() > 0
                ? score.multiply(BigDecimal.valueOf(100)).divide(maxScore, 2, RoundingMode.HALF_UP)
                : null;
        LocalDateTime now = LocalDateTime.now();
        for (LearnerPracticeItem item : items) {
            item.setAttemptCount(item.getAttemptCount() + 1);
            item.setLastSubmissionId(submissionId);
            item.setLastPercentage(percentage);
            item.setStatus(STATUS_DONE);
            if (item.getCompletedAt() == null) {
                item.setCompletedAt(now);
            }
        }
        practiceItemRepository.saveAll(items);
    }

    private Users requireStudent(String username) {
        Users user = userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
        if (user.getRole() != Role.STUDENT) {
            throw new ForbiddenException("Only students have a practice list");
        }
        return user;
    }

    /** {@code exercises:<uuid>} to the uuid; null for another reference. */
    static UUID exerciseIdOf(String sqlRef) {
        if (sqlRef == null || !sqlRef.startsWith(SQL_REF_PREFIX)) {
            return null;
        }
        try {
            return UUID.fromString(sqlRef.substring(SQL_REF_PREFIX.length()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Distinct error codes of the evidence of every criterion, in feedback order, at most {@link #MAX_ERRORS}. */
    static List<String> reportedErrors(Map<String, Object> feedback) {
        Set<String> errors = new LinkedHashSet<>();
        if (feedback == null || !(feedback.get("criteria") instanceof Map<?, ?> criteria)) {
            return List.of();
        }
        for (Object body : criteria.values()) {
            if (!(body instanceof Map<?, ?> criterion) || !(criterion.get("evidence") instanceof Iterable<?> list)) {
                continue;
            }
            for (Object ev : list) {
                if (ev instanceof Map<?, ?> evidence) {
                    Object code = evidence.get("error_type");
                    if (code == null) {
                        code = evidence.get("errorType");
                    }
                    if (code instanceof String s && !s.isBlank()) {
                        errors.add(s);
                    }
                }
            }
        }
        return errors.stream().limit(MAX_ERRORS).toList();
    }

    private static NodeRef node(String id, String nameVi, String nameEn) {
        return id == null ? null : NodeRef.builder().id(id).nameVi(nameVi).nameEn(nameEn).build();
    }

    private static PracticeItemResponse toResponse(LearnerPracticeItem item) {
        return PracticeItemResponse.builder()
                .id(item.getId())
                .resourceId(item.getResourceId())
                .exerciseId(item.getExerciseId())
                .skill(item.getSkill())
                .mode(item.getMode())
                .kind(item.getKind())
                .nameVi(item.getNameVi())
                .nameEn(item.getNameEn())
                .errorType(node(item.getErrorType(), item.getErrorNameVi(), item.getErrorNameEn()))
                .subSkill(node(item.getSubSkillId(), item.getSubSkillNameVi(), null))
                .criterion(node(item.getCriterionId(), null, item.getCriterionNameEn()))
                .reasonVi(item.getReasonVi())
                .source(item.getSource())
                .sourceRef(item.getSourceRef())
                .status(item.getStatus())
                .attemptCount(item.getAttemptCount())
                .lastSubmissionId(item.getLastSubmissionId())
                .lastPercentage(item.getLastPercentage())
                .createdAt(item.getCreatedAt())
                .updatedAt(item.getUpdatedAt())
                .completedAt(item.getCompletedAt())
                .build();
    }
}
