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

    const card = await screen.findByRole('listitem', { name: 'Kết hợp từ không tự nhiên' })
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

  it('lists the active errors first with their Knowledge Graph path and practice links', async () => {
    renderPage()

    const card = await screen.findByRole('listitem', { name: 'Kết hợp từ không tự nhiên' })
    expect(within(card).getByText('Đang yếu')).toBeInTheDocument()
    const path = within(card).getByLabelText('Đường đi trong Knowledge Graph')
    expect(path).toHaveTextContent('Kết hợp từ không tự nhiên')
    expect(path).toHaveTextContent('Lexical Resource')
    expect(
      within(card).getByRole('link', { name: 'Luyện ngay: Bài tập kết hợp từ (collocation)' }),
    ).toHaveAttribute('href', '/run/60000000-0000-0000-0000-000000000008')

    // A weak prerequisite is suggested first
    const sentence = screen.getByRole('listitem', { name: 'Lỗi cấu trúc câu phức' })
    expect(sentence).toHaveTextContent('Nên củng cố Thì động từ trước')

    // Resolved errors are in their own section
    expect(screen.getByRole('heading', { name: /Đã khắc phục/ })).toBeInTheDocument()
  })

  it('diagnoses the latest attempt against the target, with a link to it', async () => {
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
  })

  it('asks for a target band, then shows the criteria below it', async () => {
    renderPage()
    expect(await screen.findByText(/Chọn band mục tiêu/)).toBeInTheDocument()

    await userEvent.selectOptions(screen.getByLabelText('Band mục tiêu'), '7')

    expect(api.setTargetBand).toHaveBeenCalledWith('WRITING', 7)
    expect(
      await screen.findByRole('heading', { name: /Tiêu chí chưa đạt mục tiêu/ }),
    ).toBeInTheDocument()
    expect(screen.getAllByText(/mục tiêu 7.0/).length).toBeGreaterThan(0)
  })

  it('switches to Speaking, where a habit error gets a strategy instead of a drill', async () => {
    renderPage()
    await screen.findByRole('listitem', { name: 'Kết hợp từ không tự nhiên' })

    await userEvent.click(screen.getByRole('tab', { name: 'Speaking' }))

    const card = screen.getByRole('listitem', { name: 'Ngập ngừng kéo dài' })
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

    expect(screen.getByRole('listitem', { name: 'Ngập ngừng kéo dài' })).toHaveTextContent(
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
    expect(lesson).toHaveTextContent('Vì sao: Bạn đã làm bài luyện')
    expect(lesson).toHaveTextContent('xem bài giải thích trước')
    expect(within(lesson).getByRole('link', { name: /Luyện ngay/ })).toHaveAttribute(
      'href',
      '/run/a203a373-4799-5b72-b517-fa54e4248fe8',
    )

    // Band-up: what band 7 needs, with the path Criterion -> Band 7 -> SubSkill
    await userEvent.click(screen.getByRole('tab', { name: 'Nâng band (2)' }))
    const stretch = within(screen.getByRole('list', { name: 'Nâng band' })).getByRole('listitem', {
      name: 'Nâng band: từ vựng chính xác hơn',
    })
    expect(stretch).toHaveTextContent('Band 7 cần')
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
