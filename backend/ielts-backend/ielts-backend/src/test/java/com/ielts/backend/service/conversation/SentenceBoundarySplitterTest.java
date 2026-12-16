package com.ielts.backend.service.conversation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SentenceBoundarySplitterTest {

    @Test
    void splitsOnSentenceEndings_preservesAbbreviations_andFlushesRemainder() {
        SentenceBoundarySplitter splitter = new SentenceBoundarySplitter();
        List<String> emitted = new ArrayList<>();

        emitted.addAll(splitter.append("Welcome Dr. "));
        assertThat(emitted).isEmpty();

        emitted.addAll(splitter.append("George to Kensington Hotel! How "));
        assertThat(emitted).containsExactly("Welcome Dr. George to Kensington Hotel!");

        emitted.addAll(splitter.append("may I help you today? Please "));
        assertThat(emitted).containsExactly(
                "Welcome Dr. George to Kensington Hotel!",
                "How may I help you today?"
        );

        emitted.addAll(splitter.append("have a seat"));
        String rem = splitter.flushRemainder();
        assertThat(rem).isEqualTo("Please have a seat");
    }
}
