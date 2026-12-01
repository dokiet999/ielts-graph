package com.ielts.backend.service.profile;

import com.ielts.backend.dto.response.PersonalizationResponse.SkillTarget;
import com.ielts.backend.dto.response.PersonalizationResponse.Targets;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TargetPlannerTest {

    private static Map<String, Double> suggested(Targets t) {
        return t.getSkills().stream()
                .filter(s -> s.getSuggestedBand() != null)
                .collect(java.util.stream.Collectors.toMap(SkillTarget::getSkill, SkillTarget::getSuggestedBand));
    }

    @Test
    void overallOf_usesTheIeltsRounding() {
        assertThat(TargetPlanner.overallOf(List.of(8.0, 7.5, 6.0, 6.5))).isEqualTo(7.0);
        assertThat(TargetPlanner.overallOf(List.of(6.5, 6.5, 5.0, 7.0))).isEqualTo(6.5);   // 6.25
        assertThat(TargetPlanner.overallOf(List.of(6.0, 6.0, 6.0, 6.5))).isEqualTo(6.0);   // 6.125
    }

    @Test
    void strongReceptiveSkills_letWritingAndSpeakingStayBelowTheOverallTarget() {
        Targets t = TargetPlanner.plan(7.0,
                Map.of("LISTENING", 8.0, "READING", 7.5, "WRITING", 6.0, "SPEAKING", 6.5), Map.of());

        assertThat(t.getCurrentOverall()).isEqualTo(7.0);
        assertThat(suggested(t)).containsExactlyInAnyOrderEntriesOf(
                Map.of("LISTENING", 8.0, "READING", 7.5, "WRITING", 6.0, "SPEAKING", 6.5));
    }

    @Test
    void theLowestSkillsGoUpFirst_andNoSkillIsLowered() {
        Targets t = TargetPlanner.plan(7.0,
                Map.of("LISTENING", 7.5, "READING", 7.0, "WRITING", 5.5, "SPEAKING", 6.0), Map.of());

        Map<String, Double> s = suggested(t);
        // 7.5 + 7.0 + 6.0 + 6.5 = 27 -> 6.75 -> 7.0: Writing and Speaking up by 0.5 each
        assertThat(s).containsEntry("WRITING", 6.0).containsEntry("SPEAKING", 6.5)
                .containsEntry("LISTENING", 7.5).containsEntry("READING", 7.0);
        assertThat(TargetPlanner.overallOf(List.copyOf(s.values()))).isGreaterThanOrEqualTo(7.0);
    }

    @Test
    void aSkillWithoutDataStartsAtTheOverallTarget_andCurrentBandsAreRoundedDown() {
        Targets t = TargetPlanner.plan(6.5, Map.of("WRITING", 6.17, "SPEAKING", 5.83), Map.of("WRITING", 7.0));

        Map<String, Double> s = suggested(t);
        assertThat(s.get("READING")).isEqualTo(6.5);
        assertThat(s.get("LISTENING")).isEqualTo(6.5);
        assertThat(s.get("WRITING")).isGreaterThanOrEqualTo(6.0);
        assertThat(s.get("SPEAKING")).isGreaterThanOrEqualTo(5.5);
        assertThat(t.getCurrentOverall()).isNull();
        assertThat(t.getSkills()).filteredOn(x -> x.getSkill().equals("WRITING"))
                .singleElement().extracting(SkillTarget::getTargetBand).isEqualTo(7.0);
    }

    @Test
    void withoutAnOverallTarget_thereIsNoSuggestion() {
        Targets t = TargetPlanner.plan(null, Map.of("WRITING", 6.0), Map.of("WRITING", 7.0));

        assertThat(t.getOverallTarget()).isNull();
        assertThat(t.getSkills()).extracting(SkillTarget::getSkill)
                .containsExactly("READING", "LISTENING", "WRITING", "SPEAKING");
        assertThat(t.getSkills()).allSatisfy(x -> assertThat(x.getSuggestedBand()).isNull());
    }
}
