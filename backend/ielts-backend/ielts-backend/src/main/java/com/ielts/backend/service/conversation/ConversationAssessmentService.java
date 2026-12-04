package com.ielts.backend.service.conversation;

import com.ielts.backend.entity.ConversationSession;
import com.ielts.backend.entity.ConversationTurn;
import com.ielts.backend.enums.ConversationSessionStatus;
import com.ielts.backend.enums.ConversationSpeaker;
import com.ielts.backend.repository.ConversationSessionRepository;
import com.ielts.backend.repository.ConversationTurnRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Finalizes a realtime conversation session and summarizes grammar/lexical feedback without numeric scoring.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConversationAssessmentService {

    private final ConversationSessionRepository sessionRepository;
    private final ConversationTurnRepository turnRepository;

    @Transactional
    public ConversationSession finalizeAndAssess(UUID sessionId) {
        ConversationSession session = sessionRepository.findByIdWithUserAndScenario(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown session: " + sessionId));

        if (session.getStatus() == ConversationSessionStatus.COMPLETED && session.getStructuredFeedback() != null) {
            return session;
        }

        List<ConversationTurn> turns = turnRepository.findBySessionIdOrderByTurnIndexAsc(sessionId);
        List<ConversationTurn> userTurns = turns.stream()
                .filter(t -> t.getSpeaker() == ConversationSpeaker.USER)
                .toList();

        int totalUserWords = 0;
        Set<String> allErrors = new LinkedHashSet<>();
        List<Map<String, Object>> vocabSuggestions = new ArrayList<>();
        Set<String> seenVocab = new LinkedHashSet<>();

        for (ConversationTurn turn : userTurns) {
            String tr = turn.getTranscript() == null ? "" : turn.getTranscript().trim();
            if (!tr.isEmpty()) {
                totalUserWords += tr.split("\\s+").length;
            }
            Map<String, Object> gf = turn.getGrammarFeedback();
            if (gf != null) {
                if (gf.get("corrections") instanceof List<?> corrList) {
                    for (Object c : corrList) {
                        if (c instanceof Map<?, ?> cm) {
                            Object et = cm.get("errorType");
                            if (et != null && !et.toString().isBlank()) {
                                allErrors.add(et.toString());
                            }
                        }
                    }
                }
                if (gf.get("vocabularySuggestions") instanceof List<?> sugList) {
                    for (Object s : sugList) {
                        if (s instanceof Map<?, ?> sm) {
                            String term = String.valueOf(sm.get("term"));
                            if (!term.isBlank() && seenVocab.add(term.toLowerCase()) && vocabSuggestions.size() < 8) {
                                Map<String, Object> copy = new LinkedHashMap<>();
                                sm.forEach((k, v) -> copy.put(String.valueOf(k), v));
                                vocabSuggestions.add(copy);
                            }
                        }
                    }
                }
            }
        }

        Map<String, Object> structured = new LinkedHashMap<>();
        structured.put("turnCount", userTurns.size());
        structured.put("totalWords", totalUserWords);
        structured.put("detectedErrors", new ArrayList<>(allErrors));
        structured.put("vocabularySuggestions", vocabSuggestions);
        structured.put("summaryVi", buildSummaryVi(userTurns.size(), totalUserWords, allErrors, session.getMatchedFlashcardIds().size()));

        session.setStatus(ConversationSessionStatus.COMPLETED);
        session.setEndedAt(LocalDateTime.now());
        session.setOverallBand(null);
        session.setAcousticSummary(null);
        session.setProfileAppliedAt(null);
        session.setStructuredFeedback(structured);

        return sessionRepository.saveAndFlush(session);
    }

    private static String buildSummaryVi(int turns, int totalWords, Set<String> errors, int matchedCards) {
        if (turns == 0) {
            return "Phiên hội thoại chưa có lượt nói nào từ người học.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Hoàn thành phiên hội thoại gồm ").append(turns).append(" lượt nói (").append(totalWords).append(" từ).");
        if (matchedCards > 0) {
            sb.append(" Bạn đã vận dụng thành công ").append(matchedCards).append(" từ vựng SM-2 đang đến hạn.");
        }
        if (errors.isEmpty()) {
            sb.append(" Cách diễn đạt và cấu trúc câu nhìn chung tự nhiên, rõ ràng.");
        } else {
            sb.append(" Xem các gợi ý sửa lỗi ngữ pháp và từ vựng bên dưới để cải thiện cách diễn đạt.");
        }
        return sb.toString();
    }
}
