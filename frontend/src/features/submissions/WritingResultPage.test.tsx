import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router-dom'
import { api } from '@/lib/api'
import type { SubmissionDetail, WritingFeedback } from '@/lib/types'
import { exercises } from '@/mocks/fixtures/courses'
import { useWritingResultsStore } from '@/stores/writingResults'
import { WritingResultPage } from './WritingResultPage'

const essay = 'I think that a technology is useful.\nMoreover, it is fast and cheap.'

const feedback: WritingFeedback = {
  taskType: 'QT_W2_DISCUSSION',
  overallBand: 6.5,
  outOfCalibrationRange: false,
  summary: 'Bài viết có bố cục rõ ràng.',
  improvements: ['Thêm ví dụ cụ thể.'],
  criteria: [
    {
      id: 'CRIT_W_TR',
      band: 7,
      comment: 'Trả lời đủ các phần của đề.',
      evidence: [{ quote: 'a technology', errorType: 'ERR_ARTICLE', suggestion: 'Bỏ mạo từ a.' }],
    },
    { id: 'CRIT_W_CC', band: 6, comment: 'Có chia đoạn.', evidence: [] },
    { id: 'CRIT_W_LR', band: 5, comment: 'Vốn từ vừa đủ.', evidence: [] },
    { id: 'CRIT_W_GRA', band: 6, comment: 'Còn lỗi mạo từ.', evidence: [] },
  ],
}

const sub: SubmissionDetail = {
  id: 'sub-1',
  exerciseId: 'ex-i-writing-01',
  exerciseTitle: 'IELTS Writing Task 2 - Technology and Education',
  skillType: 'WRITING',
  exerciseType: 'PRACTICE',
  courseId: 'c-intensive',
  sectionId: 's-i3',
  attemptNumber: 2,
  status: 'GRADED',
  score: 6.5,
  maxScore: 9,
  correctCount: 0,
  questionCount: 1,
  timeSpent: 900,
  submittedAt: '2026-10-16T10:00:00',
  answers: {},
  results: [],
  exercise: exercises.find((e) => e.id === 'ex-i-writing-01')!,
  essayText: essay,
  writingFeedback: feedback,
}

// The recommendations and diagnosis panels have their own tests.
vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: {
    kgRecommendations: vi.fn(() => new Promise(() => {})),
    diagnosis: vi.fn(() => new Promise(() => {})),
    sectionExercises: vi.fn(() => Promise.resolve([])),
    retrySubmissionGrading: vi.fn(),
  },
}))

const renderPage = (value: SubmissionDetail) =>
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <WritingResultPage sub={value} />
      </MemoryRouter>
    </QueryClientProvider>,
  )

beforeEach(() => useWritingResultsStore.setState({ results: {} }))

describe('WritingResultPage', () => {
  it('shows the overall band and the summary', () => {
    renderPage(sub)
    expect(screen.getByLabelText('Band tổng 6.5')).toBeInTheDocument()
    expect(screen.getByText('Bài viết có bố cục rõ ràng.')).toBeInTheDocument()
    expect(screen.getByText(/Lần 2 · Nộp/)).toBeInTheDocument()
  })

  it('shows the four criterion bands next to the overall band', () => {
    renderPage(sub)
    const row = screen.getByRole('list', { name: 'Band theo tiêu chí' })
    expect(
      within(row)
        .getAllByRole('listitem')
        .map((li) => li.getAttribute('aria-label')),
    ).toEqual([
      'Task Response: band 7.0',
      'Coherence & Cohesion: band 6.0',
      'Lexical Resource: band 5.0',
      'Grammatical Range & Accuracy: band 6.0',
    ])
  })

  it('shows the practice-only disclaimer on the result (FR-3.03)', () => {
    renderPage(sub)
    expect(screen.getByRole('note')).toHaveTextContent('không phải điểm thi chính thức')
  })

  it('shows a card per criterion with band and comment, the evidence on demand', async () => {
    renderPage(sub)
    const cards = screen.getAllByRole('article')
    expect(cards.map((c) => c.getAttribute('aria-label'))).toEqual([
      'Task Response',
      'Coherence & Cohesion',
      'Lexical Resource',
      'Grammatical Range & Accuracy',
    ])
    const tr = within(cards[0])
    expect(tr.getByText('Band 7.0')).toBeInTheDocument()
    expect(tr.getByText('Trả lời đủ các phần của đề.')).toBeInTheDocument()
    expect(tr.queryByText('“a technology”')).not.toBeInTheDocument()
    expect(within(cards[1]).queryByRole('button')).not.toBeInTheDocument()

    await userEvent.click(tr.getByRole('button', { name: 'Xem 1 lỗi' }))
    expect(tr.getByText('Mạo từ')).toBeInTheDocument()
    expect(tr.getByText('“a technology”')).toBeInTheDocument()
    expect(tr.getByText('Bỏ mạo từ a.')).toBeInTheDocument()
    expect(tr.queryByText('ERR_ARTICLE')).not.toBeInTheDocument()
  })

  it('highlights the quotes inside the essay, and shows the fix of a clicked one', async () => {
    renderPage(sub)
    const mark = screen.getByTitle('Mạo từ')
    expect(mark.tagName).toBe('MARK')
    expect(mark).toHaveTextContent('a technology')
    expect(screen.queryByRole('status')).not.toBeInTheDocument()

    await userEvent.click(mark)
    expect(screen.getByRole('status')).toHaveTextContent('Bỏ mạo từ a.')
    await userEvent.click(mark)
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
  })

  it('lists what to improve, the first three then the rest on demand', async () => {
    renderPage(sub)
    expect(screen.getByText('Thêm ví dụ cụ thể.')).toBeInTheDocument()

    const items = ['Ý 1.', 'Ý 2.', 'Ý 3.', 'Ý 4.', 'Ý 5.']
    renderPage({ ...sub, id: 'sub-2', writingFeedback: { ...feedback, improvements: items } })
    expect(screen.queryByText('Ý 4.')).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Xem thêm 2 ý' }))
    expect(screen.getByText('Ý 5.')).toBeInTheDocument()
  })

  it('shows the upgrades, apart from the errors, only when there are some', () => {
    renderPage(sub)
    expect(screen.queryByRole('region', { name: 'Gợi ý nâng cấp' })).not.toBeInTheDocument()

    const upgrades = [
      {
        quote: 'a lot of time',
        better: 'a substantial amount of time',
        suggestion: 'Trang trọng hơn.',
      },
    ]
    renderPage({ ...sub, id: 'sub-3', writingFeedback: { ...feedback, upgrades } })
    const region = screen.getByRole('region', { name: 'Gợi ý nâng cấp' })
    expect(within(region).getByText('a lot of time')).toBeInTheDocument()
    expect(within(region).getByText('a substantial amount of time')).toBeInTheDocument()
    expect(within(region).getByText('Trang trọng hơn.')).toBeInTheDocument()
  })

  it('warns when the band is outside the calibrated range', () => {
    renderPage({ ...sub, writingFeedback: { ...feedback, outOfCalibrationRange: true } })
    expect(screen.getByText(/ngoài vùng 4–8/)).toBeInTheDocument()
  })

  it('uses the feedback kept after grading when the backend did not return it', () => {
    useWritingResultsStore.getState().save('sub-1', feedback)
    renderPage({ ...sub, writingFeedback: null })
    expect(screen.getAllByRole('article')).toHaveLength(4)
  })

  it('still shows the band and the essay when no feedback is available', () => {
    renderPage({ ...sub, writingFeedback: null })
    expect(screen.getByLabelText('Band tổng 6.5')).toBeInTheDocument()
    expect(screen.queryAllByRole('article')).toHaveLength(0)
    expect(screen.getByText(/chỉ xem được ngay sau khi chấm bài/)).toBeInTheDocument()
    expect(screen.getByText(/I think that a technology is useful/)).toBeInTheDocument()
    expect(screen.getByRole('note')).toBeInTheDocument()
  })

  it('shows async waiting card and hides band score while PENDING', () => {
    renderPage({ ...sub, status: 'PENDING', score: 0, writingFeedback: null })
    expect(screen.getByRole('status')).toHaveTextContent('AI đang chấm bài của bạn...')
    expect(screen.queryByLabelText(/Band tổng/)).not.toBeInTheDocument()
  })

  it('shows quota exhaustion guidance and lets the learner retry grading when FAILED', async () => {
    vi.mocked(api.retrySubmissionGrading).mockResolvedValueOnce({
      ...sub,
      status: 'PENDING',
      score: 0,
      writingFeedback: null,
    })
    renderPage({
      ...sub,
      status: 'FAILED',
      score: 0,
      writingFeedback: null,
      gradingErrorCode: 'LLM_QUOTA_EXHAUSTED',
    })
    const alert = screen.getByRole('alert')
    expect(alert).toHaveTextContent('hết hạn mức (API key quota)')
    await userEvent.click(within(alert).getByRole('button', { name: 'Chấm lại bài này' }))
    expect(api.retrySubmissionGrading).toHaveBeenCalledWith('sub-1')
  })
})
