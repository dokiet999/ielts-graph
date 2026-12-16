package com.ielts.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Feedback on one read-aloud sentence of a pronunciation drill (KG v1). Practice feedback only: nothing is stored.
 * The scores are an AI estimate (source "gemini") and null when pronunciation scoring is off.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadAloudResponse {
    private String item;
    private String referenceText;
    /** What speech recognition heard. */
    private String transcript;
    /** Share (0-100) of the reference words heard, in order. */
    private Double completeness;
    /** Reference words that were not heard (skipped or clearly wrong). */
    private List<String> missedWords;
    /** Reference words the pronunciation model judged mispronounced (at most 5). */
    private List<String> mispronouncedWords;
    private Double accuracy;
    private Double fluency;
    private Double prosody;
    private String source;
}
