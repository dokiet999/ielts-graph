package com.ielts.backend.service.grading;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.HashSet;
import java.util.Set;

/**
 * Fixed rules that turn the features of a Writing text (recorded by the LLM with the features prompt, which gives no
 * band) into the 4 criterion bands. Tuned on a calibration set of examiner-marked essays and reports, then checked
 * on a held-out part of it: the bands were closer to the examiners' than bands given by the LLM itself.
 * <p>
 * Counts may come as a number or as a list of the items counted. A feature that is missing counts as 0, false or
 * empty; a text without the 4 feature groups, or without the main content answer, is unusable.
 */
public final class WritingBandRules {

    public static final String VERSION = "rules-v1";

    private WritingBandRules() {
    }

    /** Raised when the features cannot be scored. */
    public static class UnusableFeaturesException extends RuntimeException {
        public UnusableFeaturesException(String message) {
            super(message);
        }
    }

    /**
     * The bands in criteria order: Task Response (Task 2) or Task Achievement (Task 1), Coherence and Cohesion,
     * Lexical Resource, Grammatical Range and Accuracy.
     */
    public static int[] bands(JsonNode features, boolean task1, int wordCount) {
        if (features == null || !features.isObject()) {
            throw new UnusableFeaturesException("Features are not a JSON object");
        }
        for (String group : new String[]{"content", "cohesion", "vocabulary", "grammar"}) {
            if (!features.path(group).isObject()) {
                throw new UnusableFeaturesException("Missing feature group: " + group);
            }
        }
        JsonNode content = features.path("content");
        String required = task1 ? "overview" : "parts_answered";
        if (!content.path(required).isTextual()) {
            throw new UnusableFeaturesException("Missing content." + required);
        }
        int sentences = num(features.path("sentences"));
        int first = task1 ? taskAchievement(content, wordCount) : taskResponse(content, wordCount);
        return new int[]{
                first,
                coherence(features.path("cohesion"), task1),
                lexical(features.path("vocabulary"), wordCount),
                grammar(features.path("grammar"), sentences, task1)
        };
    }

    static int grammar(JsonNode g, int sentences, boolean task1) {
        double r = 1 - (double) Math.min(num(g.path("sentences_with_errors")), sentences) / Math.max(sentences, 1);
        int kinds = distinct(g.path("complex_types"));
        if (g.path("errors_impede").asBoolean(false) && r < 0.15) {
            return 4;
        }
        if (r >= 0.7 && kinds >= 6) {
            return 8;
        }
        if (r >= 0.5 && kinds >= (task1 ? 3 : 4)) {
            return 7;
        }
        if (r >= 0.2 && kinds >= 3) {
            return 6;
        }
        return 5;
    }

    static int lexical(JsonNode v, int words) {
        int lessCommon = distinct(v.path("less_common_items"));
        double errorsPer100 = num(v.path("errors")) / (double) Math.max(words, 1) * 100;
        if (v.path("errors_impede").asBoolean(false) && errorsPer100 > 8) {
            return 4;
        }
        if (errorsPer100 > 5) {
            return 5;
        }
        if (lessCommon >= 6 && errorsPer100 <= 1.5) {
            return 8;
        }
        if ((lessCommon >= 2 && errorsPer100 <= 1.5) || (lessCommon >= 5 && errorsPer100 <= 3)) {
            return 7;
        }
        if (lessCommon <= 1) {
            return errorsPer100 > 2 ? 5 : 6;
        }
        return 6;
    }

    static int coherence(JsonNode c, boolean task1) {
        int ref = num(c.path("reference_links"));
        int linkerErrors = num(c.path("linker_errors"));
        int listStarts = num(c.path("list_linker_starts"));
        if (linkerErrors >= 3 || ref <= 1) {
            return 5;
        }
        if (!c.path("paragraphs_by_topic").asBoolean(false)) {
            return ref <= 2 ? 5 : 6;
        }
        if (ref >= 6 && linkerErrors == 0 && listStarts <= 1) {
            return 8;
        }
        if ((ref >= 5 && linkerErrors <= 1) || (task1 && ref >= 3 && linkerErrors == 0)) {
            return 7;
        }
        return 6;
    }

    static int taskResponse(JsonNode c, int words) {
        String parts = c.path("parts_answered").asText("");
        String position = c.path("position").asText("");
        boolean irrelevant = c.path("irrelevant").asBoolean(false);
        JsonNode ideas = c.path("main_ideas");
        int count = ideas.isArray() ? ideas.size() : 0;
        int specific = 0;
        int none = 0;
        if (ideas.isArray()) {
            for (JsonNode idea : ideas) {
                String support = idea.path("support").asText("");
                if (support.equals("specific")) {
                    specific++;
                } else if (support.equals("none")) {
                    none++;
                }
            }
        }
        int n = Math.max(count, 1);
        boolean allClear = parts.equals("all") && position.equals("clear");
        int band;
        if (parts.equals("none")) {
            band = 3;
        } else if (parts.equals("some") || position.equals("none") || (double) none / n > 0.5) {
            band = 5;
        } else if (allClear && specific >= 3 && specific == count && !irrelevant) {
            band = 8;
        } else if (allClear && specific >= 2 && (double) specific / n >= 0.5) {
            band = 7;
        } else {
            band = 6;
        }
        if (irrelevant) {
            band = Math.min(band, parts.equals("all") || parts.equals("most") ? 5 : 4);
        }
        return band - (words < 200 ? 2 : words < 250 ? 1 : 0);
    }

    static int taskAchievement(JsonNode c, int words) {
        JsonNode keyFeatures = c.path("key_features");
        int total = keyFeatures.isArray() ? keyFeatures.size() : num(keyFeatures);
        if (total == 0) {
            total = 1;
        }
        double coverage = (double) num(c.path("key_features_covered")) / total;
        String overview = c.path("overview").asText("");
        int keyErrors = num(c.path("data_errors_key"));
        int minorErrors = num(c.path("data_errors_minor"));
        boolean clear = overview.equals("clear");
        int band;
        if (overview.equals("none")) {
            band = 5;
        } else if (clear && coverage >= 1 && c.path("comparisons").asText("").equals("many")
                && keyErrors == 0 && minorErrors == 0) {
            band = 8;
        } else if (clear && coverage >= 0.75 && keyErrors == 0 && minorErrors <= 1) {
            band = 7;
        } else if (coverage >= 0.5) {
            band = 6;
        } else {
            band = 5;
        }
        if (keyErrors >= 1 || minorErrors >= 2) {
            band = Math.min(band, 5);
        } else if (minorErrors == 1) {
            band = Math.min(band, 6);
        }
        return band - (words < 120 ? 2 : words < 150 ? 1 : 0);
    }

    /** A count given as a number, a numeric text or a list of the items counted; anything else is 0. */
    static int num(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return 0;
        }
        if (node.isArray()) {
            return node.size();
        }
        if (node.isNumber()) {
            return node.asInt();
        }
        if (node.isTextual()) {
            try {
                return (int) Double.parseDouble(node.asText().trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    /** Number of different items of a list (by their text); not a list counts as empty. */
    private static int distinct(JsonNode list) {
        if (!list.isArray()) {
            return 0;
        }
        Set<String> items = new HashSet<>();
        for (JsonNode item : list) {
            items.add(item.isTextual() ? item.asText() : item.toString());
        }
        return items.size();
    }
}
