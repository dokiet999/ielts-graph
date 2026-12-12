import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router-dom'
import { api } from '@/lib/api'
import { personalizationFixture } from '@/mocks/fixtures/personalization'
import { PersonalizationPage } from './PersonalizationPage'

vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: {
    personalization: vi.fn(),
    setTargetBand: vi.fn(),
    practiceItems: vi.fn(),
    savePracticeItem: vi.fn(),
  },
}))

function renderPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <PersonalizationPage />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

/** An error row shows its explanation and practice once opened. */
async function openError(name: string) {
  const card = await screen.findByRole('listitem', { name })
  await userEvent.click(within(card).getByRole('button', { expanded: false }))
  return card
}

describe('PersonalizationPage', () => {
  beforeEach(() => {
    vi.mocked(api.personalization).mockResolvedValue(personalizationFixture({}))
    vi.mocked(api.setTargetBand).mockResolvedValue(personalizationFixture({ WRITING: 7 }))
    vi.mocked(api.practiceItems).mockResolvedValue([])
  })

  it('saves a practice resource to "My practice", then links to it', async () => {
    const user = userEvent.setup()
    const name = 'Bài tập kết hợp từ (collocation)'
    vi.mocked(api.savePracticeItem).mockImplementation(async (body) => ({
      id: 'p1',
      resourceId: body.resourceId,
      exerciseId: '60000000-0000-0000-0000-000000000008',
      skill: body.skill,
      mode: body.mode,
      kind: 'drill',
      nameVi: name,
      nameEn: null,
      errorType: null,
      subSkill: null,
      criterion: null,
      reasonVi: null,
      source: 'PERSONALIZATION',
      sourceRef: null,
      status: 'SUGGESTED',
      attemptCount: 0,
      lastSubmissionId: null,
      lastPercentage: null,
      createdAt: '2026-12-04T00:00:00.000Z',
      updatedAt: '2026-12-04T00:00:00.000Z',
      completedAt: null,
    }))
    renderPage()

    const card = await openError('Kết hợp từ không tự nhiên')
    await user.click(
      within(card).getByRole('button', { name: `Lưu vào Bài luyện của tôi: ${name}` }),
    )

    expect(vi.mocked(api.savePracticeItem).mock.calls[0][0]).toMatchObject({
      skill: 'SKILL_W',
      mode: 'REPAIR',
      errorType: 'ERR_COLLOCATION',
    })
    expect(
      await within(card).findByRole('link', { name: `Đã lưu vào Bài luyện của tôi: ${name}` }),
    ).toHaveAttribute('href', '/practice')
  })

  it('lists the active errors as rows, with the path and practice links on demand', async () => {
    renderPage()

    const card = await screen.findByRole('listitem', { name: 'Kết hợp từ không tự nhiên' })
    expect(within(card).getByText('Đang yếu')).toBeInTheDocument()
    expect(within(card).queryByLabelText('Đường đi trong Knowledge Graph')).not.toBeInTheDocument()

    await openError('Kết hợp từ không tự nhiên')
    const path = within(card).getByLabelText('Đường đi trong Knowledge Graph')
    expect(path).toHaveTextContent('Kết hợp từ không tự nhiên')
    expect(path).toHaveTextContent('Lexical Resource')
    expect(
      within(card).getByRole('link', { name: 'Luyện ngay: Bài tập kết hợp từ (collocation)' }),
    ).toHaveAttribute('href', '/run/60000000-0000-0000-0000-000000000008')

    // A weak prerequisite is suggested first
    const sentence = await openError('Lỗi cấu trúc câu phức')
    expect(sentence).toHaveTextContent('Nên củng cố Thì động từ trước')

    // Resolved errors are in their own section
    expect(screen.getByRole('heading', { name: /Đã khắc phục/ })).toBeInTheDocument()
  })

  it('diagnoses the latest attempt against the target, the analysis on demand', async () => {
    vi.mocked(api.personalization).mockResolvedValue(personalizationFixture({ WRITING: 7 }))
    renderPage()

    const section = (
      await screen.findByRole('heading', { name: /Bài gần nhất: vì sao chưa đạt band mục tiêu/ })
    ).closest('section')!
    expect(within(section).getByText(/mục tiêu của bạn là 7.0/)).toBeInTheDocument()
    expect(within(section).getByText('Grammatical Range & Accuracy: 6 → 7')).toBeInTheDocument()
    expect(within(section).getByRole('link', { name: /Xem bài làm/ })).toHaveAttribute(
      'href',
      '/submissions/91000000-0000-0000-0000-000000000008',
    )
    expect(within(section).queryByLabelText('Tiêu chí đang kéo band xuống')).not.toBeInTheDocument()

    await userEvent.click(within(section).getByRole('button', { name: 'Xem phân tích' }))
    expect(within(section).getByLabelText('Tiêu chí đang kéo band xuống')).toBeInTheDocument()
    // The headline is not repeated in the analysis
    expect(within(section).getAllByText(/mục tiêu của bạn là 7.0/)).toHaveLength(1)
  })

  it('asks for a target band, then marks the criteria below it', async () => {
    renderPage()
    expect(await screen.findByText(/Chọn band mục tiêu/)).toBeInTheDocument()
    // The target is chosen in the targets table only
    expect(screen.queryByLabelText('Band mục tiêu')).not.toBeInTheDocument()

    await userEvent.selectOptions(screen.getByLabelText('Mục tiêu Writing'), '7')

    expect(api.setTargetBand).toHaveBeenCalledWith('WRITING', 7)
    const criteria = (await screen.findByRole('heading', { name: /Theo tiêu chí/ })).closest(
      'section',
    )!
    expect((await within(criteria).findAllByText('Mục tiêu 7.0')).length).toBeGreaterThan(0)
  })

  it('keeps the target select in the skill card when the targets table is missing', async () => {
    vi.mocked(api.personalization).mockResolvedValue({
      ...personalizationFixture({}),
      targets: null,
    })
    renderPage()

    await userEvent.selectOptions(await screen.findByLabelText('Band mục tiêu'), '7')
    expect(api.setTargetBand).toHaveBeenCalledWith('WRITING', 7)
  })

  it('switches to Speaking, where a habit error gets a strategy instead of a drill', async () => {
    renderPage()
    await screen.findByRole('listitem', { name: 'Kết hợp từ không tự nhiên' })

    await userEvent.click(screen.getByRole('tab', { name: 'Speaking' }))

    const card = await openError('Ngập ngừng kéo dài')
    expect(card).toHaveTextContent('Mẹo tránh ngập ngừng lâu')
    expect(within(card).getByText('Mẹo làm bài')).toBeInTheDocument()
  })

  it('says so when an error has no practice resource', async () => {
    const data = personalizationFixture({})
    data.skills[1].weaknesses[0].resources = []
    vi.mocked(api.personalization).mockResolvedValue(data)
    renderPage()
    await screen.findByRole('listitem', { name: 'Kết hợp từ không tự nhiên' })

    await userEvent.click(screen.getByRole('tab', { name: 'Speaking' }))

    expect(await openError('Ngập ngừng kéo dài')).toHaveTextContent(
      'Chưa có bài luyện cho lỗi này',
    )
  })

  it('shows the three recommendation modes, each with its reason from the graph', async () => {
    renderPage()
    const repair = await screen.findByRole('list', { name: 'Sửa lỗi' })

    // Repair: the drill did not help, so the lesson comes first, with a note
    const lesson = within(repair).getByRole('listitem', {
      name: 'Bài giải thích: Kết hợp từ tự nhiên',
    })
    expect(within(lesson).getByText('Bài giải thích')).toBeInTheDocument()
    expect(lesson).toHaveTextContent('Bạn đã làm bài luyện')
    expect(within(lesson).getByRole('link', { name: /Luyện ngay/ })).toHaveAttribute(
      'href',
      '/run/a203a373-4799-5b72-b517-fa54e4248fe8',
    )
    expect(lesson).not.toHaveTextContent('xem bài giải thích trước')
    await userEvent.click(within(lesson).getByRole('button', { name: 'Chi tiết' }))
    expect(lesson).toHaveTextContent('xem bài giải thích trước')

    // Band-up: what band 7 needs, with the path Criterion -> Band 7 -> SubSkill
    await userEvent.click(screen.getByRole('tab', { name: 'Nâng band (2)' }))
    const stretch = within(screen.getByRole('list', { name: 'Nâng band' })).getByRole('listitem', {
      name: 'Nâng band: từ vựng chính xác hơn',
    })
    expect(stretch).toHaveTextContent('Band 7 cần')
    await userEvent.click(within(stretch).getByRole('button', { name: 'Chi tiết' }))
    expect(within(stretch).getByLabelText('Đường đi trong Knowledge Graph')).toHaveTextContent(
      'Band 7',
    )
    expect(stretch).toHaveTextContent('Band 6–8')

    // Topic
    await userEvent.click(screen.getByRole('tab', { name: 'Theo chủ đề (1)' }))
    expect(screen.getByRole('listitem', { name: 'Từ vựng chủ đề Môi trường' })).toHaveTextContent(
      'chủ đề Môi trường',
    )
  })

  it('explains an empty mode', async () => {
    renderPage()
    await screen.findByRole('list', { name: 'Sửa lỗi' })
    await userEvent.click(screen.getByRole('tab', { name: 'Speaking' }))

    await userEvent.click(screen.getByRole('tab', { name: 'Theo chủ đề (0)' }))

    expect(screen.getByText(/Chưa thấy chủ đề nào yếu hơn hẳn các chủ đề khác/)).toBeInTheDocument()
  })
})
