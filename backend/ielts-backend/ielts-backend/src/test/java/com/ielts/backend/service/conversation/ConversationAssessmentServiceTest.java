package com.ielts.backend.service.conversation;

import com.ielts.backend.entity.ConversationSession;
import com.ielts.backend.entity.ConversationTurn;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ConversationMode;
import com.ielts.backend.enums.ConversationSessionStatus;
import com.ielts.backend.enums.ConversationSpeaker;
import com.ielts.backend.repository.ConversationSessionRepository;
import com.ielts.backend.repository.ConversationTurnRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationAssessmentServiceTest {

    @Mock
    ConversationSessionRepository sessionRepository;

    @Mock
    ConversationTurnRepository turnRepository;

    @InjectMocks
    ConversationAssessmentService assessmentService;

    @Test
    void finalizeAndAssess_summarizesTurnsAndVocabWithoutScoringOrKg() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        Users user = Users.builder().id(userId).email("s@test.com").fullName("Student").build();
        ConversationSession session = ConversationSession.builder()
                .id(sessionId)
                .user(user)
                .mode(ConversationMode.FREE_TALK)
                .topic("Cities")
                .status(ConversationSessionStatus.ACTIVE)
                .build();

        ConversationTurn turn1 = ConversationTurn.builder()
                .id(UUID.randomUUID())
                .session(session)
                .turnIndex(1)
                .speaker(ConversationSpeaker.USER)
                .transcript("I go to London yesterday and stay in quiet room.")
                .grammarFeedback(Map.of(
                        "corrections", List.of(Map.of("original", "I go", "corrected", "I went", "errorType", "ERR_VERB_TENSE", "explanationVi", "Thì quá khứ")),
                        "vocabularySuggestions", List.of(Map.of("term", "metropolis", "definitionVi", "đô thị lớn", "exampleSentence", "London is a vibrant metropolis."))
                ))
                .build();

        when(sessionRepository.findByIdWithUserAndScenario(sessionId)).thenReturn(Optional.of(session));
        when(turnRepository.findBySessionIdOrderByTurnIndexAsc(sessionId)).thenReturn(List.of(turn1));
        when(sessionRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        ConversationSession result = assessmentService.finalizeAndAssess(sessionId);

        assertThat(result.getStatus()).isEqualTo(ConversationSessionStatus.COMPLETED);
        assertThat(result.getOverallBand()).isNull();
        assertThat(result.getAcousticSummary()).isNull();
        assertThat(result.getProfileAppliedAt()).isNull();
        assertThat(result.getStructuredFeedback()).containsKeys("turnCount", "totalWords", "detectedErrors", "vocabularySuggestions", "summaryVi");
        assertThat(result.getStructuredFeedback()).doesNotContainKeys("criteriaBands", "updatedSubskills");
        assertThat(result.getStructuredFeedback().get("turnCount")).isEqualTo(1);
        assertThat(result.getStructuredFeedback().get("totalWords")).isEqualTo(10);
        assertThat(String.valueOf(result.getStructuredFeedback().get("summaryVi"))).doesNotContain("Knowledge Graph");
    }

    @Test
    void finalizeAndAssess_handlesZeroUserTurnsCleanly() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        Users user = Users.builder().id(userId).email("s@test.com").fullName("Student").build();
        ConversationSession session = ConversationSession.builder()
                .id(sessionId)
                .user(user)
                .mode(ConversationMode.FREE_TALK)
                .topic("Cities")
                .status(ConversationSessionStatus.ACTIVE)
                .build();

        when(sessionRepository.findByIdWithUserAndScenario(sessionId)).thenReturn(Optional.of(session));
        when(turnRepository.findBySessionIdOrderByTurnIndexAsc(sessionId)).thenReturn(List.of());
        when(sessionRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        ConversationSession result = assessmentService.finalizeAndAssess(sessionId);

        assertThat(result.getStatus()).isEqualTo(ConversationSessionStatus.COMPLETED);
        assertThat(result.getProfileAppliedAt()).isNull();
        assertThat(result.getStructuredFeedback().get("turnCount")).isEqualTo(0);
        assertThat(result.getStructuredFeedback().get("totalWords")).isEqualTo(0);
    }
}
