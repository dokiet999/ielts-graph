package com.ielts.backend.service.grading;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.exception.customException.LlmTimeoutException;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WritingFeatureScorerTest {

    private static final String FEATURES = """
            ```json
            {"sentences": 16,
             "content": {"parts_answered": "all", "position": "clear", "irrelevant": false,
               "main_ideas": [{"idea": "a", "support": "specific"}, {"idea": "b", "support": "general"}],
               "overview": null, "key_features": null, "key_features_covered": null, "data_errors_key": null,
               "data_errors_minor": null, "comparisons": null},
             "cohesion": {"paragraphs_by_topic": true, "list_linker_starts": 2, "reference_links": 4, "linker_errors": 0},
             "vocabulary": {"less_common_items": ["a", "b", "c"], "basic_or_informal": ["a lot of"], "errors": 4,
               "errors_impede": false},
             "grammar": {"sentences_with_errors": 6, "complex_types": ["relative clause", "passive", "conditional"],
               "errors_impede": false}}
            ```""";

    @Mock
    private LlmClient llmClient;
    private WritingFeatureScorer scorer;

    @BeforeEach
    void setUp() {
        scorer = new WritingFeatureScorer(llmClient, new ObjectMapper());
        scorer.init();
    }

    @Test
    void featuresPrompt_givesNoBand() {
        assertThat(scorer.getFeaturePrompt()).contains("Do NOT give any band").contains("less_common_items");
    }

    @Test
    void score_usesTheFeaturesPromptAndTheRules() {
        when(llmClient.chat(eq(scorer.getFeaturePrompt()), eq("user"))).thenReturn(FEATURES);

        assertThat(scorer.score(false, "user", 300)).hasValueSatisfying(b -> assertThat(b).containsExactly(6, 6, 7, 6));
    }

    @Test
    void score_retriesOnceThenGivesNoBands() {
        when(llmClient.chat(any(), any())).thenReturn("not json", "{\"sentences\": 3}");

        assertThat(scorer.score(false, "user", 300)).isEmpty();
        verify(llmClient, times(2)).chat(any(), any());
    }

    @Test
    void score_secondAttemptCanSucceed() {
        when(llmClient.chat(any(), any())).thenReturn("not json", FEATURES);

        assertThat(scorer.score(false, "user", 300)).isPresent();
    }

    @Test
    void score_timeoutIsNotSwallowed() {
        when(llmClient.chat(any(), any())).thenThrow(new LlmTimeoutException("timeout"));

        assertThatThrownBy(() -> scorer.score(false, "user", 300)).isInstanceOf(LlmTimeoutException.class);
        verify(llmClient, times(1)).chat(any(), any());
    }
}
