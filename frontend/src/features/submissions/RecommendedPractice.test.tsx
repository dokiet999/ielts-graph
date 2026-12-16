import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router-dom'
import { AxiosError } from 'axios'
import { api } from '@/lib/api'
import type { KgRecommendations } from '@/lib/types'
import { RecommendedPractice } from './RecommendedPractice'

vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: { kgRecommendations: vi.fn() },
}))

const response: KgRecommendations = {
  skill: 'SKILL_W',
  bandRequested: 6,
  bandApplied: 6,
  recommendations: [
    {
      resourceId: 'RES_W_ARTICLE_01',
      nameVi: 'Bài tập mạo từ cơ bản',
      nameEn: 'Basic articles exercise',
      type: 'exercise',
      sqlRef: 'exercises:60000000-0000-0000-0000-000000000001',
      bandMatch: 'nearest',
      path: {
        errorType: { id: 'ERR_ARTICLE', nameVi: 'Lỗi mạo từ', nameEn: 'Article error' },
        subSkill: { id: 'SUB_ARTICLE', nameVi: 'Mạo từ', nameEn: 'Articles' },
        criterion: {
          id: 'CRIT_W_GRA',
          nameVi: 'Phạm vi và độ chính xác ngữ pháp',
          nameEn: 'Grammatical Range & Accuracy',
        },
      },
    },
  ],
  unmatchedErrors: ['ERR_SENT_STRUCTURE'],
}

const criteria = [
  {
    evidence: [
      { errorType: 'ERR_ARTICLE' },
      { errorType: 'ERR_SENT_STRUCTURE' },
      { errorType: 'ERR_ARTICLE' },
    ],
  },
]

function renderPanel(props: Partial<Parameters<typeof RecommendedPractice>[0]> = {}) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <RecommendedPractice skill="SKILL_W" criteria={criteria} overallBand={6.5} {...props} />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

beforeEach(() => vi.mocked(api.kgRecommendations).mockReset())

describe('RecommendedPractice', () => {
  it('KG v1: puts the lesson first with a note when the drill did not help', async () => {
    const drill = response.recommendations[0]
    vi.mocked(api.kgRecommendations).mockResolvedValue({
      ...response,
      recommendations: [
        {
          ...drill,
          resourceId: 'RES_LESSON_ARTICLE_01',
          nameVi: 'Bài giải thích: Mạo từ a / an / the',
          kind: 'lesson',
          trigger: 'LOOP_GUARD',
          practicedCount: 0,
        },
        { ...drill, kind: 'drill', trigger: 'LOOP_GUARD', practicedCount: 2 },
      ],
    })
    renderPanel()

    const lesson = await screen.findByRole('listitem', {
      name: 'Bài giải thích: Mạo từ a / an / the',
    })
    expect(within(lesson).getByText('Bài giải thích')).toBeInTheDocument()
    expect(lesson).toHaveTextContent('xem bài giải thích trước')
    const drillCard = screen.getByRole('listitem', { name: 'Bài tập mạo từ cơ bản' })
    expect(drillCard).toHaveTextContent('Đã làm 2 lần')
    expect(drillCard).not.toHaveTextContent('xem bài giải thích trước')
  })

  it('asks the KG for the distinct errors and the integer band', async () => {
    vi.mocked(api.kgRecommendations).mockResolvedValue(response)
    renderPanel()
    await screen.findByText('Bài tập mạo từ cơ bản')
    expect(api.kgRecommendations).toHaveBeenCalledWith({
      skill: 'SKILL_W',
      errors: ['ERR_ARTICLE', 'ERR_SENT_STRUCTURE'],
      band: 6,
    })
  })

  it('shows each exercise under its error, why it fits, and a link to the runner', async () => {
    vi.mocked(api.kgRecommendations).mockResolvedValue(response)
    renderPanel()
    const list = await screen.findByRole('list', { name: 'Bài luyện cho lỗi Mạo từ' })
    const card = within(list).getByRole('listitem', { name: 'Bài tập mạo từ cơ bản' })
    expect(card).toHaveTextContent('Luyện kỹ năng Mạo từ · tiêu chí Grammatical Range & Accuracy')
    expect(card).toHaveTextContent('Gần band của bạn')
    expect(within(card).getByRole('link', { name: /Luyện ngay/ })).toHaveAttribute(
      'href',
      '/run/60000000-0000-0000-0000-000000000001',
    )
    expect(screen.getByText('Chưa có bài luyện cho: Cấu trúc câu.')).toBeInTheDocument()
  })

  it('keeps the page usable when the KG is down, and can try again', async () => {
    vi.mocked(api.kgRecommendations).mockRejectedValueOnce(
      new AxiosError('down', 'ERR_BAD_RESPONSE', undefined, undefined, {
        status: 503,
        data: { code: 'KG_UNAVAILABLE' },
      } as never),
    )
    renderPanel()
    const status = await screen.findByRole('status')
    expect(status).toHaveTextContent('tạm thời không khả dụng')

    vi.mocked(api.kgRecommendations).mockResolvedValue(response)
    await userEvent.click(within(status).getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByText('Bài tập mạo từ cơ bản')).toBeInTheDocument()
  })

  it('lists the errors when no exercise matches any of them', async () => {
    vi.mocked(api.kgRecommendations).mockResolvedValue({
      ...response,
      recommendations: [],
      unmatchedErrors: ['ERR_ARTICLE', 'ERR_SENT_STRUCTURE'],
    })
    renderPanel()
    expect(
      await screen.findByText('Hiện chưa có bài luyện cho các lỗi: Mạo từ, Cấu trúc câu.'),
    ).toBeInTheDocument()
  })

  it('does not call the KG without errors or without the structured feedback', () => {
    renderPanel({ criteria: [{ evidence: [] }] })
    expect(screen.getByText(/AI không ghi nhận lỗi cụ thể/)).toBeInTheDocument()
    renderPanel({ criteria: null })
    expect(screen.getByText(/không còn danh sách lỗi/)).toBeInTheDocument()
    expect(api.kgRecommendations).not.toHaveBeenCalled()
  })

  it('compact: lists the first exercises once each, the full list per error on demand', async () => {
    const drill = response.recommendations[0]
    const more = (n: number, error: string) => ({
      ...drill,
      resourceId: `RES_${n}`,
      nameVi: `Bài ${n}`,
      sqlRef: null,
      path: { ...drill.path, errorType: { id: error, nameVi: null, nameEn: null } },
    })
    vi.mocked(api.kgRecommendations).mockResolvedValue({
      ...response,
      // The article drill also fixes the sentence-structure error: listed once
      recommendations: [
        drill,
        { ...drill, path: { ...drill.path, errorType: { id: 'ERR_SENT_STRUCTURE', nameVi: null, nameEn: null } } },
        more(2, 'ERR_SENT_STRUCTURE'),
        more(3, 'ERR_SENT_STRUCTURE'),
        more(4, 'ERR_SENT_STRUCTURE'),
      ],
      unmatchedErrors: [],
    })
    renderPanel({ compact: true })

    const list = await screen.findByRole('list', { name: 'Bài luyện nên làm trước' })
    const rows = within(list).getAllByRole('listitem')
    expect(rows.map((r) => r.getAttribute('aria-label'))).toEqual([
      'Bài tập mạo từ cơ bản',
      'Bài 2',
      'Bài 3',
    ])
    expect(rows[0]).toHaveTextContent('Cho lỗi: Mạo từ')
    expect(within(rows[0]).getByRole('link', { name: /Luyện ngay/ })).toHaveAttribute(
      'href',
      '/run/60000000-0000-0000-0000-000000000001',
    )
    expect(screen.getByRole('region', { name: 'Bài luyện gợi ý' })).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /Xem tất cả bài luyện theo lỗi \(4\)/ }))
    expect(screen.getByRole('list', { name: 'Bài luyện cho lỗi Cấu trúc câu' })).toBeInTheDocument()
  })

  it('uses the Speaking error names for Speaking', async () => {
    vi.mocked(api.kgRecommendations).mockResolvedValue({
      ...response,
      skill: 'SKILL_S',
      recommendations: [],
      unmatchedErrors: ['ERR_LONG_PAUSE'],
    })
    renderPanel({ skill: 'SKILL_S', criteria: [{ evidence: [{ errorType: 'ERR_LONG_PAUSE' }] }] })
    expect(
      await screen.findByText('Hiện chưa có bài luyện cho các lỗi: Ngập ngừng / ngừng lâu.'),
    ).toBeInTheDocument()
  })
})
