import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router-dom'
import { api } from '@/lib/api'
import type { PracticeItem, PracticeLibraryItem } from '@/lib/types'
import { PracticePage } from './PracticePage'

vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: { practiceItems: vi.fn(), setPracticeItemStatus: vi.fn(), practiceLibrary: vi.fn() },
}))

const article = { id: 'ERR_ARTICLE', nameVi: 'Lỗi mạo từ', nameEn: 'Article' }

const base: PracticeItem = {
  id: 'drill',
  resourceId: 'RES_W_ARTICLE_01',
  exerciseId: '60000000-0000-0000-0000-000000000001',
  skill: 'SKILL_W',
  mode: 'REPAIR',
  kind: 'drill',
  nameVi: 'Bài tập mạo từ cơ bản',
  nameEn: null,
  errorType: article,
  subSkill: { id: 'SUB_ARTICLE', nameVi: 'Dùng mạo từ', nameEn: null },
  criterion: { id: 'CRIT_W_GRA', nameVi: null, nameEn: 'Grammatical Range & Accuracy' },
  reasonVi: null,
  source: 'SUBMISSION',
  sourceRef: 'sub-1',
  status: 'SUGGESTED',
  attemptCount: 0,
  lastSubmissionId: null,
  lastPercentage: null,
  createdAt: '2026-12-01T10:00:00.000Z',
  updatedAt: '2026-12-01T10:00:00.000Z',
  completedAt: null,
}

const items: PracticeItem[] = [
  base,
  {
    ...base,
    id: 'lesson',
    resourceId: 'RES_LESSON_ARTICLE_01',
    exerciseId: '87efc488-04e4-5ca0-a6ca-7da19ef1560b',
    kind: 'lesson',
    nameVi: 'Bài giải thích: Mạo từ a / an / the',
    createdAt: '2026-12-01T10:00:01.000Z',
  },
  {
    ...base,
    id: 'done',
    resourceId: 'RES_B4_NOUNS_01',
    exerciseId: 'e07c4332-4e39-5644-998f-9c935d1802fa',
    nameVi: 'Nền tảng: danh từ số nhiều và a/an',
    status: 'DONE',
    attemptCount: 2,
    lastSubmissionId: 'sub-9',
    lastPercentage: 75,
  },
  {
    ...base,
    id: 'band',
    resourceId: 'RES_STRETCH_W_CC_01',
    exerciseId: 'ex-band',
    mode: 'BAND_UP',
    kind: 'stretch',
    nameVi: 'Nâng band Coherence',
    errorType: null,
    subSkill: null,
    criterion: null,
    reasonVi: 'Band 7 Coherence cần dùng từ nối đa dạng.',
    source: 'PERSONALIZATION',
    sourceRef: null,
  },
]

function renderPage(path = '/practice') {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <PracticePage />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('PracticePage', () => {
  beforeEach(() => {
    vi.mocked(api.practiceItems).mockResolvedValue(items)
  })

  it('groups the exercises to do by error, then band-up, with links to practise', async () => {
    renderPage()

    expect(await screen.findByRole('tab', { name: 'Cần làm (3)' })).toHaveAttribute(
      'aria-selected',
      'true',
    )
    const repair = screen.getByRole('region', { name: 'Lỗi: Lỗi mạo từ' })
    const names = within(repair)
      .getAllByRole('listitem')
      .map((li) => li.getAttribute('aria-label'))
    expect(names).toEqual(['Bài tập mạo từ cơ bản', 'Bài giải thích: Mạo từ a / an / the'])
    expect(
      within(repair).getByRole('link', { name: 'Luyện ngay: Bài tập mạo từ cơ bản' }),
    ).toHaveAttribute('href', '/run/60000000-0000-0000-0000-000000000001')
    expect(within(repair).getAllByText(/Luyện kỹ năng Dùng mạo từ/)).toHaveLength(2)
    expect(within(repair).getAllByRole('link', { name: /Từ bài nộp/ })[0]).toHaveAttribute(
      'href',
      '/submissions/sub-1',
    )

    const bandUp = screen.getByRole('region', { name: 'Nâng band' })
    expect(bandUp).toHaveTextContent('Band 7 Coherence cần dùng từ nối đa dạng.')
    expect(bandUp).toHaveTextContent('Từ trang Cá nhân hóa')
  })

  it('shows the done exercises with their last score', async () => {
    const user = userEvent.setup()
    renderPage()

    await user.click(await screen.findByRole('tab', { name: 'Đã làm (1)' }))

    const card = screen.getByRole('listitem', { name: 'Nền tảng: danh từ số nhiều và a/an' })
    expect(card).toHaveTextContent('Đã làm 2 lần')
    expect(within(card).getByRole('link', { name: '75%' })).toHaveAttribute(
      'href',
      '/submissions/sub-9',
    )
    expect(within(card).getByRole('link', { name: /Luyện ngay/ })).toHaveTextContent('Làm lại')
  })

  it('hides an exercise', async () => {
    const user = userEvent.setup()
    vi.mocked(api.setPracticeItemStatus).mockResolvedValue({ ...base, status: 'DISMISSED' })
    renderPage()

    await user.click(await screen.findByRole('button', { name: 'Bỏ qua: Bài tập mạo từ cơ bản' }))

    expect(api.setPracticeItemStatus).toHaveBeenCalledWith('drill', 'DISMISSED')
    expect(await screen.findByRole('tab', { name: 'Cần làm (2)' })).toBeInTheDocument()
    await user.click(screen.getByRole('tab', { name: 'Đã bỏ qua (1)' }))
    expect(
      screen.getByRole('button', { name: 'Khôi phục: Bài tập mạo từ cơ bản' }),
    ).toBeInTheDocument()
  })

  it('opens on the item of the link (from the chatbot), in the tab that holds it', async () => {
    renderPage('/practice?item=done')

    const card = await screen.findByRole('listitem', { name: 'Nền tảng: danh từ số nhiều và a/an' })
    expect(card).toHaveAttribute('aria-current', 'true')
    expect(screen.getByRole('tab', { name: 'Đã làm (1)' })).toHaveAttribute('aria-selected', 'true')
  })

  it('explains where the suggestions come from when there are none, and leads to the library', async () => {
    const user = userEvent.setup()
    vi.mocked(api.practiceItems).mockResolvedValue([])
    vi.mocked(api.practiceLibrary).mockResolvedValue(library)
    renderPage('/practice?view=suggested')

    expect(await screen.findByText('Chưa có bài luyện nào cần làm')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Xem gợi ý Nâng band' })).toHaveAttribute(
      'href',
      '/personalization',
    )
    await user.click(screen.getByRole('button', { name: /Tự chọn trong thư viện bài luyện/ }))
    expect(await screen.findByRole('tab', { name: 'Thư viện bài luyện' })).toHaveAttribute(
      'aria-selected',
      'true',
    )
  })
})

const gra = { id: 'CRIT_W_GRA', nameVi: null, nameEn: 'Grammatical Range & Accuracy' }
const libraryItem = (over: Partial<PracticeLibraryItem>): PracticeLibraryItem => ({
  resourceId: 'RES_W_ARTICLE_01',
  exerciseId: '60000000-0000-0000-0000-000000000001',
  nameVi: 'Bài tập mạo từ cơ bản',
  nameEn: null,
  kind: 'drill',
  skills: ['SKILL_W', 'SKILL_S'],
  subSkills: [{ id: 'SUB_ARTICLE', nameVi: 'Mạo từ', nameEn: null }],
  criteria: [
    { ...gra, skill: 'SKILL_W' },
    { id: 'CRIT_S_GRA', nameVi: null, nameEn: 'Grammatical Range & Accuracy', skill: 'SKILL_S' },
  ],
  bands: [5],
  topics: [],
  fixes: [article],
  practicedCount: 0,
  practiceItemId: null,
  ...over,
})

const library: PracticeLibraryItem[] = [
  libraryItem({ practicedCount: 2, practiceItemId: 'drill' }),
  libraryItem({
    resourceId: 'RES_P_SOUNDS_01',
    exerciseId: 'ex-sounds',
    nameVi: 'Luyện âm khó',
    skills: ['SKILL_S'],
    subSkills: [{ id: 'SUB_SOUND', nameVi: 'Phát âm từng âm', nameEn: null }],
    criteria: [{ id: 'CRIT_S_P', nameVi: null, nameEn: 'Pronunciation', skill: 'SKILL_S' }],
    bands: [4, 5, 6],
    fixes: [],
  }),
  libraryItem({
    resourceId: 'RES_TOPIC_EDUCATION_DRILL_01',
    exerciseId: 'ex-edu',
    nameVi: 'Từ vựng chủ đề Giáo dục',
    subSkills: [],
    criteria: [],
    bands: [],
    topics: [{ id: 'TOPIC_EDUCATION', nameVi: 'Giáo dục', nameEn: 'Education' }],
    fixes: [],
  }),
  libraryItem({
    resourceId: 'RES_MODEL_W2_OPINION_01',
    exerciseId: 'ex-model',
    nameVi: 'Bài mẫu: Task 2 quan điểm',
    kind: 'model',
    skills: ['SKILL_W'],
    subSkills: [],
    criteria: [],
    bands: [7],
    fixes: [],
  }),
]

describe('PracticePage library', () => {
  beforeEach(() => {
    vi.mocked(api.practiceItems).mockResolvedValue([])
    vi.mocked(api.practiceLibrary).mockResolvedValue(library)
  })

  it('opens on the library when nothing is suggested, grouped by criterion, topic, then advanced', async () => {
    renderPage()

    expect(await screen.findByRole('status')).toHaveTextContent('4 / 4 bài luyện')
    const groups = screen.getAllByRole('region').map((r) => r.getAttribute('aria-label'))
    expect(groups).toEqual([
      'Writing · Grammatical Range & Accuracy',
      'Speaking · Pronunciation',
      'Chủ đề: Giáo dục',
      'Nâng cao: bài mẫu và nâng band',
    ])
    const article = screen.getByRole('listitem', { name: 'Bài tập mạo từ cơ bản' })
    expect(article).toHaveTextContent('Sửa lỗi: Lỗi mạo từ')
    expect(article).toHaveTextContent('Đã làm 2 lần')
    expect(
      within(article).getByRole('link', { name: 'Gợi ý cho bạn: Bài tập mạo từ cơ bản' }),
    ).toHaveAttribute('href', '/practice?item=drill')
    expect(
      within(article).getByRole('link', { name: 'Luyện: Bài tập mạo từ cơ bản' }),
    ).toHaveAttribute('href', '/run/60000000-0000-0000-0000-000000000001')
  })

  it('filters by skill (shared grammar shows under Speaking too), kind and accent-free search', async () => {
    const user = userEvent.setup()
    renderPage('/practice?view=library&skill=SKILL_S')

    expect(await screen.findByRole('status')).toHaveTextContent('3 / 4 bài luyện')
    expect(
      screen.getByRole('region', { name: 'Speaking · Grammatical Range & Accuracy' }),
    ).toBeInTheDocument()

    await user.selectOptions(screen.getByRole('combobox', { name: 'Loại bài' }), 'drill')
    await user.type(screen.getByRole('textbox', { name: 'Tìm bài luyện' }), 'mao tu')
    expect(screen.getByRole('status')).toHaveTextContent('1 / 4 bài luyện')
    expect(screen.getByRole('listitem', { name: 'Bài tập mạo từ cơ bản' })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Bỏ lọc' }))
    expect(screen.getByRole('status')).toHaveTextContent('3 / 4 bài luyện')
  })
})
