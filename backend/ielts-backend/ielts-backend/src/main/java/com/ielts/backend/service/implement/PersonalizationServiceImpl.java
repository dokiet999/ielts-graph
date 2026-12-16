package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.TargetBandRequest;
import com.ielts.backend.dto.response.DiagnosisResponse;
import com.ielts.backend.dto.response.PersonalizationResponse;
import com.ielts.backend.dto.response.PersonalizationResponse.SkillProfile;
import com.ielts.backend.dto.response.PersonalizationResponse.Targets;
import com.ielts.backend.entity.LearnerSkillState;
import com.ielts.backend.entity.LearnerTargetBand;
import com.ielts.backend.entity.Users;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.LearnerSkillStateRepository;
import com.ielts.backend.repository.LearnerTargetBandRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.LearnerProfileService;
import com.ielts.backend.service.PersonalizationService;
import com.ielts.backend.service.kg.KgGraphClient;
import com.ielts.backend.service.kg.KgGraphClient.ErrorTypeRow;
import com.ielts.backend.service.kg.KgGraphClient.PrerequisiteRow;
import com.ielts.backend.service.kg.KgGraphClient.SkillStructureRow;
import com.ielts.backend.service.kg.KgGraphClient.SubSkillResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.TopicResourceRow;
import com.ielts.backend.service.profile.AttemptDiagnoser;
import com.ielts.backend.service.profile.PersonalizationAssembler;
import com.ielts.backend.service.profile.PersonalizationAssembler.GradedAttempt;
import com.ielts.backend.service.profile.PersonalizationAssembler.MasteryState;
import com.ielts.backend.service.profile.RecommendationPlanner.KgV1;
import com.ielts.backend.service.profile.RecommendationPlanner.TopicPrompt;
import com.ielts.backend.service.profile.TargetPlanner;
import com.ielts.backend.service.progress.SkillBandReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PersonalizationServiceImpl implements PersonalizationService {

    private static final List<SkillType> AI_GRADED_SKILLS = List.of(SkillType.WRITING, SkillType.SPEAKING);
    private static final BigDecimal HALF_BAND = new BigDecimal("0.5");
    /** learner_target_band.skill_type of the overall target. */
    private static final String OVERALL = "OVERALL";

    private final UserRepository userRepository;
    private final UserSubmissionRepository userSubmissionRepository;
    private final LearnerSkillStateRepository learnerSkillStateRepository;
    private final LearnerTargetBandRepository learnerTargetBandRepository;
    private final LearnerProfileService learnerProfileService;
    private final KgGraphClient kgGraphClient;
    private final ExerciseRepository exerciseRepository;
    private final SkillBandReader skillBandReader;

    @Override
    public PersonalizationResponse getPersonalization(String username) {
        Users user = currentUser(username);

        // Submissions graded while the Knowledge Graph was down are applied now, in order
        for (UUID submissionId : userSubmissionRepository.findIdsNotInProfile(
                user.getId(), SubmissionStatus.GRADED, AI_GRADED_SKILLS)) {
            learnerProfileService.applySubmission(submissionId);
        }

        Map<String, MasteryState> states = new HashMap<>();
        for (LearnerSkillState s : learnerSkillStateRepository.findByUserIdOrderBySubskillIdAsc(user.getId())) {
            states.put(s.getSubskillId(), new MasteryState(s.getMastery(), s.getEvidence()));
        }
        Map<String, Double> targets = new HashMap<>();
        for (LearnerTargetBand t : learnerTargetBandRepository.findByUserId(user.getId())) {
            targets.put(t.getSkillType(), t.getTargetBand().doubleValue());
        }
        List<UserSubmission> graded = userSubmissionRepository.findGradedWithFeedback(
                user.getId(), SubmissionStatus.GRADED, AI_GRADED_SKILLS);
        // Graded attempts per prompt, for the topic prompts
        Map<UUID, Integer> attemptsByExercise = new HashMap<>();
        graded.forEach(s -> attemptsByExercise.merge(s.getExercise().getId(), 1, Integer::sum));
        List<PrerequisiteRow> prerequisites = kgGraphClient.findPrerequisites();
        List<ErrorTypeRow> errorTypes = kgGraphClient.findErrorTypes();
        List<TopicResourceRow> topicResources = kgGraphClient.findTopicResources();

        List<SkillProfile> skills = new ArrayList<>();
        for (SkillType skill : AI_GRADED_SKILLS) {
            String kgSkill = kgSkillOf(skill);
            List<UserSubmission> ofSkill = graded.stream()
                    .filter(s -> s.getExercise().getSkillType() == skill)
                    .toList();
            List<GradedAttempt> attempts = ofSkill.stream().map(PersonalizationServiceImpl::attemptOf).toList();
            List<SubSkillResourceRow> resources = kgGraphClient.findSubSkillResources(kgSkill);
            List<SkillStructureRow> structure = kgGraphClient.findSkillStructure(kgSkill);
            KgV1 v1 = KgV1.of(kgGraphClient.findBandDescriptors(kgSkill), errorTypes, topicResources)
                    .withPrompts(topicPrompts(skill, attemptsByExercise));
            List<String> sqlRefs = new ArrayList<>(resources.stream().map(SubSkillResourceRow::sqlRef).toList());
            topicResources.forEach(r -> sqlRefs.add(r.sqlRef()));
            Map<UUID, Integer> practiced = practicedCounts(user.getId(), sqlRefs);
            Double target = targets.get(skill.name());
            SkillProfile profile = PersonalizationAssembler.assemble(skill.name(), kgSkill, target, attempts, states,
                    structure, resources, prerequisites, practiced, v1);
            if (!ofSkill.isEmpty()) {
                UserSubmission latest = ofSkill.get(ofSkill.size() - 1);
                profile.setLatestDiagnosis(AttemptDiagnoser.diagnose(latest.getId(), skill.name(), kgSkill, target,
                        latest.getScore(), latest.getAiStructuredFeedback(), latest.getAnswers(),
                        attempts.subList(0, attempts.size() - 1), structure, v1, states, resources, practiced));
            }
            skills.add(profile);
        }
        return PersonalizationResponse.builder().skills(skills).targets(targetsOf(user.getId(), targets)).build();
    }

    /** Overall target and the target of each skill, with the suggested split of the overall target. */
    private Targets targetsOf(UUID userId, Map<String, Double> targets) {
        Map<String, Double> current = new HashMap<>();
        skillBandReader.currentBands(userId).forEach((skill, band) -> current.put(skill.name(), band));
        return TargetPlanner.plan(targets.get(OVERALL), current, targets);
    }

    private List<TopicPrompt> topicPrompts(SkillType skill, Map<UUID, Integer> attemptsByExercise) {
        return exerciseRepository.findTopicPrompts(skill.name()).stream()
                .map(r -> new TopicPrompt(r.getTopicId(), r.getExerciseId(), r.getTitle(),
                        r.getBandMin() != null ? r.getBandMin().doubleValue() : null,
                        r.getBandMax() != null ? r.getBandMax().doubleValue() : null,
                        attemptsByExercise.getOrDefault(r.getExerciseId(), 0)))
                .toList();
    }

    @Override
    public PersonalizationResponse setTargetBand(String username, TargetBandRequest request) {
        Users user = currentUser(username);
        String skill = request.getSkill().trim().toUpperCase();
        if (!skill.equals(OVERALL) && !TargetPlanner.SKILLS.contains(skill)) {
            throw new BadRequestException("INVALID_SKILL",
                    "skill must be OVERALL, READING, LISTENING, WRITING or SPEAKING");
        }
        BigDecimal band = request.getTargetBand();
        if (band.remainder(HALF_BAND).compareTo(BigDecimal.ZERO) != 0) {
            throw new BadRequestException("INVALID_TARGET_BAND", "targetBand must be a multiple of 0.5");
        }
        learnerTargetBandRepository.save(LearnerTargetBand.builder()
                .userId(user.getId())
                .skillType(skill)
                .targetBand(band)
                .build());
        return getPersonalization(username);
    }

    @Override
    public DiagnosisResponse getDiagnosis(String username, UUID submissionId) {
        Users user = currentUser(username);
        UserSubmission submission = userSubmissionRepository.findByIdWithExerciseAndUser(submissionId)
                .filter(s -> s.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));
        SkillType skill = submission.getExercise().getSkillType();
        if (!AI_GRADED_SKILLS.contains(skill) || submission.getStatus() != SubmissionStatus.GRADED
                || submission.getAiStructuredFeedback() == null) {
            return null;
        }
        String kgSkill = kgSkillOf(skill);
        // Earlier graded attempts of the skill, for the errors that recur
        List<GradedAttempt> previous = new ArrayList<>();
        for (UserSubmission s : userSubmissionRepository.findGradedWithFeedback(
                user.getId(), SubmissionStatus.GRADED, List.of(skill))) {
            if (s.getId().equals(submissionId)) {
                break;
            }
            previous.add(attemptOf(s));
        }
        Map<String, MasteryState> states = new HashMap<>();
        for (LearnerSkillState s : learnerSkillStateRepository.findByUserIdOrderBySubskillIdAsc(user.getId())) {
            states.put(s.getSubskillId(), new MasteryState(s.getMastery(), s.getEvidence()));
        }
        Double target = learnerTargetBandRepository.findByUserId(user.getId()).stream()
                .filter(t -> t.getSkillType().equals(skill.name()))
                .map(t -> t.getTargetBand().doubleValue())
                .findFirst().orElse(null);
        List<SubSkillResourceRow> resources = kgGraphClient.findSubSkillResources(kgSkill);
        KgV1 v1 = KgV1.of(kgGraphClient.findBandDescriptors(kgSkill), kgGraphClient.findErrorTypes(), List.of());
        return AttemptDiagnoser.diagnose(submissionId, skill.name(), kgSkill, target, submission.getScore(),
                submission.getAiStructuredFeedback(), submission.getAnswers(), previous,
                kgGraphClient.findSkillStructure(kgSkill), v1, states, resources,
                practicedCounts(user.getId(), resources.stream().map(SubSkillResourceRow::sqlRef).toList()));
    }

    private static String kgSkillOf(SkillType skill) {
        return skill == SkillType.WRITING ? "SKILL_W" : "SKILL_S";
    }

    private static GradedAttempt attemptOf(UserSubmission s) {
        return PersonalizationAssembler.attemptOf(s.getId(),
                s.getGradedAt() != null ? s.getGradedAt() : s.getSubmittedAt(),
                s.getScore(), s.getAiStructuredFeedback(), s.getAnswers(), topicOf(s));
    }

    /** KG Topic of the prompt of a submission (exercises.content.topic, KG v1), or null. */
    private static String topicOf(UserSubmission submission) {
        Map<String, Object> content = submission.getExercise().getContent();
        return content != null && content.get("topic") instanceof String topic && !topic.isBlank() ? topic : null;
    }

    /** Graded attempts of the learner on the exercises behind the Resources. */
    private Map<UUID, Integer> practicedCounts(UUID userId, List<String> sqlRefs) {
        List<UUID> exerciseIds = sqlRefs.stream()
                .map(PersonalizationAssembler::exerciseIdOf)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<UUID, Integer> counts = new HashMap<>();
        if (exerciseIds.isEmpty()) {
            return counts;
        }
        for (UserSubmissionRepository.SubmissionScore score
                : userSubmissionRepository.findScoresByUserIdAndExerciseIds(userId, exerciseIds)) {
            if (score.getStatus() == SubmissionStatus.GRADED) {
                counts.merge(score.getExerciseId(), 1, Integer::sum);
            }
        }
        return counts;
    }

    private Users currentUser(String username) {
        return userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
    }
}
