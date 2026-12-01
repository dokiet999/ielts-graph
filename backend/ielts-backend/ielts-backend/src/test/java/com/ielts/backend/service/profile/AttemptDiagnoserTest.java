package com.ielts.backend.service.profile;

import com.ielts.backend.dto.response.DiagnosisResponse;
import com.ielts.backend.dto.response.DiagnosisResponse.Action;
import com.ielts.backend.dto.response.DiagnosisResponse.Bottleneck;
import com.ielts.backend.dto.response.DiagnosisResponse.RaiseStep;
import com.ielts.backend.service.kg.KgGraphClient.BandDescriptorRow;
import com.ielts.backend.service.kg.KgGraphClient.ErrorTypeRow;
import com.ielts.backend.service.kg.KgGraphClient.SkillStructureRow;
import com.ielts.backend.service.kg.KgGraphClient.SubSkillResourceRow;
import com.ielts.backend.service.profile.PersonalizationAssembler.GradedAttempt;
import com.ielts.backend.service.profile.PersonalizationAssembler.MasteryState;
import com.ielts.backend.service.profile.RecommendationPlanner.KgV1;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AttemptDiagnoserTest {

    private static final List<SkillStructureRow> WRITING = List.of(
            row("CRIT_W_TR", "SUB_IDEA_DEV", "ERR_UNDERDEVELOPED"),
            row("CRIT_W_CC", "SUB_LINKING", "ERR_LINKER_MISUSE"),
            row("CRIT_W_LR", "SUB_WORD_CHOICE", "ERR_WORD_CHOICE"),
            row("CRIT_W_LR", "SUB_LESS_COMMON_VOCAB", null),
            row("CRIT_W_LR", "SUB_SPELLING_WORDFORM", "ERR_SPELLING"),
            row("CRIT_W_GRA", "SUB_ARTICLE", "ERR_ARTICLE"),
            row("CRIT_W_GRA", "SUB_GRAMMAR_RANGE", null));

    private static final List<SubSkillResourceRow> RESOURCES = List.of(
            res("SUB_ARTICLE", "RES_W_ARTICLE_01", 1, "drill", List.of("ERR_ARTICLE"), List.of(5, 6)),
            res("SUB_ARTICLE", "RES_LESSON_ARTICLE_01", 2, "lesson", List.of("ERR_ARTICLE"), List.of(5, 6)),
            res("SUB_LESS_COMMON_VOCAB", "RES_LESSON_LESS_COMMON_VOCAB_01", 3, "lesson", List.of(), List.of(6, 7)),
            res("SUB_LESS_COMMON_VOCAB", "RES_STRETCH_W_LR_01", 4, "stretch", List.of(), List.of(6, 7, 8)),
            res("SUB_GRAMMAR_RANGE", "RES_LESSON_GRAMMAR_RANGE_01", 5, "lesson", List.of(), List.of(5, 6)),
            res("SUB_SPELLING_WORDFORM", "RES_W_PROOFREAD_STRAT_01", 6, "strategy", List.of("ERR_SPELLING"),
                    List.of(5, 6, 7)));

    private static final KgV1 V1 = KgV1.of(
            List.of(
                    new BandDescriptorRow("CRIT_W_LR", "BD_W_LR_6", 6, "đủ từ để bàn chủ đề, thử dùng từ ít phổ biến.",
                            "adequate range.", List.of("SUB_LESS_COMMON_VOCAB", "SUB_WORD_CHOICE")),
                    new BandDescriptorRow("CRIT_W_LR", "BD_W_LR_7", 7, "dùng từ ít phổ biến, có ý thức văn phong.",
                            "less common items.", List.of("SUB_LESS_COMMON_VOCAB")),
                    new BandDescriptorRow("CRIT_W_GRA", "BD_W_GRA_6", 6, "kết hợp câu đơn và câu phức.",
                            "mix of simple and complex.", List.of("SUB_GRAMMAR_RANGE")),
                    new BandDescriptorRow("CRIT_W_GRA", "BD_W_GRA_7", 7, "nhiều cấu trúc phức, phần lớn câu không lỗi.",
                            "variety of complex structures.", List.of("SUB_GRAMMAR_RANGE"))),
            List.of(new ErrorTypeRow("ERR_ARTICLE", true, "grammar"),
                    new ErrorTypeRow("ERR_SPELLING", false, "lexis"),
                    new ErrorTypeRow("ERR_WORD_CHOICE", true, "lexis")),
            List.of());

    private static SkillStructureRow row(String crit, String sub, String err) {
        return new SkillStructureRow(crit, crit + " vi", crit + " en", sub, sub + " vi", sub + " en", err,
                err != null ? err + " vi" : null, err != null ? err + " en" : null);
    }

    private static String sqlRef(int n) {
        return String.format("exercises:62000000-0000-0000-0000-%012d", n);
    }

    private static SubSkillResourceRow res(String sub, String id, int n, String kind, List<String> fixes,
                                           List<Integer> bands) {
        return new SubSkillResourceRow(sub, id, id + " vi", id + " en", sqlRef(n), fixes, bands, kind, List.of());
    }

    /** Evidence item of the structured feedback. */
    private static Map<String, Object> ev(String errorType, String quote) {
        return Map.of("error_type", errorType, "quote", quote, "suggestion", "Sửa: " + quote);
    }

    private static Map<String, Object> crit(int band, Map<?, ?>... evidence) {
        return Map.of("band", band, "comment", "c", "evidence", List.of(evidence));
    }

    private static Map<String, Object> feedback(Map<String, Object> criteria) {
        return Map.of("criteria", criteria);
    }

    private static Map<String, Object> criteria(Object... pairs) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.put((String) pairs[i], pairs[i + 1]);
        }
        return out;
    }

    private static DiagnosisResponse diagnose(Map<String, Object> feedback, Double target, List<GradedAttempt> previous,
                                              Map<String, MasteryState> states) {
        return AttemptDiagnoser.diagnose(UUID.randomUUID(), "WRITING", "SKILL_W", target, null, feedback, null,
                previous, WRITING, V1, states, RESOURCES, Map.of());
    }

    private static GradedAttempt previous(String... errors) {
        return new GradedAttempt(UUID.randomUUID(), LocalDateTime.of(2026, 11, 1, 10, 0), 6.0, Map.of(),
                Set.of(errors));
    }

    @Test
    void overallOf_usesTheIeltsRounding() {
        assertThat(AttemptDiagnoser.overallOf(Map.of("a", 6, "b", 6, "c", 6, "d", 7))).isEqualTo(6.5);
        assertThat(AttemptDiagnoser.overallOf(Map.of("a", 6, "b", 6, "c", 5, "d", 6))).isEqualTo(6.0);
        assertThat(AttemptDiagnoser.overallOf(Map.of("a", 6, "b", 6, "c", 5, "d", 5))).isEqualTo(5.5);
    }

    @Test
    void belowTarget_planRaisesTheLowestCriteriaUntilTheOverallReachesTheTarget() {
        // 6 + 6 + 5 + 5 = 5.5; target 6.5 needs a mean of 6.25: LR and GRA to 6, then one more criterion to 7
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(6), "CRIT_W_CC", crit(6),
                "CRIT_W_LR", crit(5, ev("ERR_WORD_CHOICE", "make a crime")),
                "CRIT_W_GRA", crit(5, ev("ERR_ARTICLE", "the society"), ev("ERR_ARTICLE", "a information"))));

        DiagnosisResponse d = diagnose(fb, 6.5, List.of(), Map.of());

        assertThat(d.getStatus()).isEqualTo("BELOW_TARGET");
        assertThat(d.getOverallBand()).isEqualTo(5.5);
        assertThat(d.getAimBand()).isEqualTo(6.5);
        assertThat(d.getProjectedBand()).isGreaterThanOrEqualTo(6.5);
        // GRA first: same band as LR but more errors
        assertThat(d.getPlan()).extracting(p -> p.getCriterion().getId())
                .containsExactly("CRIT_W_GRA", "CRIT_W_LR", "CRIT_W_TR");
        assertThat(d.getPlan()).extracting(RaiseStep::getFromBand, RaiseStep::getToBand)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(5, 6), org.assertj.core.groups.Tuple.tuple(5, 6),
                        org.assertj.core.groups.Tuple.tuple(6, 7));
        assertThat(d.getHeadlineVi()).contains("mục tiêu của bạn là 6.5").contains("CRIT_W_GRA en từ 5 lên 6");
    }

    @Test
    void cause_errorsWhenTwoOrMoreErrors_rangeWhenNoneOrOne() {
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(6), "CRIT_W_CC", crit(6),
                "CRIT_W_LR", crit(5),
                "CRIT_W_GRA", crit(5, ev("ERR_ARTICLE", "the society"), ev("ERR_ARTICLE", "a information"))));

        DiagnosisResponse d = diagnose(fb, 6.5, List.of(), Map.of());

        Bottleneck gra = d.getBottlenecks().stream()
                .filter(b -> b.getCriterion().getId().equals("CRIT_W_GRA")).findFirst().orElseThrow();
        assertThat(gra.getCause()).isEqualTo("ERRORS");
        assertThat(gra.getErrors()).singleElement().satisfies(e -> {
            assertThat(e.getErrorType().getId()).isEqualTo("ERR_ARTICLE");
            assertThat(e.getCount()).isEqualTo(2);
            assertThat(e.getQuote()).isEqualTo("the society");
        });
        assertThat(gra.getNextBand()).isEqualTo(6);
        assertThat(gra.getDescriptorVi()).isEqualTo("kết hợp câu đơn và câu phức.");

        Bottleneck lr = d.getBottlenecks().stream()
                .filter(b -> b.getCriterion().getId().equals("CRIT_W_LR")).findFirst().orElseThrow();
        assertThat(lr.getCause()).isEqualTo("RANGE");
        assertThat(lr.getCauseVi()).contains("không ghi nhận lỗi");
        // Required SubSkills of the criterion at band 6, weakest first
        assertThat(lr.getRequiredSubSkills()).extracting(s -> s.getSubSkill().getId())
                .containsExactlyInAnyOrder("SUB_LESS_COMMON_VOCAB", "SUB_WORD_CHOICE");
    }

    @Test
    void cause_oneErrorAlreadySeenInAPreviousAttemptCountsAsErrors() {
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(7), "CRIT_W_CC", crit(6), "CRIT_W_LR", crit(6),
                "CRIT_W_GRA", crit(5, ev("ERR_ARTICLE", "the society"))));

        DiagnosisResponse once = diagnose(fb, 6.5, List.of(), Map.of());
        DiagnosisResponse recurring = diagnose(fb, 6.5, List.of(previous("ERR_ARTICLE")), Map.of());

        assertThat(once.getBottlenecks()).singleElement().extracting(Bottleneck::getCause).isEqualTo("RANGE");
        assertThat(recurring.getBottlenecks()).singleElement().satisfies(b -> {
            assertThat(b.getCause()).isEqualTo("ERRORS");
            assertThat(b.getErrors().get(0).isRecurring()).isTrue();
            assertThat(b.getCauseVi()).contains("đã gặp ở bài trước");
        });
    }

    @Test
    void actions_fixTheMainErrorWithADrill_andBuildRangeWithALesson_atMostTwo() {
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(6), "CRIT_W_CC", crit(6),
                "CRIT_W_LR", crit(5),
                "CRIT_W_GRA", crit(5, ev("ERR_ARTICLE", "the society"), ev("ERR_ARTICLE", "a information"))));

        DiagnosisResponse d = diagnose(fb, 6.5, List.of(), Map.of("SUB_WORD_CHOICE", new MasteryState(0.2, 3)));

        assertThat(d.getActions()).hasSize(AttemptDiagnoser.MAX_ACTIONS);
        Action fix = d.getActions().get(0);
        assertThat(fix.getType()).isEqualTo("FIX_ERROR");
        assertThat(fix.getTitleVi()).contains("ERR_ARTICLE vi");
        assertThat(fix.getDetailVi()).contains("2 lần").contains("“the society”");
        assertThat(fix.getResource().getResourceId()).isEqualTo("RES_W_ARTICLE_01");

        Action range = d.getActions().get(1);
        assertThat(range.getType()).isEqualTo("BUILD_RANGE");
        assertThat(range.getCriterion().getId()).isEqualTo("CRIT_W_LR");
        assertThat(range.getTitleVi()).contains("band 6");
        // The weakest required SubSkill is the focus: WORD_CHOICE (0.2) before LESS_COMMON_VOCAB (unknown = 0.5)
        assertThat(range.getDetailVi()).contains("SUB_WORD_CHOICE vi");
    }

    @Test
    void actions_aSingleErrorBottleneckAlsoGetsWhatTheNextBandRequires() {
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(7), "CRIT_W_CC", crit(6), "CRIT_W_LR", crit(6),
                "CRIT_W_GRA", crit(5, ev("ERR_ARTICLE", "the society"), ev("ERR_ARTICLE", "a information"))));

        DiagnosisResponse d = diagnose(fb, 6.5, List.of(), Map.of());

        assertThat(d.getPlan()).extracting(p -> p.getCriterion().getId()).containsExactly("CRIT_W_GRA");
        assertThat(d.getActions()).extracting(Action::getType).containsExactly("FIX_ERROR", "BUILD_RANGE");
        assertThat(d.getActions()).extracting(a -> a.getResource().getResourceId())
                .doesNotHaveDuplicates()
                .containsExactly("RES_W_ARTICLE_01", "RES_LESSON_GRAMMAR_RANGE_01");
    }

    @Test
    void nonRemediableError_getsAStrategyAndASelfCheckNote() {
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(6), "CRIT_W_CC", crit(6), "CRIT_W_GRA", crit(6),
                "CRIT_W_LR", crit(5, ev("ERR_SPELLING", "enviroment"), ev("ERR_SPELLING", "goverment"))));

        DiagnosisResponse d = diagnose(fb, 6.0, List.of(), Map.of());

        Action fix = d.getActions().get(0);
        assertThat(fix.getResource().getResourceId()).isEqualTo("RES_W_PROOFREAD_STRAT_01");
        assertThat(fix.getDetailVi()).contains("thói quen hoặc sơ suất");
    }

    @Test
    void targetReached_aimsAtTheNextHalfBand() {
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(7), "CRIT_W_CC", crit(7), "CRIT_W_LR", crit(6), "CRIT_W_GRA", crit(6)));

        DiagnosisResponse d = diagnose(fb, 6.5, List.of(), Map.of());

        assertThat(d.getStatus()).isEqualTo("TARGET_REACHED");
        assertThat(d.getAimBand()).isEqualTo(7.0);
        assertThat(d.getPlan()).hasSize(1);
        assertThat(d.getHeadlineVi()).contains("đã đạt mục tiêu 6.5").contains("Để đạt 7.0");
    }

    @Test
    void noTarget_aimsAtTheNextHalfBand_andAsksForATarget() {
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(6), "CRIT_W_CC", crit(6), "CRIT_W_LR", crit(6), "CRIT_W_GRA", crit(6)));

        DiagnosisResponse d = diagnose(fb, null, List.of(), Map.of());

        assertThat(d.getStatus()).isEqualTo("NO_TARGET");
        assertThat(d.getAimBand()).isEqualTo(6.5);
        assertThat(d.getPlan()).hasSize(1);
        assertThat(d.getHeadlineVi()).contains("Đặt band mục tiêu");
    }

    @Test
    void band9_hasNothingToDiagnose_andEmptyFeedbackGivesNull() {
        Map<String, Object> fb = feedback(criteria(
                "CRIT_W_TR", crit(9), "CRIT_W_CC", crit(9), "CRIT_W_LR", crit(9), "CRIT_W_GRA", crit(9)));

        assertThat(diagnose(fb, 7.0, List.of(), Map.of()).getStatus()).isEqualTo("TOP_BAND");
        assertThat(diagnose(Map.of(), 7.0, List.of(), Map.of())).isNull();
        assertThat(diagnose(null, 7.0, List.of(), Map.of())).isNull();
    }

    @Test
    void speaking_unscoredPronunciationIsRaisedOnlyWhenNothingElseIs() {
        List<SkillStructureRow> speaking = List.of(
                row("CRIT_S_FC", "SUB_FLUENCY", "ERR_LONG_PAUSE"),
                row("CRIT_S_LR", "SUB_WORD_CHOICE", "ERR_WORD_CHOICE"),
                row("CRIT_S_GRA", "SUB_ARTICLE", "ERR_ARTICLE"),
                row("CRIT_S_P", "SUB_SOUND", "ERR_MISPRONOUNCE"));
        Map<String, Object> fb = feedback(criteria(
                "CRIT_S_FC", crit(6), "CRIT_S_LR", crit(6), "CRIT_S_GRA", crit(6), "CRIT_S_P", crit(5)));

        DiagnosisResponse unscored = AttemptDiagnoser.diagnose(UUID.randomUUID(), "SPEAKING", "SKILL_S", 6.5,
                new BigDecimal("6.0"), fb, Map.of(), List.of(), speaking, KgV1.EMPTY, Map.of(), List.of(), Map.of());
        DiagnosisResponse scored = AttemptDiagnoser.diagnose(UUID.randomUUID(), "SPEAKING", "SKILL_S", 6.5,
                new BigDecimal("6.0"), fb, Map.of("pronunciation", Map.of("accuracy", 70)), List.of(), speaking,
                KgV1.EMPTY, Map.of(), List.of(), Map.of());

        assertThat(unscored.getPlan()).extracting(p -> p.getCriterion().getId()).doesNotContain("CRIT_S_P");
        assertThat(scored.getPlan()).extracting(p -> p.getCriterion().getId()).first().isEqualTo("CRIT_S_P");
        // Without descriptors (KG v0) the diagnosis still works, with no range action
        assertThat(unscored.getBottlenecks()).allSatisfy(b -> assertThat(b.getDescriptorVi()).isNull());
        assertThat(new ArrayList<>(unscored.getActions())).isEmpty();
    }
}
