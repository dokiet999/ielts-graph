package com.ielts.backend.service.conversation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ielts.backend.config.ConversationConfig;
import com.ielts.backend.entity.ScenarioTask;
import com.ielts.backend.enums.FlashcardRating;
import com.ielts.backend.service.FlashcardService;
import com.ielts.backend.service.conversation.TurnAnalyzer.TurnAnalysisResult;
import com.ielts.backend.service.llm.LlmClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TurnAnalyzerTest {

    @Mock LlmClient llmClient;
    @Mock FlashcardService flashcardService;

    @Test
    void analyze_matchesInjectedFlashcardAndScenarioTasks_andParsesLlmGrammarFeedback() {
        UUID taskId = UUID.randomUUID();
        UUID cardId = UUID.randomUUID();

        ScenarioTask task = ScenarioTask.builder()
                .id(taskId)
                .description("Ask for a quiet room")
                .keywords(List.of("quiet", "room"))
                .build();

        when(llmClient.chat(anyString(), anyString())).thenReturn("""
                {
                  "completedTaskIds": ["%s"],
                  "corrections": [
                    {
                      "original": "I want quiet room",
                      "corrected": "I would like a quiet room",
                      "errorType": "ERR_ARTICLE",
                      "explanationVi": "Thiếu mạo từ 'a' trước danh từ đếm được số ít"
                    }
                  ],
                  "vocabularySuggestions": [
                    {
                      "term": "complimentary",
                      "definitionVi": "miễn phí đi kèm",
                      "exampleSentence": "Is breakfast complimentary?"
                    }
                  ]
                }
                """.formatted(taskId));

        TurnAnalyzer analyzer = new TurnAnalyzer(llmClient, new ObjectMapper(), new ConversationConfig(), flashcardService);

        TurnAnalysisResult res = analyzer.analyze(
                "student_new",
                "I want quiet room and I can pay the deposit now.",
                List.of(task),
                List.of(Map.of("cardId", cardId.toString(), "term", "deposit", "definitionVi", "tiền đặt cọc")),
                Set.of()
        );

        assertThat(res.newlyCompletedTaskIds()).containsExactly(taskId.toString());
        assertThat(res.newlyMatchedFlashcardIds()).containsExactly(cardId.toString());
        assertThat(res.corrections()).hasSize(1);
        assertThat(res.corrections().get(0).get("errorType")).isEqualTo("ERR_ARTICLE");
        assertThat(res.vocabularySuggestions()).hasSize(1);

        verify(flashcardService).reviewCard(cardId, FlashcardRating.GOOD, "student_new");
    }
}
