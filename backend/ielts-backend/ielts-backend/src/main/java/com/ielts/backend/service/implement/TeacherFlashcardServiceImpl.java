package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.AiExtractFlashcardsRequest;
import com.ielts.backend.dto.request.AiExtractFlashcardsRequest.SourceMode;
import com.ielts.backend.dto.request.FlashcardBatchRequest;
import com.ielts.backend.dto.request.FlashcardDeckRequest;
import com.ielts.backend.dto.request.FlashcardInputRequest;
import com.ielts.backend.dto.response.AiExtractFlashcardsResponse;
import com.ielts.backend.dto.response.FlashcardItemResponse;
import com.ielts.backend.dto.response.TeacherLessonFlashcardsResponse;
import com.ielts.backend.dto.response.TeacherLessonFlashcardsResponse.TeacherFlashcardDeckResponse;
import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.entity.Flashcard;
import com.ielts.backend.entity.FlashcardDeck;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Question;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.FlashcardDeckType;
import com.ielts.backend.exception.customException.ConflictException;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.repository.FlashcardDeckRepository;
import com.ielts.backend.repository.FlashcardRepository;
import com.ielts.backend.repository.LessonRepository;
import com.ielts.backend.repository.QuestionRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.TeacherFlashcardService;
import com.ielts.backend.service.flashcard.FlashcardAiExtractor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class TeacherFlashcardServiceImpl implements TeacherFlashcardService {

    private final UserRepository userRepository;
    private final LessonRepository lessonRepository;
    private final ExerciseRepository exerciseRepository;
    private final QuestionRepository questionRepository;
    private final FlashcardDeckRepository deckRepository;
    private final FlashcardRepository cardRepository;
    private final FlashcardAiExtractor aiExtractor;

    @Override
    @Transactional(readOnly = true)
    public TeacherLessonFlashcardsResponse getLessonFlashcards(UUID lessonId, String teacherUsername) {
        Lesson lesson = findOwnedLesson(lessonId, teacherUsername);
        Section section = lesson.getSection();
        Course course = section.getCourse();

        List<FlashcardDeck> decks = deckRepository.findByLessonIdAndDeckTypeOrderByOrderingAscCreatedAtAsc(
                lessonId, FlashcardDeckType.COURSE);
        List<UUID> deckIds = decks.stream().map(FlashcardDeck::getId).toList();
        Map<UUID, List<Flashcard>> cardsByDeck = deckIds.isEmpty() ? Map.of()
                : cardRepository.findByDeckIdInOrderByOrderingAscCreatedAtAsc(deckIds).stream()
                        .collect(Collectors.groupingBy(c -> c.getDeck().getId()));

        List<TeacherFlashcardDeckResponse> deckResponses = decks.stream()
                .map(d -> toTeacherDeckResponse(d, cardsByDeck.getOrDefault(d.getId(), List.of())))
                .toList();

        return TeacherLessonFlashcardsResponse.builder()
                .lessonId(lesson.getId())
                .lessonTitle(lesson.getTitle())
                .lessonStatus(lesson.getStatus())
                .sectionId(section.getId())
                .sectionTitle(section.getTitle())
                .courseId(course.getId())
                .courseTitle(course.getTitle())
                .courseStatus(course.getStatus())
                .courseSkillFocus(course.getSkillFocus())
                .decks(deckResponses)
                .build();
    }

    @Override
    public TeacherFlashcardDeckResponse createDeck(UUID lessonId, FlashcardDeckRequest request, String teacherUsername) {
        Lesson lesson = findOwnedLesson(lessonId, teacherUsername);
        ensureMutable(lesson);

        int ordering = request.getOrdering() != null
                ? request.getOrdering()
                : deckRepository.findMaxOrderingByLessonId(lessonId) + 1;

        FlashcardDeck deck = deckRepository.saveAndFlush(FlashcardDeck.builder()
                .lesson(lesson)
                .deckType(FlashcardDeckType.COURSE)
                .title(request.getTitle().trim())
                .description(blankToNull(request.getDescription()))
                .topicTag(blankToNull(request.getTopicTag()))
                .targetBand(blankToNull(request.getTargetBand()))
                .aiGenerated(Boolean.TRUE.equals(request.getAiGenerated()))
                .ordering(ordering)
                .isActive(request.getIsActive() == null || Boolean.TRUE.equals(request.getIsActive()))
                .build());

        List<Flashcard> savedCards = new ArrayList<>();
        if (request.getCards() != null && !request.getCards().isEmpty()) {
            int cardOrder = 1;
            for (FlashcardInputRequest input : request.getCards()) {
                int ord = input.getOrdering() != null ? input.getOrdering() : cardOrder++;
                savedCards.add(cardRepository.save(FlashcardServiceImpl.toNewCard(deck, input, ord)));
            }
            cardRepository.flush();
        }
        return toTeacherDeckResponse(deck, savedCards);
    }

    @Override
    public TeacherFlashcardDeckResponse updateDeck(UUID deckId, FlashcardDeckRequest request, String teacherUsername) {
        FlashcardDeck deck = findOwnedCourseDeck(deckId, teacherUsername);
        ensureMutable(deck.getLesson());

        deck.setTitle(request.getTitle().trim());
        deck.setDescription(blankToNull(request.getDescription()));
        deck.setTopicTag(blankToNull(request.getTopicTag()));
        deck.setTargetBand(blankToNull(request.getTargetBand()));
        if (request.getOrdering() != null) {
            deck.setOrdering(request.getOrdering());
        }
        if (request.getIsActive() != null) {
            deck.setIsActive(request.getIsActive());
        }
        FlashcardDeck saved = deckRepository.saveAndFlush(deck);
        List<Flashcard> cards = cardRepository.findByDeckIdOrderByOrderingAscCreatedAtAsc(deckId);
        return toTeacherDeckResponse(saved, cards);
    }

    @Override
    public void deleteDeck(UUID deckId, String teacherUsername) {
        FlashcardDeck deck = findOwnedCourseDeck(deckId, teacherUsername);
        ensureMutable(deck.getLesson());
        deckRepository.delete(deck);
    }

    @Override
    public List<FlashcardItemResponse> addCards(UUID deckId, FlashcardBatchRequest request, String teacherUsername) {
        FlashcardDeck deck = findOwnedCourseDeck(deckId, teacherUsername);
        ensureMutable(deck.getLesson());

        int nextOrder = cardRepository.findMaxOrderingByDeckId(deckId) + 1;
        List<Flashcard> saved = new ArrayList<>();
        for (FlashcardInputRequest input : request.getCards()) {
            int ord = input.getOrdering() != null ? input.getOrdering() : nextOrder++;
            saved.add(cardRepository.save(FlashcardServiceImpl.toNewCard(deck, input, ord)));
        }
        cardRepository.flush();
        return saved.stream().map(c -> FlashcardServiceImpl.toCardItem(c, null)).toList();
    }

    @Override
    public FlashcardItemResponse updateCard(UUID cardId, FlashcardInputRequest request, String teacherUsername) {
        Flashcard card = cardRepository.findByIdWithDeckHierarchy(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Flashcard", cardId));
        FlashcardDeck deck = card.getDeck();
        verifyOwnedCourseDeck(deck, teacherUsername);
        ensureMutable(deck.getLesson());

        FlashcardServiceImpl.applyCardUpdate(card, request);
        Flashcard saved = cardRepository.saveAndFlush(card);
        return FlashcardServiceImpl.toCardItem(saved, null);
    }

    @Override
    public void deleteCard(UUID cardId, String teacherUsername) {
        Flashcard card = cardRepository.findByIdWithDeckHierarchy(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Flashcard", cardId));
        FlashcardDeck deck = card.getDeck();
        verifyOwnedCourseDeck(deck, teacherUsername);
        ensureMutable(deck.getLesson());
        cardRepository.delete(card);
    }

    @Override
    @Transactional(readOnly = true)
    public AiExtractFlashcardsResponse aiExtract(UUID lessonId, AiExtractFlashcardsRequest request, String teacherUsername) {
        Lesson lesson = findOwnedLesson(lessonId, teacherUsername);
        ensureMutable(lesson);

        Course course = lesson.getSection().getCourse();
        SourceMode mode = request.getSourceMode() != null ? request.getSourceMode() : SourceMode.HYBRID;

        StringBuilder sourceBuilder = new StringBuilder();
        if (mode == SourceMode.LESSON_CONTENT || mode == SourceMode.HYBRID) {
            appendLessonContext(sourceBuilder, lesson);
        }
        if ((mode == SourceMode.CUSTOM_TOPIC || mode == SourceMode.HYBRID)
                && request.getSourceText() != null && !request.getSourceText().isBlank()) {
            if (!sourceBuilder.isEmpty()) {
                sourceBuilder.append("\n\n");
            }
            sourceBuilder.append(request.getSourceText().trim());
        }

        List<FlashcardDeck> existingDecks = deckRepository.findByLessonIdAndDeckTypeOrderByOrderingAscCreatedAtAsc(
                lessonId, FlashcardDeckType.COURSE);
        List<String> excludeTerms = existingDecks.isEmpty() ? List.of()
                : cardRepository.findByDeckIdInOrderByOrderingAscCreatedAtAsc(
                        existingDecks.stream().map(FlashcardDeck::getId).toList()).stream()
                        .map(Flashcard::getTerm)
                        .toList();

        int count = request.getCardCount() != null ? request.getCardCount() : 10;
        String skillFocus = course.getSkillFocus() != null ? course.getSkillFocus().name() : "GENERAL";

        return aiExtractor.extract(
                lesson.getTitle(),
                skillFocus,
                request.getTopic(),
                sourceBuilder.toString(),
                request.getTargetBand(),
                count,
                excludeTerms
        );
    }

    // ---------- Helpers ----------

    private void appendLessonContext(StringBuilder out, Lesson lesson) {
        List<Exercise> exercises = exerciseRepository.findByLessonIdOrderByOrderingAsc(lesson.getId());
        Set<String> passages = new LinkedHashSet<>();
        for (Exercise ex : exercises) {
            out.append("Exercise: ").append(ex.getTitle()).append('\n');
            if (ex.getInstruction() != null && !ex.getInstruction().isBlank()) {
                out.append(ex.getInstruction()).append('\n');
            }
            if (ex.getContent() != null) {
                Object transcript = ex.getContent().get("transcript");
                if (transcript instanceof String s && !s.isBlank()) {
                    passages.add(s);
                }
                Object prompt = ex.getContent().get("prompt");
                if (prompt instanceof String s && !s.isBlank()) {
                    passages.add(s);
                }
            }
            List<Question> questions = questionRepository.findByExerciseIdOrderByOrderingAsc(ex.getId());
            for (Question q : questions) {
                if (q.getReadingPassage() != null && !q.getReadingPassage().isBlank()) {
                    passages.add(q.getReadingPassage());
                }
                if (q.getQuestionText() != null && !q.getQuestionText().isBlank()) {
                    out.append("- ").append(q.getQuestionText()).append('\n');
                }
            }
        }
        for (String passage : passages) {
            out.append("\nPassage / Prompt:\n").append(passage).append('\n');
        }
    }

    private Lesson findOwnedLesson(UUID lessonId, String teacherUsername) {
        Users teacher = findTeacher(teacherUsername);
        Lesson lesson = lessonRepository.findByIdWithSectionAndCourse(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson", lessonId));
        if (!lesson.getSection().getCourse().getTeacher().getId().equals(teacher.getId())) {
            throw new ForbiddenException("You do not own this lesson");
        }
        return lesson;
    }

    private FlashcardDeck findOwnedCourseDeck(UUID deckId, String teacherUsername) {
        FlashcardDeck deck = deckRepository.findByIdWithHierarchy(deckId)
                .orElseThrow(() -> new ResourceNotFoundException("FlashcardDeck", deckId));
        verifyOwnedCourseDeck(deck, teacherUsername);
        return deck;
    }

    private void verifyOwnedCourseDeck(FlashcardDeck deck, String teacherUsername) {
        Users teacher = findTeacher(teacherUsername);
        if (deck.getDeckType() != FlashcardDeckType.COURSE || deck.getLesson() == null
                || !deck.getLesson().getSection().getCourse().getTeacher().getId().equals(teacher.getId())) {
            throw new ForbiddenException("You do not own this flashcard deck");
        }
    }

    private Users findTeacher(String teacherUsername) {
        if (teacherUsername == null) {
            throw new UnauthorizedException("Unknown user");
        }
        return userRepository.findByUsername(DbUserDetailsService.normalize(teacherUsername))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
    }

    private static void ensureMutable(Lesson lesson) {
        if (lesson.getSection().getCourse().getStatus() == ContentStatus.PENDING_REVIEW
                || lesson.getStatus() == ContentStatus.PENDING_REVIEW) {
            throw new ConflictException("CONTENT_PENDING_REVIEW",
                    "Nội dung đang chờ duyệt nên không thể chỉnh sửa flashcards.");
        }
    }

    private static TeacherFlashcardDeckResponse toTeacherDeckResponse(FlashcardDeck deck, List<Flashcard> cards) {
        return TeacherFlashcardDeckResponse.builder()
                .id(deck.getId())
                .lessonId(deck.getLesson() != null ? deck.getLesson().getId() : null)
                .title(deck.getTitle())
                .description(deck.getDescription())
                .topicTag(deck.getTopicTag())
                .targetBand(deck.getTargetBand())
                .aiGenerated(Boolean.TRUE.equals(deck.getAiGenerated()))
                .ordering(deck.getOrdering())
                .isActive(Boolean.TRUE.equals(deck.getIsActive()))
                .createdAt(deck.getCreatedAt())
                .updatedAt(deck.getUpdatedAt())
                .cards(cards.stream().map(c -> FlashcardServiceImpl.toCardItem(c, null)).toList())
                .build();
    }

    private static String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

