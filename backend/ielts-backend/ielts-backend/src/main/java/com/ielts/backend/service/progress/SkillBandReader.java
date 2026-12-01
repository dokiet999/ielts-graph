package com.ielts.backend.service.progress;

import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.UserSubmission;
import com.ielts.backend.enums.SkillType;
import com.ielts.backend.enums.SubmissionStatus;
import com.ielts.backend.repository.UserSubmissionRepository;
import com.ielts.backend.service.grading.BandConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Current band of a learner in each skill: the mean band of the last {@value #RECENT} graded attempts.
 * Writing and Speaking use the AI band; Reading and Listening convert the score of exercises that belong to a
 * course (the KG practice drills have no lesson and are left out, as they are not IELTS passages), capped by the band
 * range of the section the passage is in.
 */
@Component
@RequiredArgsConstructor
public class SkillBandReader {

    public static final int RECENT = 3;

    private final UserSubmissionRepository userSubmissionRepository;
    private final BandConverter bandConverter;

    /** Skills without a graded attempt are absent. */
    public Map<SkillType, Double> currentBands(UUID userId) {
        Map<SkillType, List<Double>> recent = new EnumMap<>(SkillType.class);
        // Newest first
        for (UserSubmission s : userSubmissionRepository.findByUserIdWithExercise(userId)) {
            Double band = bandOf(s);
            if (band == null) {
                continue;
            }
            List<Double> bands = recent.computeIfAbsent(s.getExercise().getSkillType(), k -> new ArrayList<>());
            if (bands.size() < RECENT) {
                bands.add(band);
            }
        }
        Map<SkillType, Double> out = new EnumMap<>(SkillType.class);
        recent.forEach((skill, bands) -> out.put(skill,
                round2(bands.stream().mapToDouble(Double::doubleValue).average().orElseThrow())));
        return out;
    }

    private Double bandOf(UserSubmission s) {
        if (s.getStatus() != SubmissionStatus.GRADED || s.getScore() == null) {
            return null;
        }
        Exercise exercise = s.getExercise();
        SkillType skill = exercise.getSkillType();
        if (skill == SkillType.WRITING || skill == SkillType.SPEAKING) {
            return s.getScore().doubleValue();
        }
        if (exercise.getLesson() == null || s.getMaxScore() == null || s.getMaxScore().signum() <= 0) {
            return null;
        }
        Double band = bandConverter.convert(skill, s.getScore().intValue(), s.getMaxScore().intValue());
        return band == null ? null : capBySection(band, exercise.getLesson().getSection());
    }

    /**
     * A short practice passage is scaled to 40 questions, so 10/10 on a band 4.0-5.0 passage would read as band 9.
     * Doing well on a passage of a band section only shows the learner reaches that level: the estimate is capped at
     * half a band above the section's range. Sections without a range (introduction, mock tests) are not capped.
     */
    static double capBySection(double band, Section section) {
        if (section == null || section.getBandMax() == null) {
            return band;
        }
        return Math.min(band, Math.min(9.0, section.getBandMax().doubleValue() + 0.5));
    }

    /** IELTS rounding to the nearest half band (6.25 -> 6.5, 6.75 -> 7.0). */
    public static double roundHalf(double band) {
        return Math.round(band * 2) / 2.0;
    }

    /** The band section whose range holds the band (rounded to a half band); null when none does. */
    public static UUID sectionFor(List<Section> sections, Double band) {
        if (band == null) {
            return null;
        }
        BigDecimal rounded = BigDecimal.valueOf(Math.max(1.0, roundHalf(band)));
        for (Section s : sections) {
            if (s.getBandMin() != null && s.getBandMax() != null
                    && s.getBandMin().compareTo(rounded) <= 0 && rounded.compareTo(s.getBandMax()) <= 0) {
                return s.getId();
            }
        }
        return null;
    }

    private static double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
