package com.ielts.backend.service.profile;

import com.ielts.backend.dto.response.PersonalizationResponse.NodeRef;
import com.ielts.backend.dto.response.PersonalizationResponse.Recommendation;
import com.ielts.backend.dto.response.PersonalizationResponse.Recommendations;
import com.ielts.backend.dto.response.PersonalizationResponse.SkillProfile;
import com.ielts.backend.service.kg.KgGraphClient.BandDescriptorRow;
import com.ielts.backend.service.kg.KgGraphClient.ErrorTypeRow;
import com.ielts.backend.service.kg.KgGraphClient.SkillStructureRow;
import com.ielts.backend.service.kg.KgGraphClient.SubSkillResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.TopicResourceRow;
import com.ielts.backend.service.profile.PersonalizationAssembler.GradedAttempt;
import com.ielts.backend.service.profile.PersonalizationAssembler.MasteryState;
import com.ielts.backend.service.profile.RecommendationPlanner.KgV1;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationPlannerTest {

    private static final List<SkillStructureRow> WRITING = List.of(
            row("CRIT_W_GRA", "SUB_ARTICLE", "ERR_ARTICLE"),
            row("CRIT_W_GRA", "SUB_GRAMMAR_RANGE", null),
            row("CRIT_W_LR", "SUB_WORD_CHOICE", "ERR_WORD_CHOICE"),
            row("CRIT_W_LR", "SUB_COLLOCATION", "ERR_COLLOCATION"),
            row("CRIT_W_LR", "SUB_LESS_COMMON_VOCAB", null),
            row("CRIT_W_LR", "SUB_SPELLING_WORDFORM", "ERR_SPELLING"));

    private static final List<SubSkillResourceRow> RESOURCES = List.of(
            res("SUB_ARTICLE", "RES_W_ARTICLE_01", 1, "drill", List.of("ERR_ARTICLE"), List.of(4, 5, 6)),
            res("SUB_ARTICLE", "RES_LESSON_ARTICLE_01", 2, "lesson", List.of("ERR_ARTICLE"), List.of(4, 5, 6)),
            res("SUB_SPELLING_WORDFORM", "RES_L_SPELLING_01", 3, "drill", List.of("ERR_SPELLING"), List.of(5, 6)),
            res("SUB_SPELLING_WORDFORM", "RES_W_PROOFREAD_STRAT_01", 4, "strategy", List.of("ERR_SPELLING"),
                    List.of(4, 5, 6, 7)),
            res("SUB_LESS_COMMON_VOCAB", "RES_STRETCH_W_LR_01", 5, "stretch", List.of(), List.of(6, 7, 8)),
            res("SUB_LESS_COMMON_VOCAB", "RES_LESSON_LESS_COMMON_VOCAB_01", 6, "lesson", List.of(), List.of(7, 8)),
            res("SUB_GRAMMAR_RANGE", "RES_STRETCH_W_GRA_01", 7, "stretch", List.of(), List.of(6, 7, 8)),
            res("SUB_COLLOCATION", "RES_LESSON_COLLOCATION_01", 8, "lesson", List.of("ERR_COLLOCATION"), List.of(6, 7)),
            // A topic word list TEACHES WORD_CHOICE but must stay out of the repair and band-up modes
            new SubSkillResourceRow("SUB_WORD_CHOICE", "RES_TOPIC_ENVIRONMENT_LESSON_01", "Từ vựng Môi trường",
                    "Environment vocabulary", sqlRef(9), List.of(), List.of(5, 6, 7), "lesson",
                    List.of("TOPIC_ENVIRONMENT")));

    private static final KgV1 V1 = KgV1.of(
            List.of(
                    new BandDescriptorRow("CRIT_W_LR", "BD_W_LR_7", 7, "dùng từ ít phổ biến.", "less common items.",
                            List.of("SUB_LESS_COMMON_VOCAB", "SUB_COLLOCATION")),
                    new BandDescriptorRow("CRIT_W_GRA", "BD_W_GRA_7", 7, "nhiều cấu trúc phức.", "complex structures.",
                            List.of("SUB_GRAMMAR_RANGE")),
                    new BandDescriptorRow("CRIT_W_GRA", "BD_W_GRA_8", 8, "phần lớn câu không lỗi.", "error-free.",
                            List.of("SUB_GRAMMAR_RANGE"))),
            List.of(new ErrorTypeRow("ERR_ARTICLE", true, "grammar"),
                    new ErrorTypeRow("ERR_SPELLING", false, "lexis"),
                    new ErrorTypeRow("ERR_COLLOCATION", true, "lexis"),
                    new ErrorTypeRow("ERR_WORD_CHOICE", true, "lexis")),
            List.of(topicRes("TOPIC_ENVIRONMENT", "Môi trường", "RES_TOPIC_ENVIRONMENT_LESSON_01", "lesson", 9),
                    topicRes("TOPIC_ENVIRONMENT", "Môi trường", "RES_TOPIC_ENVIRONMENT_DRILL_01", "drill", 10),
                    topicRes("TOPIC_HEALTH", "Sức khỏe", "RES_TOPIC_HEALTH_LESSON_01", "lesson", 11),
                    topicRes("TOPIC_HEALTH", "Sức khỏe", "RES_TOPIC_HEALTH_DRILL_01", "drill", 12)));

    private static SkillStructureRow row(String crit, String sub, String err) {
        return new SkillStructureRow(crit, crit + " vi", crit + " en", sub, sub + " vi", sub + " en", err,
                err != null ? err + " vi" : null, err != null ? err + " en" : null);
    }

    private static String sqlRef(int n) {
        return String.format("exercises:61000000-0000-0000-0000-%012d", n);
    }

    private static UUID exercise(int n) {
        return UUID.fromString(sqlRef(n).substring("exercises:".length()));
    }

    private static SubSkillResourceRow res(String sub, String id, int n, String kind, List<String> fixes,
                                           List<Integer> bands) {
        return new SubSkillResourceRow(sub, id, id + " vi", id + " en", sqlRef(n), fixes, bands, kind, List.of());
    }

    private static TopicResourceRow topicRes(String topic, String nameVi, String id, String kind, int n) {
        return new TopicResourceRow(topic, nameVi, topic, "social", id, id + " vi", id + " en", kind, sqlRef(n),
                List.of(5, 6, 7));
    }

    private static GradedAttempt attempt(int day, double gra, double lr, String topic, String... errors) {
        Map<String, Double> bands = new LinkedHashMap<>();
        bands.put("CRIT_W_GRA", gra);
        bands.put("CRIT_W_LR", lr);
        return new GradedAttempt(UUID.randomUUID(), LocalDateTime.of(2026, 11, day, 10, 0), (gra + lr) / 2, bands,
                Set.of(errors), topic);
    }

    private static Recommendations plan(List<GradedAttempt> attempts, Double target, Map<UUID, Integer> practiced,
                                        Map<String, MasteryState> states) {
        SkillProfile profile = PersonalizationAssembler.assemble("WRITING", "SKILL_W", target, attempts, states,
                WRITING, RESOURCES, List.of(), practiced, V1);
        return profile.getRecommendations();
    }

    private static List<String> ids(List<Recommendation> recs) {
        return recs.stream().map(r -> r.getResource().getResourceId()).toList();
    }

    @Test
    void repair_drillFirst_thenLessonOnceTheDrillDidNotHelp_andStrategyForNonRemediableErrors() {
        List<GradedAttempt> attempts = List.of(attempt(1, 5, 6, null, "ERR_ARTICLE", "ERR_SPELLING"));

        Recommendations first = plan(attempts, null, Map.of(), Map.of());
        assertThat(first.getRepair()).extracting(Recommendation::getTrigger)
                .containsExactlyInAnyOrder("FIRST_STEP", "NOT_REMEDIABLE");
        Recommendation article = first.getRepair().stream()
                .filter(r -> r.getPath().get(0).getId().equals("ERR_ARTICLE")).findFirst().orElseThrow();
        assertThat(article.getResource().getResourceId()).isEqualTo("RES_W_ARTICLE_01");
        assertThat(article.getResource().getKind()).isEqualTo("drill");
        Recommendation spelling = first.getRepair().stream()
                .filter(r -> r.getPath().get(0).getId().equals("ERR_SPELLING")).findFirst().orElseThrow();
        assertThat(spelling.getResource().getResourceId()).isEqualTo("RES_W_PROOFREAD_STRAT_01");
        assertThat(spelling.getReasonVi()).contains("thói quen");

        // The learner did the article drill twice and the error is still in the latest attempt
        Recommendations loop = plan(attempts, null, Map.of(exercise(1), 2), Map.of());
        Recommendation again = loop.getRepair().stream()
                .filter(r -> r.getPath().get(0).getId().equals("ERR_ARTICLE")).findFirst().orElseThrow();
        assertThat(again.getTrigger()).isEqualTo("LOOP_GUARD");
        assertThat(again.getResource().getResourceId()).isEqualTo("RES_LESSON_ARTICLE_01");
        assertThat(again.getReasonVi()).contains("2 lần");
    }

    @Test
    void repair_ignoresResolvedErrors_andNeverSuggestsTopicOrStretchResources() {
        List<GradedAttempt> attempts = List.of(
                attempt(1, 6, 6, null, "ERR_WORD_CHOICE"),
                attempt(2, 6, 6, null), attempt(3, 6, 6, null), attempt(4, 6, 6, null));

        Recommendations recs = plan(attempts, null, Map.of(), Map.of());

        assertThat(recs.getRepair()).isEmpty();
        assertThat(ids(recs.getBandUp())).doesNotContain("RES_TOPIC_ENVIRONMENT_LESSON_01");
    }

    @Test
    void bandUp_worksWithoutErrors_andAimsAtTheWeakestRequiredSubSkill() {
        // A clean band 6.5 writer aiming at 7.5: no error, so no repair, but band 7 needs SubSkills still weak
        List<GradedAttempt> attempts = List.of(attempt(1, 6.5, 6.5, null), attempt(2, 6.5, 6.5, null));
        Map<String, MasteryState> states = Map.of(
                "SUB_LESS_COMMON_VOCAB", new MasteryState(0.35, 3),
                "SUB_COLLOCATION", new MasteryState(0.6, 3),
                "SUB_GRAMMAR_RANGE", new MasteryState(0.5, 3));

        Recommendations recs = plan(attempts, 7.5, Map.of(), states);

        assertThat(recs.getRepair()).isEmpty();
        assertThat(recs.getBandUp()).hasSize(2);
        Recommendation lr = recs.getBandUp().stream()
                .filter(r -> r.getPath().get(0).getId().equals("CRIT_W_LR")).findFirst().orElseThrow();
        assertThat(lr.getTrigger()).isEqualTo("BAND_REQUIREMENT");
        assertThat(lr.getNextBand()).isEqualTo(7);
        assertThat(lr.getPath()).extracting(NodeRef::getId)
                .containsExactly("CRIT_W_LR", "BD_W_LR_7", "SUB_LESS_COMMON_VOCAB");
        assertThat(lr.getResource().getResourceId()).isEqualTo("RES_STRETCH_W_LR_01");
        assertThat(lr.getReasonVi()).contains("Band 7 cần: dùng từ ít phổ biến.").contains("35%");
    }

    @Test
    void bandUp_skipsCriteriaAtTheTarget_andBandsWithoutDescriptor() {
        List<GradedAttempt> attempts = List.of(attempt(1, 7.0, 8.5, null));

        Recommendations atTarget = plan(attempts, 7.0, Map.of(), Map.of());
        assertThat(atTarget.getBandUp()).isEmpty();

        // No target: aim at the next band; LR 8.5 is above the last descriptor (8)
        Recommendations noTarget = plan(attempts, null, Map.of(), Map.of());
        assertThat(noTarget.getBandUp()).extracting(Recommendation::getNextBand).containsExactly(8);
        assertThat(noTarget.getBandUp().get(0).getPath().get(0).getId()).isEqualTo("CRIT_W_GRA");
    }

    @Test
    void topic_lowLexicalTopicGetsItsWordList_thenTheDrill_andModesDoNotRepeatAResource() {
        List<GradedAttempt> attempts = List.of(
                attempt(1, 6, 5.0, "TOPIC_ENVIRONMENT", "ERR_COLLOCATION"),
                attempt(2, 6, 6.5, "TOPIC_HEALTH"),
                attempt(3, 6, 5.5, "TOPIC_ENVIRONMENT"));

        Recommendations recs = plan(attempts, null, Map.of(), Map.of());

        assertThat(recs.getTopic()).hasSize(1);
        Recommendation env = recs.getTopic().get(0);
        assertThat(env.getResource().getResourceId()).isEqualTo("RES_TOPIC_ENVIRONMENT_LESSON_01");
        assertThat(env.getPath()).extracting(NodeRef::getId).containsExactly("TOPIC_ENVIRONMENT", "CRIT_W_LR");
        assertThat(env.getReasonVi()).contains("2 bài về chủ đề Môi trường").contains("5.3");

        Recommendations later = plan(attempts, null, Map.of(exercise(9), 1), Map.of());
        assertThat(later.getTopic().get(0).getResource().getResourceId()).isEqualTo("RES_TOPIC_ENVIRONMENT_DRILL_01");

        List<String> all = new java.util.ArrayList<>(ids(recs.getRepair()));
        all.addAll(ids(recs.getBandUp()));
        all.addAll(ids(recs.getTopic()));
        assertThat(all).doesNotHaveDuplicates();
    }

    @Test
    void topic_aTopicClearlyBelowTheOthersIsWeak_withAPromptOfThatTopicAtTheLearnersBand() {
        // Environment: 5.0 and 5.5; the other topics: 7.0 and 6.5
        List<GradedAttempt> attempts = List.of(
                attempt(1, 5, 5, "TOPIC_ENVIRONMENT"),
                attempt(2, 7, 7, "TOPIC_HEALTH"),
                attempt(3, 5, 6, "TOPIC_ENVIRONMENT"),
                attempt(4, 6.5, 6.5, "TOPIC_HEALTH"));
        UUID done = UUID.randomUUID();
        UUID atBand = UUID.randomUUID();
        KgV1 withPrompts = V1.withPrompts(List.of(
                new RecommendationPlanner.TopicPrompt("TOPIC_ENVIRONMENT", UUID.randomUUID(), "Env 7.5+", 7.5, 9.0, 0),
                new RecommendationPlanner.TopicPrompt("TOPIC_ENVIRONMENT", done, "Env 5.5-6.0 done", 5.5, 6.0, 1),
                new RecommendationPlanner.TopicPrompt("TOPIC_ENVIRONMENT", atBand, "Env 5.5-6.0", 5.5, 6.0, 0),
                new RecommendationPlanner.TopicPrompt("TOPIC_HEALTH", UUID.randomUUID(), "Health", 5.5, 6.0, 0)));

        Recommendations recs = PersonalizationAssembler.assemble("WRITING", "SKILL_W", null, attempts, Map.of(),
                WRITING, RESOURCES, List.of(), Map.of(), withPrompts).getRecommendations();

        Recommendation env = recs.getTopic().get(0);
        assertThat(env.getTrigger()).isEqualTo("TOPIC_BAND");
        assertThat(env.getPath().get(0).getId()).isEqualTo("TOPIC_ENVIRONMENT");
        assertThat(env.getReasonVi()).contains("2 bài về chủ đề Môi trường có band trung bình 5.3")
                .contains("thấp hơn các chủ đề khác của bạn (6.8)").contains("Bạn nên luyện thêm chủ đề này");
        // The learner is at about 6.5: the closest prompt of the topic not done yet is in 5.5-6.0
        assertThat(env.getPrompt().getExerciseId()).isEqualTo(atBand);
        assertThat(env.getPrompt().getBandMin()).isEqualTo(5.5);
    }

    @Test
    void topic_oneAttemptOrASmallGapIsNotATopicWeakness() {
        List<GradedAttempt> attempts = List.of(
                attempt(1, 6, 6, "TOPIC_ENVIRONMENT"),
                attempt(2, 6.5, 6.5, "TOPIC_HEALTH"),
                attempt(3, 6, 6.5, "TOPIC_ENVIRONMENT"));

        Recommendations recs = plan(attempts, null, Map.of(), Map.of());

        assertThat(recs.getTopic()).extracting(Recommendation::getTrigger).doesNotContain("TOPIC_BAND");
    }

    @Test
    void v0Graph_hasRepairOnly() {
        SkillProfile profile = PersonalizationAssembler.assemble("WRITING", "SKILL_W", 7.0,
                List.of(attempt(1, 5, 6, "TOPIC_HEALTH", "ERR_ARTICLE")), Map.of(), WRITING, RESOURCES, List.of(),
                Map.of());

        assertThat(profile.getRecommendations().getRepair()).hasSize(1);
        assertThat(profile.getRecommendations().getBandUp()).isEmpty();
        assertThat(profile.getRecommendations().getTopic()).isEmpty();
    }
}
