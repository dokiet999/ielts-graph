package com.ielts.backend.service.chat;

import com.ielts.backend.entity.ChatConversation;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Chooses what to retrieve for a question, with rules (no LLM call, so a message costs one Gemini call):
 * <ul>
 *   <li>{@link #MY_SUBMISSION}: in a conversation about a graded attempt;</li>
 *   <li>{@link #WHAT_TO_PRACTICE}: on the personalization page, or a question about what to practise;</li>
 *   <li>{@link #KNOWLEDGE}: otherwise.</li>
 * </ul>
 * The answer model can still say {@link #OUT_OF_SCOPE}; the knowledge base is searched for every intent.
 */
@Component
public class IntentRouter {

    public static final String MY_SUBMISSION = "MY_SUBMISSION";
    public static final String KNOWLEDGE = "KNOWLEDGE";
    public static final String WHAT_TO_PRACTICE = "WHAT_TO_PRACTICE";
    public static final String OUT_OF_SCOPE = "OUT_OF_SCOPE";
    /** Not answered: the learner is taking a final test. */
    public static final String REFUSED = "REFUSED";

    public static final List<String> ANSWER_INTENTS = List.of(MY_SUBMISSION, KNOWLEDGE, WHAT_TO_PRACTICE,
            OUT_OF_SCOPE);

    /** Phrases (without accents) of a question about what to practise next. */
    private static final List<String> PRACTICE_WORDS = List.of(
            "luyen gi", "luyen bai", "nen luyen", "nen hoc", "hoc gi", "tap gi", "nen tap", "lam bai nao",
            "bai nao", "yeu nhat", "diem yeu", "cai thien", "lo trinh", "ke hoach", "len band", "nang band",
            "tang band", "dat band", "muc tieu", "uu tien", "bat dau tu", "what should i practi", "what to practi",
            "weakness", "improve my", "study plan");

    public String route(String contextType, String question) {
        if (ChatConversation.SUBMISSION.equals(contextType)) {
            return MY_SUBMISSION;
        }
        if (ChatConversation.PERSONALIZATION.equals(contextType)) {
            return WHAT_TO_PRACTICE;
        }
        String folded = fold(question);
        return PRACTICE_WORDS.stream().anyMatch(folded::contains) ? WHAT_TO_PRACTICE : KNOWLEDGE;
    }

    /** Lower case without Vietnamese accents. */
    static String fold(String text) {
        if (text == null) {
            return "";
        }
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }
}
