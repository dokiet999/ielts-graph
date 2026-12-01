package com.ielts.backend.service.profile;

import com.ielts.backend.dto.response.PersonalizationResponse.SkillTarget;
import com.ielts.backend.dto.response.PersonalizationResponse.Targets;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Splits an overall target into a target per skill. The IELTS overall band is the mean of the four skills rounded
 * to the nearest half band (6.25 -> 6.5), so a learner aiming at 7.0 with Listening 8.0 and Reading 7.5 can reach it
 * with Writing 6.0 and Speaking 6.5. Pure.
 * <p>
 * Each skill starts at its current band (rounded down to a half band), or at the overall target without data; then
 * the lowest skill (at equal bands, the one raised fewer times) goes up by 0.5 until the overall band reaches the
 * target. A skill already above the target is never lowered.
 */
public final class TargetPlanner {

    public static final List<String> SKILLS = List.of("READING", "LISTENING", "WRITING", "SPEAKING");
    private static final int MAX_STEPS = 64;

    private TargetPlanner() {
    }

    /**
     * @param overallTarget the learner's overall target; null when not set
     * @param current       current band by skill (READING, LISTENING, WRITING, SPEAKING); missing without data
     * @param targets       targets set by the learner, by skill
     */
    public static Targets plan(Double overallTarget, Map<String, Double> current, Map<String, Double> targets) {
        Map<String, Double> suggested = overallTarget == null ? Map.of() : suggest(overallTarget, current);
        List<SkillTarget> skills = new ArrayList<>();
        for (String skill : SKILLS) {
            skills.add(SkillTarget.builder()
                    .skill(skill)
                    .currentBand(current.get(skill))
                    .targetBand(targets.get(skill))
                    .suggestedBand(suggested.get(skill))
                    .build());
        }
        boolean allKnown = SKILLS.stream().allMatch(current::containsKey);
        return Targets.builder()
                .overallTarget(overallTarget)
                .currentOverall(allKnown ? overallOf(SKILLS.stream().map(current::get).toList()) : null)
                .skills(skills)
                .build();
    }

    static Map<String, Double> suggest(double overallTarget, Map<String, Double> current) {
        Map<String, Double> working = new LinkedHashMap<>();
        for (String skill : SKILLS) {
            Double band = current.get(skill);
            working.put(skill, band != null ? floorHalf(band) : overallTarget);
        }
        Map<String, Integer> raises = new LinkedHashMap<>();
        for (int i = 0; i < MAX_STEPS && overallOf(List.copyOf(working.values())) < overallTarget; i++) {
            // The lowest skill; at equal bands the one raised fewer times, so the effort is shared
            String lowest = null;
            for (String skill : SKILLS) {
                if (working.get(skill) >= 9.0) {
                    continue;
                }
                if (lowest == null || working.get(skill) < working.get(lowest)
                        || (working.get(skill).equals(working.get(lowest))
                        && raises.getOrDefault(skill, 0) < raises.getOrDefault(lowest, 0))) {
                    lowest = skill;
                }
            }
            if (lowest == null) {
                break;
            }
            working.merge(lowest, 0.5, Double::sum);
            raises.merge(lowest, 1, Integer::sum);
        }
        return working;
    }

    /** IELTS overall band: mean rounded to the nearest half band, x.25 and x.75 rounding up. */
    public static double overallOf(List<Double> bands) {
        double mean = bands.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        return Math.round(mean * 2) / 2.0;
    }

    static double floorHalf(double band) {
        return Math.floor(band * 2) / 2.0;
    }
}
