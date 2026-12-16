package com.ielts.backend.service.progress;

import com.ielts.backend.entity.Section;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SkillBandReaderTest {

    private static Section section(String min, String max) {
        return Section.builder().id(UUID.randomUUID())
                .bandMin(min != null ? new BigDecimal(min) : null)
                .bandMax(max != null ? new BigDecimal(max) : null)
                .build();
    }

    @Test
    void aPerfectScoreOnAnEasyPassageOnlyShowsTheLevelOfItsSection() {
        // 10/10 on a 4.0-5.0 passage converts to 9.0 once scaled to 40 questions
        assertThat(SkillBandReader.capBySection(9.0, section("4.0", "5.0"))).isEqualTo(5.5);
        assertThat(SkillBandReader.capBySection(9.0, section("7.5", "9.0"))).isEqualTo(9.0);
        // A low score is not raised, and a section without a range (introduction, mock tests) is not capped
        assertThat(SkillBandReader.capBySection(4.0, section("6.5", "7.0"))).isEqualTo(4.0);
        assertThat(SkillBandReader.capBySection(8.5, section(null, null))).isEqualTo(8.5);
        assertThat(SkillBandReader.capBySection(8.5, null)).isEqualTo(8.5);
    }

    @Test
    void writingBand_countsTask2Double_andUsesTheOnlyTaskThereIs() {
        assertThat(SkillBandReader.writingBand(4.5, 7.0)).isEqualTo((4.5 + 14.0) / 3);
        assertThat(SkillBandReader.writingBand(null, 7.0)).isEqualTo(7.0);
        assertThat(SkillBandReader.writingBand(5.0, null)).isEqualTo(5.0);
        assertThat(SkillBandReader.writingBand(null, null)).isNull();
    }

    @Test
    void sectionFor_findsTheSectionThatHoldsTheRoundedBand() {
        Section low = section("4.0", "5.0");
        Section mid = section("5.5", "6.0");
        Section intro = section(null, null);
        List<Section> sections = List.of(intro, low, mid);

        assertThat(SkillBandReader.sectionFor(sections, 5.83)).isEqualTo(mid.getId());   // rounds to 6.0
        assertThat(SkillBandReader.sectionFor(sections, 5.2)).isEqualTo(low.getId());    // rounds to 5.0
        assertThat(SkillBandReader.sectionFor(sections, 8.0)).isNull();
        assertThat(SkillBandReader.sectionFor(sections, null)).isNull();
    }
}
