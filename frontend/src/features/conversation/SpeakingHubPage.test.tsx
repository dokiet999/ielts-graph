import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { api } from '@/lib/api'
import type { ConversationSessionDetail, ScenarioSummary } from '@/lib/types'
import { SpeakingHubPage } from './SpeakingHubPage'
import { ConversationResultPage } from './ConversationResultPage'

vi.mock('@/lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/lib/api')>()
  return {
    ...actual,
    api: {
      ...actual.api,
      scenarios: vi.fn(),
      conversationHistory: vi.fn(),
      conversationDetail: vi.fn(),
      quickSaveFlashcard: vi.fn(),
    },
  }
})

function renderWithQuery(ui: React.ReactElement, route = '/speaking') {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[route]}>{ui}</MemoryRouter>
    </QueryClientProvider>,
  )
}

const scenarioFixture: ScenarioSummary[] = [
  {
    id: 'sc-1',
    title: 'Hotel Check-in & Room Request',
    topic: 'Travel & Accommodation',
    difficultyLevel: 'ELEMENTARY',
    targetBand: 5.5,
    context: 'Check in at a hotel in London.',
    aiPersona: 'Hotel Receptionist',
    userRole: 'Guest',
    defaultAccent: 'UK',
    defaultGender: 'FEMALE',
    targetSubskills: ['SUB_SOUND', 'SUB_FLUENCY'],
    recommended: false,
    matchedWeakSubskills: [],
    taskCount: 3,
  },
]

const sessionFixture: ConversationSessionDetail = {
  id: 'sess-1',
  mode: 'SCENARIO',
  scenarioId: 'sc-1',
  scenarioTitle: 'Hotel Check-in & Room Request',
  topic: 'Travel & Accommodation',
  difficultyLevel: 'ELEMENTARY',
  voiceAccent: 'UK',
  voiceGender: 'FEMALE',
  status: 'COMPLETED',
  completedTaskIds: ['t-1'],
  injectedFlashcards: [],
  matchedFlashcardIds: [],
  overallBand: null,
  acousticSummary: null,
  structuredFeedback: {
    turnCount: 2,
    totalWords: 32,
    vocabularySuggestions: [
      {
        term: 'complimentary',
        definitionVi: 'miễn phí đi kèm',
        exampleSentence: 'Is breakfast complimentary?',
      },
    ],
    summaryVi: 'Hoàn thành phiên hội thoại gồm 2 lượt nói (32 từ).',
  },
  startedAt: '2026-12-01T00:00:00',
  tasks: [],
  turns: [
    {
      id: 'turn-1',
      turnIndex: 1,
      speaker: 'USER',
      transcript: 'I have a reservation.',
    },
  ],
}

describe('SpeakingHubPage & ConversationResultPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(api.scenarios).mockResolvedValue(scenarioFixture)
    vi.mocked(api.conversationHistory).mockResolvedValue([sessionFixture])
    vi.mocked(api.conversationDetail).mockResolvedValue(sessionFixture)
    vi.mocked(api.quickSaveFlashcard).mockResolvedValue({
      id: 'fc-1',
      deckId: 'd-1',
      term: 'complimentary',
      definitionVi: 'miễn phí đi kèm',
      collocations: [],
      synonyms: [],
      ordering: 1,
      masteryStatus: 'NEW',
      easeFactor: 2.5,
      intervalDays: 0,
      repetitions: 0,
      lapses: 0,
    })
  })

  it('renders scenarios without Knowledge Graph recommendation banner and allows switching to Free Talk tab', async () => {
    const user = userEvent.setup()
    renderWithQuery(<SpeakingHubPage />)

    expect(await screen.findByText('Hotel Check-in & Room Request')).toBeInTheDocument()
    expect(screen.queryByText(/Knowledge Graph/i)).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Nói chuyện tự do \(F3\)/ }))
    expect(screen.getByRole('button', { name: /Bắt đầu Free Talk/ })).toBeInTheDocument()
  })

  it('renders non-scored conversation summary without Knowledge Graph and quick-saves vocabulary', async () => {
    const user = userEvent.setup()
    renderWithQuery(
      <Routes>
        <Route path="/speaking/sessions/:sessionId" element={<ConversationResultPage />} />
      </Routes>,
      '/speaking/sessions/sess-1',
    )

    expect(await screen.findByText('Tổng quan phiên hội thoại')).toBeInTheDocument()
    expect(screen.queryByText(/Overall Band/i)).not.toBeInTheDocument()
    expect(screen.queryByText(/Knowledge Graph/i)).not.toBeInTheDocument()
    expect(screen.getByText('32')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Lưu thẻ/ }))
    expect(api.quickSaveFlashcard).toHaveBeenCalledWith({
      term: 'complimentary',
      definitionVi: 'miễn phí đi kèm',
      exampleSentence: 'Is breakfast complimentary?',
    })
    expect(await screen.findByText('Đã lưu')).toBeInTheDocument()
  })
})
