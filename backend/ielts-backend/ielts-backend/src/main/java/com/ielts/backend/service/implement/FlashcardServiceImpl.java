package com.ielts.backend.service.implement;

import com.ielts.backend.dto.request.FlashcardDeckRequest;
import com.ielts.backend.dto.request.FlashcardInputRequest;
import com.ielts.backend.dto.request.QuickSaveFlashcardRequest;
import com.ielts.backend.dto.response.FlashcardDeckSummaryResponse;
import com.ielts.backend.dto.response.FlashcardHubResponse;
import com.ielts.backend.dto.response.FlashcardItemResponse;
import com.ielts.backend.dto.response.FlashcardReviewResponse;
import com.ielts.backend.dto.response.FlashcardStudySessionResponse;
import com.ielts.backend.entity.Course;
import com.ielts.backend.entity.Enrollment;
import com.ielts.backend.entity.Flashcard;
import com.ielts.backend.entity.FlashcardDeck;
import com.ielts.backend.entity.Lesson;
import com.ielts.backend.entity.Section;
import com.ielts.backend.entity.UserDeckProgress;
import com.ielts.backend.entity.UserFlashcardProgress;
import com.ielts.backend.entity.UserFlashcardReviewLog;
import com.ielts.backend.entity.Users;
import com.ielts.backend.enums.ContentStatus;
import com.ielts.backend.enums.FlashcardDeckType;
import com.ielts.backend.enums.FlashcardMasteryStatus;
import com.ielts.backend.enums.FlashcardRating;
import com.ielts.backend.enums.Role;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ConflictException;
import com.ielts.backend.exception.customException.ForbiddenException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.repository.EnrollmentRepository;
import com.ielts.backend.repository.FlashcardDeckRepository;
import com.ielts.backend.repository.FlashcardRepository;
import com.ielts.backend.repository.FlashcardRepository.DeckCardCount;
import com.ielts.backend.repository.LessonRepository;
import com.ielts.backend.repository.SectionRepository;
import com.ielts.backend.repository.UserDeckProgressRepository;
import com.ielts.backend.repository.UserDeckProgressRepository.DeckLearnerCount;
import com.ielts.backend.repository.UserFlashcardProgressRepository;
import com.ielts.backend.repository.UserFlashcardProgressRepository.DeckCardStats;
import com.ielts.backend.repository.UserFlashcardReviewLogRepository;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.CourseAccessService;
import com.ielts.backend.service.FlashcardService;
import com.ielts.backend.service.flashcard.Sm2Scheduler;
import com.ielts.backend.service.flashcard.Sm2Scheduler.ScheduleUpdate;
import com.ielts.backend.service.progress.EnrollmentProgressSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FlashcardServiceImpl implements FlashcardService {

    private static final String DEFAULT_SAVED_DECK_TITLE = "Từ vựng đã lưu";
    private static final int DUE_SESSION_LIMIT = 40;

    private final FlashcardDeckRepository deckRepository;
    private final FlashcardRepository cardRepository;
    private final UserFlashcardProgressRepository cardProgressRepository;
    private final UserDeckProgressRepository deckProgressRepository;
    private final UserFlashcardReviewLogRepository reviewLogRepository;
    private final SectionRepository sectionRepository;
    private final LessonRepository lessonRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final CourseAccessService courseAccessService;
    private final Sm2Scheduler sm2Scheduler;
    private final EnrollmentProgressSyncService enrollmentProgressSyncService;

    @Override
    public List<FlashcardDeckSummaryResponse> getSectionDecks(UUID sectionId, String username) {
        Section section = sectionRepository.findByIdWithCourse(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section", sectionId));
        courseAccessService.checkSectionAccess(section, username);

        List<FlashcardDeck> decks = deckRepository.findActiveCourseDecksBySectionId(
                sectionId, FlashcardDeckType.COURSE, ContentStatus.APPROVED);
        Users user = findUserOrNull(username);
        return summarizeDecks(decks, user != null ? user.getId() : null);
    }

    @Override
    public List<FlashcardDeckSummaryResponse> getLessonDecks(UUID lessonId, String username) {
        Lesson lesson = lessonRepository.findVisibleByIdWithSectionAndCourse(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson", lessonId));
        courseAccessService.checkLessonAccess(lesson, username);

        List<FlashcardDeck> decks = deckRepository.findByLessonIdAndDeckTypeAndIsActiveTrueOrderByOrderingAscCreatedAtAsc(
                lessonId, FlashcardDeckType.COURSE);
        Users user = findUserOrNull(username);
        return summarizeDecks(decks, user != null ? user.getId() : null);
    }

    @Override
    public FlashcardHubResponse getHub(String username) {
        Users user = requireStudent(username);
        List<Enrollment> enrollments = enrollmentRepository.findActiveInVisibleCoursesByUserId(user.getId());
        List<UUID> courseIds = enrollments.stream().map(e -> e.getCourse().getId()).toList();

        List<FlashcardDeck> courseDecksRaw = courseIds.isEmpty() ? List.of()
                : deckRepository.findActiveCourseDecksByCourseIds(
                        courseIds, FlashcardDeckType.COURSE, ContentStatus.APPROVED);
        List<FlashcardDeck> personalDecksRaw = deckRepository.findByOwnerUserIdAndDeckTypeAndIsActiveTrueOrderByUpdatedAtDesc(
                user.getId(), FlashcardDeckType.PERSONAL);

        List<FlashcardDeckSummaryResponse> courseDecks = summarizeDecks(courseDecksRaw, user.getId());
        List<FlashcardDeckSummaryResponse> personalDecks = summarizeDecks(personalDecksRaw, user.getId());

        List<FlashcardDeckSummaryResponse> all = new ArrayList<>();
        all.addAll(courseDecks);
        all.addAll(personalDecks);

        int totalDue = all.stream().mapToInt(FlashcardDeckSummaryResponse::getDueCards).sum();
        int totalLearned = all.stream().mapToInt(FlashcardDeckSummaryResponse::getLearnedCards).sum();
        int totalMastered = all.stream().mapToInt(FlashcardDeckSummaryResponse::getMasteredCards).sum();
        long reviewedToday = reviewLogRepository.countReviewedSince(user.getId(), LocalDate.now().atStartOfDay());

        return FlashcardHubResponse.builder()
                .totalDueCards(totalDue)
                .totalLearnedCards(totalLearned)
                .totalMasteredCards(totalMastered)
                .reviewedToday(reviewedToday)
                .courseDecks(courseDecks)
                .personalDecks(personalDecks)
                .build();
    }

    @Override
    public FlashcardStudySessionResponse getStudySession(UUID deckId, String mode, String username) {
        FlashcardDeck deck = deckRepository.findByIdWithHierarchy(deckId)
                .orElseThrow(() -> new ResourceNotFoundException("FlashcardDeck", deckId));
        Users user = checkDeckReadAccess(deck, username);

        UUID userId = user != null ? user.getId() : null;
        FlashcardDeckSummaryResponse summary = summarizeDecks(List.of(deck), userId).get(0);
        List<Flashcard> cards = cardRepository.findByDeckIdOrderByOrderingAscCreatedAtAsc(deckId);
        Map<UUID, UserFlashcardProgress> progressMap = loadProgressMap(userId, cards);

        String normalizedMode = normalizeMode(mode);
        LocalDateTime now = LocalDateTime.now();

        List<FlashcardItemResponse> items = cards.stream()
                .filter(card -> matchesStudyMode(progressMap.get(card.getId()), normalizedMode, now))
                .map(card -> toCardItem(card, progressMap.get(card.getId())))
                .toList();

        return FlashcardStudySessionResponse.builder()
                .deck(summary)
                .mode(normalizedMode)
                .cards(items)
                .build();
    }

    @Override
    public FlashcardStudySessionResponse getDueStudySession(String username) {
        Users user = requireStudent(username);
        List<Enrollment> enrollments = enrollmentRepository.findActiveInVisibleCoursesByUserId(user.getId());
        List<UUID> courseIds = enrollments.stream().map(e -> e.getCourse().getId()).toList();

        List<FlashcardDeck> decks = new ArrayList<>();
        if (!courseIds.isEmpty()) {
            decks.addAll(deckRepository.findActiveCourseDecksByCourseIds(
                    courseIds, FlashcardDeckType.COURSE, ContentStatus.APPROVED));
        }
        decks.addAll(deckRepository.findByOwnerUserIdAndDeckTypeAndIsActiveTrueOrderByUpdatedAtDesc(
                user.getId(), FlashcardDeckType.PERSONAL));

        if (decks.isEmpty()) {
            return FlashcardStudySessionResponse.builder()
                    .deck(null)
                    .mode("DUE")
                    .cards(List.of())
                    .build();
        }

        List<UUID> deckIds = decks.stream().map(FlashcardDeck::getId).toList();
        List<Flashcard> allCards = cardRepository.findByDeckIdInOrderByOrderingAscCreatedAtAsc(deckIds);
        Map<UUID, UserFlashcardProgress> progressMap = loadProgressMap(user.getId(), allCards);
        LocalDateTime now = LocalDateTime.now();

        List<FlashcardItemResponse> dueItems = allCards.stream()
                .filter(card -> matchesStudyMode(progressMap.get(card.getId()), "DUE", now))
                .sorted(Comparator
                        .comparing((Flashcard c) -> progressMap.containsKey(c.getId()) ? 0 : 1)
                        .thenComparing(c -> {
                            UserFlashcardProgress p = progressMap.get(c.getId());
                            return p != null && p.getNextReviewAt() != null ? p.getNextReviewAt() : LocalDateTime.MAX;
                        }))
                .limit(DUE_SESSION_LIMIT)
                .map(c -> toCardItem(c, progressMap.get(c.getId())))
                .toList();

        return FlashcardStudySessionResponse.builder()
                .deck(null)
                .mode("DUE")
                .cards(dueItems)
                .build();
    }

    @Override
    @Transactional
    public FlashcardReviewResponse reviewCard(UUID cardId, FlashcardRating rating, String username) {
        Users user = requireStudent(username);
        Flashcard card = cardRepository.findByIdWithDeckHierarchy(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Flashcard", cardId));
        FlashcardDeck deck = card.getDeck();
        checkDeckReadAccess(deck, username);

        LocalDateTime now = LocalDateTime.now();
        UserFlashcardProgress cardProgress = cardProgressRepository.findByUserIdAndCardId(user.getId(), cardId)
                .orElseGet(() -> UserFlashcardProgress.builder()
                        .user(user)
                        .card(card)
                        .status(FlashcardMasteryStatus.NEW)
                        .easeFactor(Sm2Scheduler.DEFAULT_EASE_FACTOR)
                        .intervalDays(0)
                        .repetitions(0)
                        .lapses(0)
                        .build());

        ScheduleUpdate update = sm2Scheduler.schedule(
                cardProgress.getEaseFactor(),
                cardProgress.getIntervalDays(),
                cardProgress.getRepetitions(),
                cardProgress.getLapses(),
                rating,
                now);

        cardProgress.setStatus(update.status());
        cardProgress.setEaseFactor(update.easeFactor());
        cardProgress.setIntervalDays(update.intervalDays());
        cardProgress.setRepetitions(update.repetitions());
        cardProgress.setLapses(update.lapses());
        cardProgress.setLastReviewedAt(update.lastReviewedAt());
        cardProgress.setNextReviewAt(update.nextReviewAt());
        cardProgressRepository.saveAndFlush(cardProgress);

        reviewLogRepository.save(UserFlashcardReviewLog.builder()
                .user(user)
                .card(card)
                .deck(deck)
                .rating(rating)
                .reviewedAt(now)
                .build());

        int totalCards = Math.toIntExact(cardRepository.countByDeckId(deck.getId()));
        int learnedCards = Math.toIntExact(cardProgressRepository.countLearnedInDeck(user.getId(), deck.getId()));
        int masteredCards = Math.toIntExact(cardProgressRepository.countMasteredInDeck(
                user.getId(), deck.getId(), FlashcardMasteryStatus.MASTERED));

        UserDeckProgress deckProgress = deckProgressRepository.findByUserIdAndDeckId(user.getId(), deck.getId())
                .orElseGet(() -> UserDeckProgress.builder()
                        .user(user)
                        .deck(deck)
                        .build());

        boolean wasCompleted = deckProgress.getCompletedAt() != null;
        boolean meetsThreshold = sm2Scheduler.isDeckCompleted(learnedCards, totalCards);
        boolean deckJustCompleted = !wasCompleted && meetsThreshold;

        deckProgress.setLearnedCards(learnedCards);
        deckProgress.setMasteredCards(masteredCards);
        deckProgress.setTotalCardsSnapshot(totalCards);
        deckProgress.setLastStudiedAt(now);
        if (deckJustCompleted) {
            deckProgress.setCompletedAt(now);
        }
        deckProgressRepository.saveAndFlush(deckProgress);

        UUID courseId = null;
        BigDecimal courseProgressPercent = null;
        if (deck.getDeckType() == FlashcardDeckType.COURSE && deck.getLesson() != null) {
            courseId = deck.getLesson().getSection().getCourse().getId();
            courseProgressPercent = enrollmentProgressSyncService.syncForUserAndDeck(user.getId(), deck.getId());
        }

        FlashcardDeckSummaryResponse deckSummary = summarizeDecks(List.of(deck), user.getId()).get(0);
        return FlashcardReviewResponse.builder()
                .card(toCardItem(card, cardProgress))
                .deck(deckSummary)
                .deckJustCompleted(deckJustCompleted)
                .courseId(courseId)
                .courseProgressPercent(courseProgressPercent)
                .build();
    }

    @Override
    @Transactional
    public FlashcardDeckSummaryResponse createPersonalDeck(FlashcardDeckRequest request, String username) {
        Users user = requireStudent(username);
        FlashcardDeck deck = deckRepository.saveAndFlush(FlashcardDeck.builder()
                .ownerUser(user)
                .deckType(FlashcardDeckType.PERSONAL)
                .title(request.getTitle().trim())
                .description(blankToNull(request.getDescription()))
                .topicTag(blankToNull(request.getTopicTag()))
                .targetBand(blankToNull(request.getTargetBand()))
                .aiGenerated(false)
                .ordering(0)
                .isActive(true)
                .build());

        if (request.getCards() != null && !request.getCards().isEmpty()) {
            int order = 1;
            for (FlashcardInputRequest input : request.getCards()) {
                cardRepository.save(toNewCard(deck, input, input.getOrdering() != null ? input.getOrdering() : order++));
            }
            cardRepository.flush();
        }
        return summarizeDecks(List.of(deck), user.getId()).get(0);
    }

    @Override
    @Transactional
    public FlashcardDeckSummaryResponse updatePersonalDeck(UUID deckId, FlashcardDeckRequest request, String username) {
        Users user = requireStudent(username);
        FlashcardDeck deck = findOwnedPersonalDeck(deckId, user.getId());
        deck.setTitle(request.getTitle().trim());
        deck.setDescription(blankToNull(request.getDescription()));
        deck.setTopicTag(blankToNull(request.getTopicTag()));
        deck.setTargetBand(blankToNull(request.getTargetBand()));
        deckRepository.saveAndFlush(deck);
        return summarizeDecks(List.of(deck), user.getId()).get(0);
    }

    @Override
    @Transactional
    public void deletePersonalDeck(UUID deckId, String username) {
        Users user = requireStudent(username);
        FlashcardDeck deck = findOwnedPersonalDeck(deckId, user.getId());
        deckRepository.delete(deck);
    }

    @Override
    @Transactional
    public FlashcardItemResponse addPersonalCard(UUID deckId, FlashcardInputRequest request, String username) {
        Users user = requireStudent(username);
        FlashcardDeck deck = findOwnedPersonalDeck(deckId, user.getId());
        int nextOrder = request.getOrdering() != null
                ? request.getOrdering()
                : cardRepository.findMaxOrderingByDeckId(deckId) + 1;
        Flashcard saved = cardRepository.saveAndFlush(toNewCard(deck, request, nextOrder));
        return toCardItem(saved, null);
    }

    @Override
    @Transactional
    public FlashcardItemResponse updatePersonalCard(UUID cardId, FlashcardInputRequest request, String username) {
        Users user = requireStudent(username);
        Flashcard card = findOwnedPersonalCard(cardId, user.getId());
        applyCardUpdate(card, request);
        Flashcard saved = cardRepository.saveAndFlush(card);
        UserFlashcardProgress progress = cardProgressRepository.findByUserIdAndCardId(user.getId(), saved.getId()).orElse(null);
        return toCardItem(saved, progress);
    }

    @Override
    @Transactional
    public void deletePersonalCard(UUID cardId, String username) {
        Users user = requireStudent(username);
        Flashcard card = findOwnedPersonalCard(cardId, user.getId());
        cardRepository.delete(card);
    }

    @Override
    @Transactional
    public FlashcardItemResponse quickSaveToPersonal(QuickSaveFlashcardRequest request, String username) {
        Users user = requireStudent(username);
        String term = request.getTerm().trim();
        FlashcardDeck deck;
        if (request.getDeckId() != null) {
            deck = findOwnedPersonalDeck(request.getDeckId(), user.getId());
        } else {
            deck = deckRepository.findFirstByOwnerUserIdAndDeckTypeAndTitleAndIsActiveTrue(
                            user.getId(), FlashcardDeckType.PERSONAL, DEFAULT_SAVED_DECK_TITLE)
                    .orElseGet(() -> deckRepository.saveAndFlush(FlashcardDeck.builder()
                            .ownerUser(user)
                            .deckType(FlashcardDeckType.PERSONAL)
                            .title(DEFAULT_SAVED_DECK_TITLE)
                            .description("Các từ vựng bạn đã lưu nhanh trong quá trình đọc bài và luyện tập.")
                            .topicTag("Saved Vocabulary")
                            .isActive(true)
                            .build()));
        }

        if (cardRepository.existsByDeckIdAndTermIgnoreCase(deck.getId(), term)) {
            throw new ConflictException("CARD_ALREADY_EXISTS", "Từ \"" + term + "\" đã có trong bộ thẻ này.");
        }

        String defVi = blankToNull(request.getDefinitionVi());
        String defEn = blankToNull(request.getDefinitionEn());
        if (defVi == null && defEn == null) {
            throw new BadRequestException("DEFINITION_REQUIRED", "Cần có nghĩa tiếng Việt hoặc tiếng Anh cho thẻ.");
        }

        int nextOrder = cardRepository.findMaxOrderingByDeckId(deck.getId()) + 1;
        Flashcard saved = cardRepository.saveAndFlush(Flashcard.builder()
                .deck(deck)
                .term(term)
                .phonetic(blankToNull(request.getPhonetic()))
                .partOfSpeech(blankToNull(request.getPartOfSpeech()))
                .definitionVi(defVi != null ? defVi : defEn)
                .definitionEn(defEn)
                .exampleSentence(blankToNull(request.getExampleSentence()))
                .audioUrl(blankToNull(request.getAudioUrl()))
                .collocations(new ArrayList<>())
                .synonyms(new ArrayList<>())
                .ordering(nextOrder)
                .build());
        return toCardItem(saved, null);
    }

    // ---------- Helpers ----------

    private List<FlashcardDeckSummaryResponse> summarizeDecks(List<FlashcardDeck> decks, UUID userId) {
        if (decks.isEmpty()) {
            return List.of();
        }
        List<UUID> deckIds = decks.stream().map(FlashcardDeck::getId).toList();
        Map<UUID, Integer> cardCounts = cardRepository.countByDeckIds(deckIds).stream()
                .collect(Collectors.toMap(DeckCardCount::getDeckId, c -> Math.toIntExact(c.getTotal())));
        Map<UUID, DeckCardStats> cardStats = userId == null ? Map.of()
                : cardProgressRepository.summarizeByUserIdAndDeckIds(
                        userId, deckIds, FlashcardMasteryStatus.MASTERED, FlashcardMasteryStatus.LEARNING, LocalDateTime.now())
                        .stream()
                        .collect(Collectors.toMap(DeckCardStats::getDeckId, Function.identity()));
        Map<UUID, UserDeckProgress> deckProgressMap = userId == null ? Map.of()
                : deckProgressRepository.findByUserIdAndDeckIdIn(userId, deckIds).stream()
                        .collect(Collectors.toMap(p -> p.getDeck().getId(), Function.identity()));
        Map<UUID, Long> completedLearnerCounts = deckProgressRepository.countCompletedLearnersByDeckIds(deckIds).stream()
                .collect(Collectors.toMap(DeckLearnerCount::getDeckId, DeckLearnerCount::getTotal));

        return decks.stream().map(deck -> {
            int count = cardCounts.getOrDefault(deck.getId(), 0);
            DeckCardStats stats = cardStats.get(deck.getId());
            UserDeckProgress dp = deckProgressMap.get(deck.getId());

            int learned = stats != null ? Math.toIntExact(stats.getLearnedCount()) : 0;
            int mastered = stats != null ? Math.toIntExact(stats.getMasteredCount()) : 0;
            int touched = stats != null ? Math.toIntExact(stats.getTouchedCount()) : 0;
            int dueTouched = stats != null ? Math.toIntExact(stats.getDueCount()) : 0;
            int newCards = userId == null ? count : Math.max(0, count - touched);
            int wrongCards = stats != null ? Math.toIntExact(stats.getWrongCount()) : 0;
            int dueCards = userId == null ? count : newCards + dueTouched;
            long learnerCount = completedLearnerCounts.getOrDefault(deck.getId(), 0L);

            Lesson lesson = deck.getLesson();
            Section section = lesson != null ? lesson.getSection() : null;
            Course course = section != null ? section.getCourse() : null;

            return FlashcardDeckSummaryResponse.builder()
                    .id(deck.getId())
                    .lessonId(lesson != null ? lesson.getId() : null)
                    .lessonTitle(lesson != null ? lesson.getTitle() : null)
                    .sectionId(section != null ? section.getId() : null)
                    .courseId(course != null ? course.getId() : null)
                    .courseTitle(course != null ? course.getTitle() : null)
                    .deckType(deck.getDeckType())
                    .title(deck.getTitle())
                    .description(deck.getDescription())
                    .topicTag(deck.getTopicTag())
                    .targetBand(deck.getTargetBand())
                    .aiGenerated(Boolean.TRUE.equals(deck.getAiGenerated()))
                    .ordering(deck.getOrdering())
                    .isActive(Boolean.TRUE.equals(deck.getIsActive()))
                    .cardCount(count)
                    .learnedCards(learned)
                    .masteredCards(mastered)
                    .dueCards(dueCards)
                    .newCards(newCards)
                    .wrongCards(wrongCards)
                    .completedLearnerCount(learnerCount)
                    .completed(dp != null && dp.getCompletedAt() != null)
                    .completedAt(dp != null ? dp.getCompletedAt() : null)
                    .lastStudiedAt(dp != null ? dp.getLastStudiedAt() : null)
                    .build();
        }).toList();
    }

    private Users checkDeckReadAccess(FlashcardDeck deck, String username) {
        if (!Boolean.TRUE.equals(deck.getIsActive())) {
            throw new ResourceNotFoundException("FlashcardDeck", deck.getId());
        }
        if (deck.getDeckType() == FlashcardDeckType.COURSE) {
            if (deck.getLesson() == null) {
                throw new ResourceNotFoundException("FlashcardDeck", deck.getId());
            }
            courseAccessService.checkLessonAccess(deck.getLesson(), username);
            return findUserOrNull(username);
        }
        Users user = requireStudent(username);
        if (deck.getOwnerUser() == null || !deck.getOwnerUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You do not own this personal flashcard deck");
        }
        return user;
    }

    private Map<UUID, UserFlashcardProgress> loadProgressMap(UUID userId, List<Flashcard> cards) {
        if (userId == null || cards.isEmpty()) {
            return Map.of();
        }
        List<UUID> cardIds = cards.stream().map(Flashcard::getId).toList();
        return cardProgressRepository.findByUserIdAndCardIdIn(userId, cardIds).stream()
                .collect(Collectors.toMap(p -> p.getCard().getId(), Function.identity()));
    }

    private static boolean matchesStudyMode(UserFlashcardProgress progress, String mode, LocalDateTime now) {
        if ("ALL".equals(mode)) {
            return true;
        }
        if ("UNLEARNED".equals(mode)) {
            return progress == null || progress.getRepetitions() == 0;
        }
        if ("WRONG".equals(mode)) {
            return progress != null
                    && (progress.getLapses() > 0 || progress.getStatus() == FlashcardMasteryStatus.LEARNING);
        }
        // DUE: untouched (NEW) or nextReviewAt <= now
        return progress == null
                || progress.getNextReviewAt() == null
                || !progress.getNextReviewAt().isAfter(now);
    }

    private static String normalizeMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return "DUE";
        }
        String upper = mode.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(upper) || "UNLEARNED".equals(upper) || "WRONG".equals(upper) || "DUE".equals(upper)) {
            return upper;
        }
        return "DUE";
    }

    static FlashcardItemResponse toCardItem(Flashcard card, UserFlashcardProgress progress) {
        return FlashcardItemResponse.builder()
                .id(card.getId())
                .deckId(card.getDeck().getId())
                .term(card.getTerm())
                .phonetic(card.getPhonetic())
                .partOfSpeech(card.getPartOfSpeech())
                .definitionVi(card.getDefinitionVi())
                .definitionEn(card.getDefinitionEn())
                .exampleSentence(card.getExampleSentence())
                .collocations(card.getCollocations() != null ? card.getCollocations() : List.of())
                .synonyms(card.getSynonyms() != null ? card.getSynonyms() : List.of())
                .bandLevel(card.getBandLevel())
                .audioUrl(card.getAudioUrl())
                .ordering(card.getOrdering())
                .masteryStatus(progress != null ? progress.getStatus() : FlashcardMasteryStatus.NEW)
                .easeFactor(progress != null ? progress.getEaseFactor() : Sm2Scheduler.DEFAULT_EASE_FACTOR)
                .intervalDays(progress != null ? progress.getIntervalDays() : 0)
                .repetitions(progress != null ? progress.getRepetitions() : 0)
                .lapses(progress != null ? progress.getLapses() : 0)
                .lastReviewedAt(progress != null ? progress.getLastReviewedAt() : null)
                .nextReviewAt(progress != null ? progress.getNextReviewAt() : null)
                .build();
    }

    static Flashcard toNewCard(FlashcardDeck deck, FlashcardInputRequest req, int ordering) {
        return Flashcard.builder()
                .deck(deck)
                .term(req.getTerm().trim())
                .phonetic(blankToNull(req.getPhonetic()))
                .partOfSpeech(blankToNull(req.getPartOfSpeech()))
                .definitionVi(req.getDefinitionVi().trim())
                .definitionEn(blankToNull(req.getDefinitionEn()))
                .exampleSentence(blankToNull(req.getExampleSentence()))
                .collocations(cleanList(req.getCollocations()))
                .synonyms(cleanList(req.getSynonyms()))
                .bandLevel(blankToNull(req.getBandLevel()))
                .audioUrl(blankToNull(req.getAudioUrl()))
                .ordering(ordering)
                .build();
    }

    static void applyCardUpdate(Flashcard card, FlashcardInputRequest req) {
        card.setTerm(req.getTerm().trim());
        card.setPhonetic(blankToNull(req.getPhonetic()));
        card.setPartOfSpeech(blankToNull(req.getPartOfSpeech()));
        card.setDefinitionVi(req.getDefinitionVi().trim());
        card.setDefinitionEn(blankToNull(req.getDefinitionEn()));
        card.setExampleSentence(blankToNull(req.getExampleSentence()));
        card.setCollocations(cleanList(req.getCollocations()));
        card.setSynonyms(cleanList(req.getSynonyms()));
        card.setBandLevel(blankToNull(req.getBandLevel()));
        card.setAudioUrl(blankToNull(req.getAudioUrl()));
        if (req.getOrdering() != null) {
            card.setOrdering(req.getOrdering());
        }
    }

    private FlashcardDeck findOwnedPersonalDeck(UUID deckId, UUID userId) {
        FlashcardDeck deck = deckRepository.findByIdWithHierarchy(deckId)
                .orElseThrow(() -> new ResourceNotFoundException("FlashcardDeck", deckId));
        if (deck.getDeckType() != FlashcardDeckType.PERSONAL || deck.getOwnerUser() == null
                || !deck.getOwnerUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not own this personal flashcard deck");
        }
        return deck;
    }

    private Flashcard findOwnedPersonalCard(UUID cardId, UUID userId) {
        Flashcard card = cardRepository.findByIdWithDeckHierarchy(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Flashcard", cardId));
        FlashcardDeck deck = card.getDeck();
        if (deck.getDeckType() != FlashcardDeckType.PERSONAL || deck.getOwnerUser() == null
                || !deck.getOwnerUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not own this personal flashcard");
        }
        return card;
    }

    private Users requireStudent(String username) {
        if (username == null) {
            throw new UnauthorizedException("Login required");
        }
        Users user = userRepository.findByUsername(DbUserDetailsService.normalize(username))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
        if (user.getRole() != Role.STUDENT) {
            throw new ForbiddenException("Only students can access personal flashcard progress");
        }
        return user;
    }

    private Users findUserOrNull(String username) {
        return username == null ? null
                : userRepository.findByUsername(DbUserDetailsService.normalize(username)).orElse(null);
    }

    private static List<String> cleanList(List<String> list) {
        if (list == null) {
            return new ArrayList<>();
        }
        return list.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

