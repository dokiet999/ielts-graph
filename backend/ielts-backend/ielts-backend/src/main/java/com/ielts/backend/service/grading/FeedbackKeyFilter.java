package com.ielts.backend.service.grading;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * The LLM sometimes adds a key of its own inside a criterion or an evidence item (for example "error_code" or
 * "error_subtype" next to "error_type"). The feedback schemas allow no extra key there, so one such key used to
 * fail the whole grading after the retry. The extra keys carry nothing the system uses, so they are dropped before
 * the schema check; a missing required key still fails it.
 */
final class FeedbackKeyFilter {

    private static final Set<String> CRITERION_KEYS = Set.of("band", "comment", "evidence");
    private static final Set<String> EVIDENCE_KEYS = Set.of("quote", "error_type", "suggestion");
    private static final Set<String> UPGRADE_KEYS = Set.of("quote", "better", "suggestion");

    private FeedbackKeyFilter() {
    }

    /** Removes the keys the schema does not allow in criteria, evidence items and upgrades; returns how many were removed. */
    static int dropUnknownKeys(JsonNode root) {
        int removed = 0;
        for (JsonNode crit : root.path("criteria")) {
            if (!(crit instanceof ObjectNode critObject)) {
                continue;
            }
            removed += retain(critObject, CRITERION_KEYS);
            for (JsonNode ev : critObject.path("evidence")) {
                if (ev instanceof ObjectNode evObject) {
                    removed += retain(evObject, EVIDENCE_KEYS);
                }
            }
        }
        for (JsonNode upgrade : root.path("upgrades")) {
            if (upgrade instanceof ObjectNode upgradeObject) {
                removed += retain(upgradeObject, UPGRADE_KEYS);
            }
        }
        return removed;
    }

    private static int retain(ObjectNode node, Set<String> allowed) {
        int removed = 0;
        Iterator<Map.Entry<String, JsonNode>> it = node.fields();
        while (it.hasNext()) {
            if (!allowed.contains(it.next().getKey())) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }
}
