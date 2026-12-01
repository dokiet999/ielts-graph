package com.ielts.backend.service.speaking;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Result of POST /read-aloud of the ASR service (ai/schema/read_aloud.schema.json). */
public record ReadAloudResult(
        @JsonProperty("schema_version") String schemaVersion,
        @JsonProperty("asr_model") String asrModel,
        @JsonProperty("reference_text") String referenceText,
        @JsonProperty("transcript") String transcript,
        @JsonProperty("completeness") Double completeness,
        @JsonProperty("missed_words") List<String> missedWords,
        @JsonProperty("pronunciation") Scores pronunciation,
        @JsonProperty("mispronounced_words") List<String> mispronouncedWords
) {

    public record Scores(
            @JsonProperty("accuracy") Double accuracy,
            @JsonProperty("fluency") Double fluency,
            @JsonProperty("completeness") Double completeness,
            @JsonProperty("prosody") Double prosody,
            @JsonProperty("source") String source
    ) {
    }
}
