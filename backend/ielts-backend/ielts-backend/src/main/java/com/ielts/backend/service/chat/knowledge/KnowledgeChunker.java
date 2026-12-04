package com.ielts.backend.service.chat.knowledge;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** Splits a passage into chunks of whole paragraphs, and fingerprints a chunk. */
public final class KnowledgeChunker {

    /** About 300 tokens: short enough to stay on one point, long enough to keep its example. */
    public static final int MAX_CHARS = 1200;

    private KnowledgeChunker() {
    }

    /**
     * Groups the paragraphs, in order, into texts of at most {@link #MAX_CHARS} characters (a longer paragraph stays
     * whole in its own text). Blank paragraphs are left out.
     */
    public static List<String> split(List<String> paragraphs) {
        List<String> texts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String raw : paragraphs) {
            String paragraph = raw == null ? "" : raw.strip();
            if (paragraph.isEmpty()) {
                continue;
            }
            if (!current.isEmpty() && current.length() + 2 + paragraph.length() > MAX_CHARS) {
                texts.add(current.toString());
                current.setLength(0);
            }
            if (!current.isEmpty()) {
                current.append("\n\n");
            }
            current.append(paragraph);
        }
        if (!current.isEmpty()) {
            texts.add(current.toString());
        }
        return texts;
    }

    /**
     * SHA-256 of what decides the vector: the model, its size, the title and the text. A chunk whose hash is
     * unchanged is not embedded again.
     */
    public static String hash(String model, int dimensions, String title, String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String input = model + "\n" + dimensions + "\n" + (title == null ? "" : title) + "\n" + text;
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
