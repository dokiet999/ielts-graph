package com.ielts.backend.service.flashcard;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.dto.response.AiExtractFlashcardsResponse;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FlashcardAiExtractorTest {

    private static final class StubLlmClient implements LlmClient {
        private final Queue<String> responses = new ArrayDeque<>();
        int calls = 0;

        void enqueue(String... items) {
            responses.addAll(List.of(items));
        }

        @Override
        public String chat(String prompt) {
            calls++;
            return responses.poll();
        }

        @Override
        public String chat(String systemInstruction, String userPrompt) {
            calls++;
            return responses.poll();
        }

        @Override
        public String getModelName() {
            return "stub-gemini";
        }
    }

    private StubLlmClient llmClient;
    private FlashcardAiExtractor extractor;

    @BeforeEach
    void setUp() {
        llmClient = new StubLlmClient();
        extractor = new FlashcardAiExtractor(llmClient, new ObjectMapper());
        extractor.init();
    }

    @Test
    void extract_stripsCodeFenceAndFiltersExcludeTerms() {
        llmClient.enqueue("""
                ```json
                {
                  "deckTitle": "Urban Agriculture Vocabulary",
                  "topicTag": "Environment",
                  "cards": [
                    {
                      "term": "arable",
                      "phonetic": "/ˈær.ə.bəl/",
                      "partOfSpeech": "adjective",
                      "definitionVi": "có thể canh tác được",
                      "definitionEn": "suitable for growing crops",
                      "exampleSentence": "Arable land is shrinking.",
                      "collocations": ["arable land"],
                      "synonyms": ["cultivable"],
                      "bandLevel": "7.0"
                    },
                    {
                      "term": "mitigate",
                      "phonetic": "/ˈmɪt.ɪ.ɡeɪt/",
                      "partOfSpeech": "verb",
                      "definitionVi": "giảm nhẹ",
                      "definitionEn": "make less severe",
                      "exampleSentence": "Trees help mitigate heat.",
                      "collocations": ["mitigate impact"],
                      "synonyms": ["alleviate"],
                      "bandLevel": "7.5"
                    }
                  ]
                }
                ```
                """);

        AiExtractFlashcardsResponse res = extractor.extract(
                "Skimming and scanning",
                "READING",
                "Environment",
                "Vertical farming reduces pressure on arable land.",
                "7.0",
                5,
                List.of("Arable")
        );

        assertThat(res.getDeckTitle()).isEqualTo("Urban Agriculture Vocabulary");
        assertThat(res.getTopicTag()).isEqualTo("Environment");
        assertThat(res.getCards()).hasSize(1);
        assertThat(res.getCards().get(0).getTerm()).isEqualTo("mitigate");
    }

    @Test
    void extract_retriesOnceOnMalformedJsonAndSucceeds() {
        llmClient.enqueue(
                "not valid json",
                """
                {
                  "deckTitle": "Climate Lexis",
                  "topicTag": "Climate",
                  "cards": [
                    {
                      "term": "emission",
                      "definitionVi": "khí thải"
                    }
                  ]
                }
                """
        );

        AiExtractFlashcardsResponse res = extractor.extract(
                "Climate Change",
                "READING",
                "Climate",
                null,
                "6.5",
                5,
                List.of()
        );

        assertThat(res.getCards()).hasSize(1);
        assertThat(res.getCards().get(0).getTerm()).isEqualTo("emission");
        assertThat(llmClient.calls).isEqualTo(2);
    }

    @Test
    void extract_emptyTopicAndSource_throwsBadRequest() {
        assertThatThrownBy(() -> extractor.extract(null, "READING", " ", " ", "6.5", 5, List.of()))
                .isInstanceOf(BadRequestException.class);
    }
}
