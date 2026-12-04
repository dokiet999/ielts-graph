package com.ielts.backend.service.conversation;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Buffers streaming LLM text deltas and emits complete spoken sentences immediately on sentence boundaries
 * so TTS synthesis can overlap with LLM generation (SRD UC-03).
 */
public class SentenceBoundarySplitter {

    private static final int MIN_SENTENCE_CHARS = 12;
    private static final Set<String> ABBREVIATIONS = Set.of("mr.", "mrs.", "ms.", "dr.", "prof.", "st.", "e.g.", "i.e.");

    private final StringBuilder buffer = new StringBuilder();

    public List<String> append(String delta) {
        if (delta == null || delta.isEmpty()) {
            return List.of();
        }
        buffer.append(delta);
        List<String> emitted = new ArrayList<>();

        while (true) {
            int splitIdx = findSplitIndex();
            if (splitIdx < 0) {
                break;
            }
            String sentence = buffer.substring(0, splitIdx).trim();
            buffer.delete(0, splitIdx);
            if (!sentence.isEmpty()) {
                emitted.add(sentence);
            }
        }
        return emitted;
    }

    public String flushRemainder() {
        String rest = buffer.toString().trim();
        buffer.setLength(0);
        return rest;
    }

    private int findSplitIndex() {
        for (int i = 0; i < buffer.length() - 1; i++) {
            char c = buffer.charAt(i);
            if (c != '.' && c != '!' && c != '?') {
                continue;
            }
            char next = buffer.charAt(i + 1);
            if (!Character.isWhitespace(next)) {
                continue;
            }
            String candidate = buffer.substring(0, i + 1).trim();
            if (candidate.length() < MIN_SENTENCE_CHARS) {
                continue;
            }
            String lower = candidate.toLowerCase();
            boolean endsWithAbbrev = ABBREVIATIONS.stream().anyMatch(lower::endsWith);
            if (endsWithAbbrev) {
                continue;
            }
            return i + 2;
        }
        return -1;
    }
}
