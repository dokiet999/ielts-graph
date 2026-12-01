import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { CourseCard } from '@/features/courses/CourseCard'
import { AiExtractFlashcardsDialog } from '@/features/teacher/AiExtractFlashcardsDialog'
import { api } from '@/lib/api'
import type { CourseSummary, FlashcardStudySession } from '@/lib/types'
import { FlashcardDeckCard } from './FlashcardDeckCard'
import { FlashcardStudyPage } from './FlashcardStudyPage'
import { VocabularyDeckDetailPage } from './VocabularyDeckDetailPage'

vi.mock('@/lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/lib/api')>()
  return {
    ...actual,
    api: {
      ...actual.api,
      flashcardDeckStudy: vi.fn(),
      reviewFlashcard: vi.fn(),
      quickSaveFlashcard: vi.fn(),
      teacherAiExtractFlashcards: vi.fn(),
      teacherCreateFlashcardDeck: vi.fn(),
    },
  }
})

function renderWithQuery(ui: React.ReactElement, route = '/') {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[route]}>{ui}</MemoryRouter>
    </QueryClientProvider>,
  )
}

const sessionFixture: FlashcardStudySession = {
  deck: {
    id: 'deck-1',
    lessonId: 'les-1',
    lessonTitle: 'Skimming',
    sectionId: 'sec-1',
    courseId: 'course-1',
    courseTitle: 'Reading Foundations',
    deckType: 'COURSE',
    title: 'Urban Farming Vocabulary',
    description: null,
    topicTag: 'Environment',
    targetBand: '6.5',
    aiGenerated: true,
    ordering: 1,
    isActive: true,
    cardCount: 1,
    learnedCards: 0,
    masteredCards: 0,
    dueCards: 1,
    completed: false,
    completedAt: null,
    lastStudiedAt: null,
  },
  mode: 'ALL',
  cards: [
    {
      id: 'card-1',
      deckId: 'deck-1',
      term: 'arable',
      phonetic: '/ˈær.ə.bəl/',
      partOfSpeech: 'adjective',
      definitionVi: 'có thể canh tác được',
      definitionEn: 'Suitable for growing crops.',
      exampleSentence: 'Arable land is declining.',
      collocations: ['arable land'],
      synonyms: ['cultivable'],
      bandLevel: '7.0',
      audioUrl: null,
      ordering: 1,
      masteryStatus: 'NEW',
      easeFactor: 2.5,
      intervalDays: 0,
      repetitions: 0,
      lapses: 0,
      lastReviewedAt: null,
      nextReviewAt: null,
    },
  ],
}

describe('Flashcards feature', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('CourseCard combines exercises and flashcard decks equally in progress percentage', () => {
    const course: CourseSummary = {
      id: 'c-1',
      title: 'Reading Foundations',
      level: 'INTERMEDIATE',
      teacher: { id: 't-1', fullName: 'Demo Teacher' },
      enrollmentStatus: 'IN_PROGRESS',
      enrolledAt: '2026-10-01T00:00:00',
      sectionCount: 1,
      exerciseCount: 1,
      completedExerciseCount: 0,
      flashcardDeckCount: 1,
      completedFlashcardDeckCount: 1,
    }
    renderWithQuery(<CourseCard course={course} />)
    expect(screen.getByText('Bài luyện: 0/1 bài')).toBeInTheDocument()
    expect(screen.getByText('Flashcards: 1/1 bộ')).toBeInTheDocument()
    expect(screen.getByText('50%')).toBeInTheDocument()
  })

  it('FlashcardStudyPage flips card and submits SM-2 rating', async () => {
    const user = userEvent.setup()
    vi.mocked(api.flashcardDeckStudy).mockResolvedValue(sessionFixture)
    vi.mocked(api.reviewFlashcard).mockResolvedValue({
      card: { ...sessionFixture.cards[0], masteryStatus: 'REVIEWING', repetitions: 1, intervalDays: 1 },
      deck: { ...sessionFixture.deck!, learnedCards: 1, dueCards: 0, completed: true },
      deckJustCompleted: true,
      courseId: 'course-1',
      courseProgressPercent: 50,
    })

    renderWithQuery(
      <Routes>
        <Route path="/flashcards/study/:deckId" element={<FlashcardStudyPage />} />
      </Routes>,
      '/flashcards/study/deck-1?mode=ALL',
    )

    expect(await screen.findByRole('heading', { name: 'arable' })).toBeInTheDocument()
    expect(screen.queryByText(/Band 7\.0/i)).not.toBeInTheDocument()
    const cardButton = screen.getByRole('button', { name: /Mặt trước thẻ ghi nhớ/i })
    expect(cardButton).not.toHaveClass('is-flipped')

    await user.click(screen.getByRole('button', { name: /Lật thẻ xem đáp án/i }))
    expect(cardButton).toHaveClass('is-flipped')
    expect(screen.getByText('có thể canh tác được')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Chưa nhớ/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Khó/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Rất dễ/i })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Tiếp theo/i }))
    expect(api.reviewFlashcard).toHaveBeenCalledWith('card-1', 'GOOD')
    expect(await screen.findByText(/Hoàn thành phiên ôn tập!/i)).toBeInTheDocument()
  })

  it('AiExtractFlashcardsDialog generates draft cards and saves a new deck', async () => {
    const user = userEvent.setup()
    vi.mocked(api.teacherAiExtractFlashcards).mockResolvedValue({
      deckTitle: 'AI Ecology Deck',
      topicTag: 'Ecology',
      cards: [
        {
          term: 'mitigate',
          phonetic: '/ˈmɪt.ɪ.ɡeɪt/',
          partOfSpeech: 'verb',
          definitionVi: 'giảm nhẹ',
          definitionEn: 'make less severe',
          exampleSentence: 'Mitigate climate risks.',
          collocations: ['mitigate risks'],
          synonyms: ['alleviate'],
          bandLevel: '7.5',
        },
      ],
    })
    vi.mocked(api.teacherCreateFlashcardDeck).mockResolvedValue({
      id: 'deck-new',
      lessonId: 'les-1',
      title: 'AI Ecology Deck',
      aiGenerated: true,
      ordering: 1,
      isActive: true,
      createdAt: '2026-11-28T00:00:00',
      updatedAt: '2026-11-28T00:00:00',
      cards: [],
    })

    const onOpenChange = vi.fn()
    renderWithQuery(
      <AiExtractFlashcardsDialog
        lessonId="les-1"
        lessonTitle="Ecology"
        existingDecks={[]}
        open={true}
        onOpenChange={onOpenChange}
      />,
    )

    await user.click(screen.getByRole('button', { name: /Tạo bản nháp bằng AI/i }))
    expect(await screen.findByDisplayValue('mitigate')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Lưu 1 thẻ vào bài học/i }))
    expect(api.teacherCreateFlashcardDeck).toHaveBeenCalledWith(
      'les-1',
      expect.objectContaining({
        title: 'AI Ecology Deck',
        aiGenerated: true,
        cards: expect.arrayContaining([
          expect.objectContaining({ term: 'mitigate', definitionVi: 'giảm nhẹ' }),
        ]),
      }),
    )
  })

  it('VocabularyDeckDetailPage shows status pills, expands word context, toggles hide-definition and switches to Flashcard view', async () => {
    const user = userEvent.setup()
    vi.mocked(api.flashcardDeckStudy).mockResolvedValue({
      ...sessionFixture,
      deck: {
        ...sessionFixture.deck!,
        title: 'IELTS 6.0 - Writing - Education',
        cardCount: 1,
        learnedCards: 1,
        newCards: 0,
        dueCards: 1,
        wrongCards: 0,
        completedLearnerCount: 10,
      },
    })

    renderWithQuery(
      <Routes>
        <Route path="/vocabulary/:deckId" element={<VocabularyDeckDetailPage />} />
      </Routes>,
      '/vocabulary/deck-1',
    )

    expect(await screen.findByText('IELTS 6.0 - Writing - Education')).toBeInTheDocument()
    expect(screen.queryByText('7.0')).not.toBeInTheDocument()
    expect(screen.queryByText(/Band 7\.0/i)).not.toBeInTheDocument()
    expect(screen.queryByText(/Band 6\.5/i)).not.toBeInTheDocument()
    expect(screen.getByText('1 từ vựng')).toBeInTheDocument()
    expect(screen.getByText('10 HV đã học xong')).toBeInTheDocument()
    expect(screen.getByText('1 từ đã học')).toBeInTheDocument()
    expect(screen.getByText('Không còn từ mới')).toBeInTheDocument()
    expect(screen.getByText('1 từ cần ôn')).toBeInTheDocument()
    expect(screen.getByText('Không có từ sai')).toBeInTheDocument()

    // Expand word card to see Definition & Word in context
    await user.click(screen.getByRole('button', { name: /Xem thêm/i }))
    expect(screen.getByText(/Word in context/i)).toBeInTheDocument()
    expect(screen.getByText('Arable land is declining.')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Thu gọn/i }))
    expect(screen.queryByText(/Word in context/i)).not.toBeInTheDocument()

    // Toggle hide definition
    await user.click(screen.getByRole('button', { name: /Ẩn định nghĩa/i }))
    expect(screen.getByText('Định nghĩa đang ẩn')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Hiện định nghĩa/i }))
    expect(screen.getByText('có thể canh tác được')).toBeInTheDocument()

    // Open large 2-panel card modal via Xem thẻ lớn
    await user.click(screen.getByRole('button', { name: /Xem thẻ lớn/i }))
    const largeModal = screen.getByRole('dialog', { name: /Xem thẻ lớn/i })
    expect(within(largeModal).getByText('1 / 1')).toBeInTheDocument()
    expect(within(largeModal).getByText(/Definition/i)).toBeInTheDocument()
    expect(within(largeModal).getByText(/Word in context/i)).toBeInTheDocument()

    await user.click(within(largeModal).getByRole('button', { name: /Đóng xem thẻ lớn/i }))
    expect(screen.queryByRole('dialog', { name: /Xem thẻ lớn/i })).not.toBeInTheDocument()

    // Switch to inline Flashcard tab and confirm SM-2 rating buttons are removed
    await user.click(screen.getByRole('button', { name: /^Flashcard$/i }))
    expect(screen.getByText('Thẻ 1 / 1')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Mặt trước thẻ ghi nhớ/i }))
    expect(screen.queryByRole('button', { name: /Chưa nhớ/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Khó/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^Nhớ$/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Rất dễ/i })).not.toBeInTheDocument()
  })

  it('FlashcardDeckCard renders in the ExerciseCard style without band numbers across states', () => {
    const baseDeck = sessionFixture.deck!
    const { rerender } = renderWithQuery(<FlashcardDeckCard deck={baseDeck} />)

    const cardLink = screen.getByRole('link', { name: /Urban Farming Vocabulary/i })
    expect(cardLink).toHaveAttribute('href', '/vocabulary/deck-1')
    expect(screen.getByLabelText('Chưa học')).toBeInTheDocument()
    expect(screen.getByText('Environment')).toBeInTheDocument()
    expect(screen.getByText('Flashcard')).toBeInTheDocument()
    expect(screen.getByText('Reading Foundations · Skimming')).toBeInTheDocument()
    expect(screen.getByText('1 từ vựng')).toBeInTheDocument()
    expect(screen.getByText('1 thẻ cần ôn')).toBeInTheDocument()
    expect(screen.queryByText(/Band 6\.5/i)).not.toBeInTheDocument()

    rerender(
      <QueryClientProvider
        client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
      >
        <MemoryRouter>
          <FlashcardDeckCard
            deck={{ ...baseDeck, cardCount: 4, learnedCards: 2, dueCards: 2, completed: false }}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    expect(screen.getByLabelText('Đang học')).toBeInTheDocument()
    expect(screen.getByText('Đang học 2/4 từ (50%)')).toBeInTheDocument()
    expect(screen.getByText('Vào học tiếp')).toBeInTheDocument()

    rerender(
      <QueryClientProvider
        client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
      >
        <MemoryRouter>
          <FlashcardDeckCard
            deck={{ ...baseDeck, cardCount: 5, learnedCards: 4, dueCards: 0, completed: true }}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    expect(screen.getByLabelText('Đã hoàn thành')).toBeInTheDocument()
    expect(screen.getByText('Đã thuộc 4/5 từ (80%)')).toBeInTheDocument()
    expect(screen.queryByText('Vào học tiếp')).not.toBeInTheDocument()
  })
})

