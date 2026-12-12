package com.ielts.backend.service.grading;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WritingBandRulesTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** Synthetic features; the expected bands were computed by the tuned rules of the calibration study. */
    @Test
    void bands_matchTheCalibratedRules() throws Exception {
        JsonNode cases;
        try (InputStream is = new ClassPathResource("grading/writing_band_rules_cases.json").getInputStream()) {
            cases = objectMapper.readTree(is);
        }
        assertThat(cases.size()).isGreaterThanOrEqualTo(7);
        for (Map.Entry<String, JsonNode> c : cases.properties()) {
            JsonNode tc = c.getValue();
            int[] expected = objectMapper.convertValue(tc.path("expected"), int[].class);
            int[] bands = WritingBandRules.bands(tc.path("features"), tc.path("task1").asBoolean(), tc.path("words").asInt());
            assertThat(bands).as(c.getKey()).containsExactly(expected);
        }
    }

    @Test
    void countsMayBeListsOrText() throws Exception {
        ObjectNode f = strongTask2();
        ((ObjectNode) f.path("grammar")).putArray("sentences_with_errors").add("s1").add("s2");
        ((ObjectNode) f.path("cohesion")).put("reference_links", "6");
        assertThat(WritingBandRules.bands(f, false, 300)).containsExactly(8, 8, 8, 8);
    }

    @Test
    void underLengthLowersTaskResponse() throws Exception {
        assertThat(WritingBandRules.bands(strongTask2(), false, 240)[0]).isEqualTo(7);
        assertThat(WritingBandRules.bands(strongTask2(), false, 180)[0]).isEqualTo(6);
    }

    @Test
    void featuresWithoutTheMainGroupsAreUnusable() throws Exception {
        ObjectNode f = strongTask2();
        f.remove("grammar");
        assertThatThrownBy(() -> WritingBandRules.bands(f, false, 300))
                .isInstanceOf(WritingBandRules.UnusableFeaturesException.class);
        // a Task 2 answer read as Task 1 has no overview
        assertThatThrownBy(() -> WritingBandRules.bands(strongTask2(), true, 300))
                .isInstanceOf(WritingBandRules.UnusableFeaturesException.class);
        assertThatThrownBy(() -> WritingBandRules.bands(objectMapper.readTree("[]"), false, 300))
                .isInstanceOf(WritingBandRules.UnusableFeaturesException.class);
    }

    private ObjectNode strongTask2() throws Exception {
        return (ObjectNode) objectMapper.readTree("""
                {"sentences": 16,
                 "content": {"parts_answered": "all", "position": "clear", "irrelevant": false,
                   "main_ideas": [{"idea": "a", "support": "specific"}, {"idea": "b", "support": "specific"},
                                  {"idea": "c", "support": "specific"}]},
                 "cohesion": {"paragraphs_by_topic": true, "list_linker_starts": 1, "reference_links": 6, "linker_errors": 0},
                 "vocabulary": {"less_common_items": ["a", "b", "c", "d", "e", "f"], "basic_or_informal": [],
                   "errors": 2, "errors_impede": false},
                 "grammar": {"sentences_with_errors": 4, "errors_impede": false,
                   "complex_types": ["relative clause", "conditional", "passive", "participle clause", "noun clause",
                                     "adverbial clause"]}}
                """);
    }
}
