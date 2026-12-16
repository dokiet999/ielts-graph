package com.ielts.backend.service.recommendation;

import com.ielts.backend.dto.response.PersonalizationResponse.PracticeResource;
import com.ielts.backend.dto.response.PersonalizationResponse.Recommendation;
import com.ielts.backend.dto.response.PersonalizationResponse.SkillProfile;
import com.ielts.backend.dto.response.PersonalizationResponse.Weakness;
import com.ielts.backend.service.kg.KgGraphClient.BandDescriptorRow;
import com.ielts.backend.service.kg.KgGraphClient.ErrorTypeRow;
import com.ielts.backend.service.kg.KgGraphClient.SkillStructureRow;
import com.ielts.backend.service.kg.KgGraphClient.SubSkillResourceRow;
import com.ielts.backend.service.kg.KgGraphClient.TopicResourceRow;
import com.ielts.backend.service.profile.PersonalizationAssembler;
import com.ielts.backend.service.profile.PersonalizationAssembler.GradedAttempt;
import com.ielts.backend.service.profile.PersonalizationAssembler.MasteryState;
import com.ielts.backend.service.profile.RecommendationPlanner.KgV1;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * KG v1 phase 2: the recommender on KG v0 against the recommender on KG v1, for six kinds of synthetic learners
 * Both run the same production code ({@link PersonalizationAssembler}); only the graph differs (the v0 rows of
 * kg/data/*.csv, or all rows), so the difference comes from the KG and the three modes. No Neo4j: the graph is read
 * from the CSV files the way KgGraphClient reads it from Neo4j.
 * <p>
 * Each learner has one known weakness (the "truth"): a SubSkill or a Topic. Metrics per learner type:
 * <ul>
 *   <li>coverage: share of learners who get at least one suggestion;</li>
 *   <li>hit: share whose suggestions include a Resource for the truth (it PRACTICES/TEACHES the SubSkill or FIXES an
 *       error of it, or is ABOUT the Topic);</li>
 *   <li>first_fits: share whose first suggestion for the problem is of the kind the situation needs (a lesson after a
 *       drill that did not help, a strategy for a habit, a resource for the truth otherwise). The first suggestion
 *       is the first repair item for the learner's error, the first band-up item (plateau) or the first topic item
 *       (topic);</li>
 *   <li>repeat_drill: share whose first suggestion for the persisting error is the drill already done twice.</li>
 * </ul>
 * v0 suggestions are the resources of the active weaknesses ("Cần ưu tiên"); v1 suggestions are the three modes
 * ("Đề xuất cho bạn"). This is a check that each mechanism works on the intended cases, not a learning-gain study.
 * The table is printed to the test output.
 */
class RecommendationV1EvaluationTest {

    private static final int LEARNERS_PER_TYPE = 20;
    private static final long SEED = 20261127L;
    private static Path root;
    private static Kg v0;
    private static Kg v1;

    /** The graph of one skill as the personalization service gets it from Neo4j. */
    private record SkillGraph(List<SkillStructureRow> structure, List<SubSkillResourceRow> resources,
                              List<BandDescriptorRow> descriptors) {}

    private record ResourceInfo(String kind, Set<String> subSkills, Set<String> fixes, Set<String> topics,
                                String sqlRef, String skill) {}

    private record Kg(Map<String, SkillGraph> skills, List<ErrorTypeRow> errorTypes,
                      List<TopicResourceRow> topicResources, Map<String, ResourceInfo> resources,
                      Map<String, Set<String>> subSkillsOfError) {}

    /** One synthetic learner: attempts, profile state, practice history and the known weakness. */
    private record Learner(String type, String skill, Double target, List<GradedAttempt> attempts,
                           Map<String, MasteryState> states, Set<String> drillsDone, String truthSubSkill,
                           String truthTopic, String problemError) {}

    @BeforeAll
    static void load() throws IOException {
        root = Files.exists(Paths.get("kg/data")) ? Paths.get("") : Paths.get("../../..");
        v0 = loadKg(true);
        v1 = loadKg(false);
    }

    // ------------------------------------------------------------------------------------------- graph from CSV

    private static List<Map<String, String>> csv(String relative) throws IOException {
        List<String> lines = Files.readAllLines(root.resolve(relative), StandardCharsets.UTF_8);
        List<String> header = splitCsv(lines.get(0));
        List<Map<String, String>> rows = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            if (line.isBlank()) {
                continue;
            }
            List<String> cells = splitCsv(line);
            Map<String, String> row = new HashMap<>();
            for (int i = 0; i < header.size(); i++) {
                row.put(header.get(i), i < cells.size() ? cells.get(i) : "");
            }
            rows.add(row);
        }
        return rows;
    }

    /** RFC 4180 line: quoted cells may hold commas and doubled quotes. */
    private static List<String> splitCsv(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                cells.add(cell.toString());
                cell.setLength(0);
            } else {
                cell.append(c);
            }
        }
        cells.add(cell.toString());
        return cells;
    }

    private static Kg loadKg(boolean onlyV0) throws IOException {
        Map<String, Map<String, String>> nodes = new LinkedHashMap<>();
        for (Map<String, String> n : csv("kg/data/nodes.csv")) {
            if (!onlyV0 || "v0".equals(n.get("version"))) {
                nodes.put(n.get("id"), n);
            }
        }
        List<Map<String, String>> rels = csv("kg/data/relationships.csv").stream()
                .filter(r -> !onlyV0 || "v0".equals(r.get("version"))).toList();
        Map<String, List<String[]>> byType = new HashMap<>();
        for (Map<String, String> r : rels) {
            byType.computeIfAbsent(r.get("type"), k -> new ArrayList<>())
                    .add(new String[]{r.get("from_id"), r.get("to_id")});
        }
        java.util.function.Function<String, List<String[]>> edges = t -> byType.getOrDefault(t, List.of());

        Map<String, Set<String>> subSkillsOfError = new HashMap<>();
        edges.apply("AFFECTS").forEach(e -> subSkillsOfError.computeIfAbsent(e[0], k -> new LinkedHashSet<>()).add(e[1]));

        Map<String, ResourceInfo> resources = new HashMap<>();
        for (Map<String, String> n : nodes.values()) {
            if ("Resource".equals(n.get("label"))) {
                String id = n.get("id");
                Set<String> subs = new LinkedHashSet<>();
                Set<String> fixes = new LinkedHashSet<>();
                Set<String> topics = new LinkedHashSet<>();
                edges.apply("PRACTICES").stream().filter(e -> e[0].equals(id)).forEach(e -> subs.add(e[1]));
                edges.apply("TEACHES").stream().filter(e -> e[0].equals(id)).forEach(e -> subs.add(e[1]));
                edges.apply("FIXES").stream().filter(e -> e[0].equals(id)).forEach(e -> fixes.add(e[1]));
                edges.apply("ABOUT").stream().filter(e -> e[0].equals(id)).forEach(e -> topics.add(e[1]));
                String kind = n.get("kind") == null || n.get("kind").isBlank() || onlyV0 ? "drill" : n.get("kind");
                resources.put(id, new ResourceInfo(kind, subs, fixes, topics, n.get("sql_ref"),
                        n.get("skill") == null ? "" : n.get("skill")));
            }
        }
        Map<String, List<Integer>> bandsOf = new HashMap<>();
        edges.apply("SUITABLE_FOR").forEach(e -> bandsOf.computeIfAbsent(e[0], k -> new ArrayList<>())
                .add(Integer.parseInt(nodes.get(e[1]).get("value"))));

        Map<String, SkillGraph> skills = new HashMap<>();
        for (String skill : List.of("SKILL_W", "SKILL_S")) {
            List<SkillStructureRow> structure = new ArrayList<>();
            Set<String> skillSubSkills = new LinkedHashSet<>();
            for (String[] hs : edges.apply("HAS_SUBSKILL")) {
                Map<String, String> crit = nodes.get(hs[0]);
                if (!skill.equals(crit.get("skill"))) {
                    continue;
                }
                skillSubSkills.add(hs[1]);
                Map<String, String> sub = nodes.get(hs[1]);
                List<String> errors = edges.apply("AFFECTS").stream().filter(e -> e[1].equals(hs[1]))
                        .map(e -> e[0]).toList();
                if (errors.isEmpty()) {
                    structure.add(new SkillStructureRow(hs[0], crit.get("name_vi"), crit.get("name_en"), hs[1],
                            sub.get("name_vi"), sub.get("name_en"), null, null, null));
                }
                for (String err : errors) {
                    Map<String, String> e = nodes.get(err);
                    structure.add(new SkillStructureRow(hs[0], crit.get("name_vi"), crit.get("name_en"), hs[1],
                            sub.get("name_vi"), sub.get("name_en"), err, e.get("name_vi"), e.get("name_en")));
                }
            }
            List<SubSkillResourceRow> rows = new ArrayList<>();
            resources.forEach((id, info) -> {
                if (!info.skill().isEmpty() && !info.skill().equals(skill)) {
                    return;  // made for the other skill, as in KgGraphClient
                }
                for (String s : info.subSkills()) {
                    if (skillSubSkills.contains(s)) {
                        Map<String, String> n = nodes.get(id);
                        rows.add(new SubSkillResourceRow(s, id, n.get("name_vi"), n.get("name_en"), info.sqlRef(),
                                List.copyOf(info.fixes()), bandsOf.getOrDefault(id, List.of()), info.kind(),
                                List.copyOf(info.topics())));
                    }
                }
            });
            rows.sort(java.util.Comparator.comparing(SubSkillResourceRow::subSkillId)
                    .thenComparing(SubSkillResourceRow::resourceId));
            List<BandDescriptorRow> descriptors = new ArrayList<>();
            for (String[] hd : edges.apply("HAS_DESCRIPTOR")) {
                if (!skill.equals(nodes.get(hd[0]).get("skill"))) {
                    continue;
                }
                Map<String, String> d = nodes.get(hd[1]);
                List<String> required = edges.apply("REQUIRES").stream().filter(e -> e[0].equals(hd[1]))
                        .map(e -> e[1]).toList();
                descriptors.add(new BandDescriptorRow(hd[0], hd[1], Integer.parseInt(d.get("band")),
                        d.get("summary_vi"), d.get("summary_en"), required));
            }
            skills.put(skill, new SkillGraph(structure, rows, descriptors));
        }

        List<ErrorTypeRow> errorTypes = new ArrayList<>();
        List<TopicResourceRow> topicResources = new ArrayList<>();
        if (!onlyV0) {
            for (Map<String, String> n : nodes.values()) {
                if ("ErrorType".equals(n.get("label"))) {
                    errorTypes.add(new ErrorTypeRow(n.get("id"), !"false".equals(n.get("remediable")),
                            n.get("category")));
                }
            }
            for (String[] about : edges.apply("ABOUT")) {
                Map<String, String> r = nodes.get(about[0]);
                Map<String, String> t = nodes.get(about[1]);
                topicResources.add(new TopicResourceRow(about[1], t.get("name_vi"), t.get("name_en"),
                        t.get("category"), about[0], r.get("name_vi"), r.get("name_en"), r.get("kind"),
                        r.get("sql_ref"), bandsOf.getOrDefault(about[0], List.of())));
            }
        }
        return new Kg(skills, errorTypes, topicResources, resources, subSkillsOfError);
    }

    // ------------------------------------------------------------------------------------------- learners

    private static GradedAttempt attempt(int day, Map<String, Double> bands, Set<String> errors, String topic) {
        return new GradedAttempt(UUID.nameUUIDFromBytes(("a" + day + bands + errors + topic).getBytes()),
                LocalDateTime.of(2026, 11, 1, 9, 0).plusDays(day), bands.values().stream()
                .mapToDouble(d -> d).average().orElse(6), bands, errors, topic);
    }

    private static Map<String, Double> writingBands(double tr, double cc, double lr, double gra) {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("CRIT_W_TR", tr);
        m.put("CRIT_W_CC", cc);
        m.put("CRIT_W_LR", lr);
        m.put("CRIT_W_GRA", gra);
        return m;
    }

    private static Map<String, Double> speakingBands(double fc, double lr, double gra, double p) {
        Map<String, Double> m = new LinkedHashMap<>();
        m.put("CRIT_S_FC", fc);
        m.put("CRIT_S_LR", lr);
        m.put("CRIT_S_GRA", gra);
        m.put("CRIT_S_P", p);
        return m;
    }

    private static <T> T pick(Random rnd, List<T> list) {
        return list.get(rnd.nextInt(list.size()));
    }

    private static double jitter(Random rnd, double band) {
        return Math.max(4, Math.min(8.5, band + 0.5 * (rnd.nextInt(3) - 1)));
    }

    /** The v0 drill that FIXES an error (practised in the loop scenario). */
    private static String v0Drill(String error) {
        return v0.resources().entrySet().stream()
                .filter(e -> e.getValue().fixes().contains(error)).map(Map.Entry::getKey).sorted()
                .findFirst().orElseThrow();
    }

    private static List<Learner> learners() {
        Random rnd = new Random(SEED);
        List<Learner> out = new ArrayList<>();
        List<String> topics = List.of("TOPIC_ENVIRONMENT", "TOPIC_EDUCATION", "TOPIC_HEALTH", "TOPIC_TECHNOLOGY",
                "TOPIC_WORK", "TOPIC_SOCIETY");
        for (int i = 0; i < LEARNERS_PER_TYPE; i++) {
            // 1. Error-heavy band 5 writer: one grammar error in every attempt
            String err = pick(rnd, List.of("ERR_ARTICLE", "ERR_VERB_TENSE", "ERR_NOUN_NUM", "ERR_PREP"));
            List<GradedAttempt> a = new ArrayList<>();
            for (int d = 0; d < 4; d++) {
                a.add(attempt(d, writingBands(jitter(rnd, 5.5), 5.5, 5.5, jitter(rnd, 5)), Set.of(err), null));
            }
            String sub = v1.subSkillsOfError().get(err).iterator().next();
            out.add(new Learner("error_heavy", "SKILL_W", 6.5, a, Map.of(sub, new MasteryState(0.2, 4)), Set.of(),
                    sub, null, err));

            // 2. Loop: the drill for the error was done twice, the error is still there
            err = pick(rnd, List.of("ERR_ARTICLE", "ERR_COLLOCATION", "ERR_LINKER_MISUSE", "ERR_SVA"));
            a = new ArrayList<>();
            for (int d = 0; d < 4; d++) {
                a.add(attempt(d, writingBands(6, jitter(rnd, 6), jitter(rnd, 6), 6), Set.of(err), null));
            }
            sub = v1.subSkillsOfError().get(err).iterator().next();
            out.add(new Learner("loop", "SKILL_W", 7.0, a, Map.of(sub, new MasteryState(0.3, 6)),
                    Set.of(v0Drill(err)), sub, null, err));

            // 3. Habit: a non-remediable error (long pauses, self-correction; spelling slips, under length)
            boolean speaking = rnd.nextBoolean();
            err = speaking ? pick(rnd, List.of("ERR_LONG_PAUSE", "ERR_SELF_CORRECTION"))
                    : pick(rnd, List.of("ERR_SPELLING", "ERR_UNDER_LENGTH"));
            a = new ArrayList<>();
            for (int d = 0; d < 4; d++) {
                a.add(attempt(d, speaking ? speakingBands(jitter(rnd, 5.5), 6, 6, 6)
                        : writingBands(jitter(rnd, 5.5), 6, jitter(rnd, 6), 6), Set.of(err), null));
            }
            sub = v1.subSkillsOfError().get(err).iterator().next();
            out.add(new Learner("habit", speaking ? "SKILL_S" : "SKILL_W", 7.0, a,
                    Map.of(sub, new MasteryState(0.3, 4)), Set.of(), sub, null, err));

            // 4. Plateau: clean band 6.5 writer aiming at 7.5, weak on a SubSkill that band 7 requires
            String weak = pick(rnd, List.of("SUB_LESS_COMMON_VOCAB", "SUB_GRAMMAR_RANGE", "SUB_PROGRESSION"));
            a = new ArrayList<>();
            for (int d = 0; d < 4; d++) {
                a.add(attempt(d, writingBands(6.5, jitter(rnd, 6.5), jitter(rnd, 6.5), jitter(rnd, 6.5)), Set.of(),
                        null));
            }
            Map<String, MasteryState> states = new HashMap<>();
            for (String s : List.of("SUB_LESS_COMMON_VOCAB", "SUB_GRAMMAR_RANGE", "SUB_PROGRESSION",
                    "SUB_COLLOCATION", "SUB_REGISTER", "SUB_REFERENCING", "SUB_LINKING", "SUB_PUNCTUATION",
                    "SUB_POSITION", "SUB_IDEA_DEV", "SUB_COMPLEX_SENTENCE")) {
                states.put(s, new MasteryState(s.equals(weak) ? 0.25 : 0.7, 4));
            }
            out.add(new Learner("plateau", "SKILL_W", 7.5, a, states, Set.of(), weak, null, null));

            // 5. Topic: low Lexical Resource on one topic, fine on the others
            String topic = pick(rnd, topics);
            a = new ArrayList<>();
            for (int d = 0; d < 5; d++) {
                boolean onTopic = d % 2 == 0;
                String t = onTopic ? topic : pick(rnd, topics.stream().filter(x -> !x.equals(topic)).toList());
                a.add(attempt(d, writingBands(6, 6, onTopic ? 5.0 : 6.5, 6),
                        onTopic && d == 0 ? Set.of("ERR_WORD_CHOICE") : Set.of(), t));
            }
            out.add(new Learner("topic", "SKILL_W", null, a, Map.of(), Set.of(), null, topic, null));

            // 6. Pronunciation: a sound, stress or intonation error in every Speaking attempt
            err = pick(rnd, List.of("ERR_MISPRONOUNCE", "ERR_WORD_STRESS", "ERR_MONOTONE"));
            a = new ArrayList<>();
            for (int d = 0; d < 4; d++) {
                a.add(attempt(d, speakingBands(6, 6, 6, jitter(rnd, 5.5)), Set.of(err), null));
            }
            sub = v1.subSkillsOfError().get(err).iterator().next();
            out.add(new Learner("pronunciation", "SKILL_S", 6.5, a, Map.of(sub, new MasteryState(0.3, 4)),
                    Set.of(), sub, null, err));
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------- run

    /** All suggestions, and the first one of each mode (repair: for the learner's error). */
    private record Outcome(List<String> suggestions, String firstRepair, String firstBandUp, String firstTopic) {}

    private static Map<UUID, Integer> practiced(Kg kg, Learner l) {
        Map<UUID, Integer> counts = new HashMap<>();
        for (String id : l.drillsDone()) {
            UUID ex = PersonalizationAssembler.exerciseIdOf(kg.resources().get(id).sqlRef());
            counts.put(ex, 2);
        }
        return counts;
    }

    private static Outcome run(Kg kg, Learner l, boolean modes) {
        SkillGraph g = kg.skills().get(l.skill());
        KgV1 data = modes ? KgV1.of(g.descriptors(), kg.errorTypes(), kg.topicResources()) : KgV1.EMPTY;
        SkillProfile p = PersonalizationAssembler.assemble("X", l.skill(), l.target(), l.attempts(), l.states(),
                g.structure(), g.resources(), List.of(), practiced(kg, l), data);
        List<String> suggestions = new ArrayList<>();
        String first = null;
        String firstBandUp = null;
        String firstTopic = null;
        if (modes) {
            for (List<Recommendation> mode : List.of(p.getRecommendations().getRepair(),
                    p.getRecommendations().getBandUp(), p.getRecommendations().getTopic())) {
                mode.forEach(r -> suggestions.add(r.getResource().getResourceId()));
            }
            if (l.problemError() != null) {
                first = p.getRecommendations().getRepair().stream()
                        .filter(r -> r.getPath().get(0).getId().equals(l.problemError()))
                        .map(r -> r.getResource().getResourceId()).findFirst().orElse(null);
            }
            firstBandUp = p.getRecommendations().getBandUp().stream()
                    .map(r -> r.getResource().getResourceId()).findFirst().orElse(null);
            firstTopic = p.getRecommendations().getTopic().stream()
                    .map(r -> r.getResource().getResourceId()).findFirst().orElse(null);
        } else {
            for (Weakness w : p.getWeaknesses()) {
                if ("RESOLVED".equals(w.getStatus())) {
                    continue;
                }
                for (PracticeResource r : w.getResources()) {
                    if (!suggestions.contains(r.getResourceId())) {
                        suggestions.add(r.getResourceId());
                    }
                }
                if (w.getErrorType().getId().equals(l.problemError()) && !w.getResources().isEmpty()) {
                    first = w.getResources().get(0).getResourceId();
                }
            }
        }
        return new Outcome(suggestions, first, firstBandUp, firstTopic);
    }

    private static boolean forTruth(Kg kg, Learner l, String resourceId) {
        ResourceInfo r = kg.resources().get(resourceId);
        if (l.truthTopic() != null) {
            return r.topics().contains(l.truthTopic());
        }
        return r.subSkills().contains(l.truthSubSkill())
                || r.fixes().stream().anyMatch(e -> kg.subSkillsOfError().getOrDefault(e, Set.of())
                .contains(l.truthSubSkill()));
    }

    /** The first suggestion fits: lesson after a failed drill, strategy for a habit, else a resource for the truth. */
    private static boolean firstFits(Kg kg, Learner l, Outcome o) {
        String first = switch (l.type()) {
            case "plateau" -> o.firstBandUp();
            case "topic" -> o.firstTopic();
            default -> o.firstRepair();
        };
        if (first == null) {
            return false;
        }
        String kind = kg.resources().get(first).kind();
        return switch (l.type()) {
            case "loop" -> "lesson".equals(kind);
            case "habit" -> "strategy".equals(kind);
            default -> forTruth(kg, l, first);
        };
    }

    @Test
    void v1ModesCoverTheCasesV0Missed() {
        List<Learner> learners = learners();
        List<String> types = List.of("error_heavy", "loop", "habit", "plateau", "topic", "pronunciation");
        List<String> lines = new ArrayList<>(List.of(
                "learner_type,learners,kg,coverage,hit,first_fits,repeat_drill,mean_suggestions"));
        Map<String, double[]> summary = new HashMap<>();
        for (String type : types) {
            List<Learner> group = learners.stream().filter(l -> l.type().equals(type)).toList();
            for (String version : List.of("v0", "v1")) {
                Kg kg = version.equals("v0") ? v0 : v1;
                int covered = 0, hit = 0, fits = 0, repeat = 0, total = 0;
                for (Learner l : group) {
                    Outcome o = run(kg, l, version.equals("v1"));
                    covered += o.suggestions().isEmpty() ? 0 : 1;
                    hit += o.suggestions().stream().anyMatch(r -> forTruth(kg, l, r)) ? 1 : 0;
                    fits += firstFits(kg, l, o) ? 1 : 0;
                    repeat += o.firstRepair() != null && l.drillsDone().contains(o.firstRepair()) ? 1 : 0;
                    total += o.suggestions().size();
                }
                double n = group.size();
                double[] m = {covered / n, hit / n, fits / n, repeat / n, total / n};
                summary.put(type + "|" + version, m);
                lines.add(String.format(Locale.ROOT, "%s,%d,%s,%.2f,%.2f,%.2f,%.2f,%.2f", type, group.size(),
                        version, m[0], m[1], m[2], m[3], m[4]));
            }
        }
        lines.forEach(System.out::println);

        // The mechanisms of KG v1, on the cases they are meant for
        assertThat(summary.get("plateau|v0")[0]).as("v0 has nothing for a clean writer").isZero();
        assertThat(summary.get("plateau|v1")[1]).as("band-up finds the weak required SubSkill").isEqualTo(1.0);
        assertThat(summary.get("pronunciation|v0")[0]).as("v0 had no pronunciation resource").isZero();
        assertThat(summary.get("pronunciation|v1")[1]).isEqualTo(1.0);
        assertThat(summary.get("loop|v0")[3]).as("v0 repeats the drill").isEqualTo(1.0);
        assertThat(summary.get("loop|v1")[3]).as("v1 loop guard").isZero();
        assertThat(summary.get("loop|v1")[2]).isEqualTo(1.0);
        assertThat(summary.get("habit|v1")[2]).as("strategy first for habits").isEqualTo(1.0);
        assertThat(summary.get("topic|v1")[1]).as("topic mode finds the weak topic").isEqualTo(1.0);
        assertThat(summary.get("error_heavy|v1")[1]).as("no regression on plain errors")
                .isGreaterThanOrEqualTo(summary.get("error_heavy|v0")[1]);

    }
}
