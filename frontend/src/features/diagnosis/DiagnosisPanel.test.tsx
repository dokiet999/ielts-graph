import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router-dom'
import { AxiosError, type AxiosResponse } from 'axios'
import { api } from '@/lib/api'
import { diagnosisHeading } from '@/lib/diagnosis'
import type { Diagnosis } from '@/lib/types'
import { diagnoseMock } from '@/mocks/diagnosis'
import { AttemptDiagnosis, AttemptDiagnosisSummary, DiagnosisView } from './DiagnosisPanel'

vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: { diagnosis: vi.fn() },
}))

const GRA = { id: 'CRIT_W_GRA', nameVi: null, nameEn: 'Grammatical Range & Accuracy' }
const LR = { id: 'CRIT_W_LR', nameVi: null, nameEn: 'Lexical Resource' }

const diagnosis: Diagnosis = {
  submissionId: 's1',
  skill: 'WRITING',
  kgSkill: 'SKILL_W',
  overallBand: 6,
  targetBand: 6.5,
  aimBand: 6.5,
  status: 'BELOW_TARGET',
  headlineVi:
    'Bài này đạt band 6.0, mục tiêu của bạn là 6.5. Để đạt 6.5, cần nâng Grammatical Range & Accuracy từ 5 lên 6.',
  plan: [{ criterion: GRA, fromBand: 5, toBand: 6 }],
  projectedBand: 6.5,
  bottlenecks: [
    {
      criterion: GRA,
      band: 5,
      nextBand: 6,
      descriptorId: 'BD_W_GRA_6',
      descriptorVi: 'kết hợp câu đơn và câu phức.',
      cause: 'ERRORS',
      causeVi: 'Có 3 lỗi ở tiêu chí này.',
      errors: [
        {
          errorType: { id: 'ERR_ARTICLE', nameVi: 'Lỗi mạo từ', nameEn: 'Article error' },
          count: 2,
          quote: 'Government should invest',
          suggestion: 'Thêm "The".',
          recurring: true,
          remediable: true,
        },
      ],
      requiredSubSkills: [
        {
          subSkill: { id: 'SUB_GRAMMAR_RANGE', nameVi: 'Đa dạng cấu trúc', nameEn: null },
          mastery: 0.32,
        },
      ],
      indirect: false,
    },
  ],
  actions: [
    {
      type: 'FIX_ERROR',
      criterion: GRA,
      titleVi: 'Sửa lỗi "Lỗi mạo từ" (Grammatical Range & Accuracy)',
      detailVi: 'Lỗi này có 2 lần trong bài.',
      resource: {
        resourceId: 'RES_W_ARTICLE_01',
        nameVi: 'Bài tập mạo từ',
        nameEn: null,
        kind: 'drill',
        exerciseId: 'ex-1',
        fixesError: true,
        bands: [5, 6],
        practicedCount: 0,
      },
    },
    {
      type: 'BUILD_RANGE',
      criterion: GRA,
      titleVi: 'Nâng Grammatical Range & Accuracy lên band 6',
      detailVi: 'Band 6 cần: kết hợp câu đơn và câu phức.',
      resource: null,
    },
  ],
}

function renderWith(ui: React.ReactNode) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter>{ui}</MemoryRouter>
    </QueryClientProvider>,
  )
}

beforeEach(() => vi.mocked(api.diagnosis).mockReset())

describe('DiagnosisView', () => {
  it('shows the plan, the next actions with a practice link, and the bottleneck with its evidence', () => {
    renderWith(<DiagnosisView diagnosis={diagnosis} />)

    expect(screen.getByText(/mục tiêu của bạn là 6.5/)).toBeInTheDocument()
    expect(
      within(screen.getByLabelText('Các tiêu chí cần nâng')).getByText(
        'Grammatical Range & Accuracy: 5 → 6',
      ),
    ).toBeInTheDocument()

    const actions = within(screen.getByRole('list', { name: 'Việc nên làm tiếp' })).getAllByRole(
      'listitem',
    )
    expect(actions).toHaveLength(2)
    expect(
      within(actions[0]).getByRole('link', { name: 'Luyện ngay: Bài tập mạo từ' }),
    ).toHaveAttribute('href', '/run/ex-1')
    expect(within(actions[1]).queryByRole('link')).not.toBeInTheDocument()

    const card = screen.getByRole('listitem', { name: 'Grammatical Range & Accuracy' })
    expect(within(card).getByText('Do lỗi')).toBeInTheDocument()
    expect(within(card).getByText('Lặp lại từ bài trước')).toBeInTheDocument()
    expect(within(card).getByText('“Government should invest”')).toBeInTheDocument()
    expect(within(card).getByText('kết hợp câu đơn và câu phức.')).toBeInTheDocument()
    expect(within(card).getByText('Đa dạng cấu trúc · 32%')).toBeInTheDocument()
  })

  it('can leave out the headline and the plan', () => {
    renderWith(<DiagnosisView diagnosis={diagnosis} hideSummary />)
    expect(screen.queryByText(/mục tiêu của bạn là 6.5/)).not.toBeInTheDocument()
    expect(screen.queryByLabelText('Các tiêu chí cần nâng')).not.toBeInTheDocument()
    expect(screen.getByRole('list', { name: 'Việc nên làm tiếp' })).toBeInTheDocument()
  })

  it('labels a range bottleneck', () => {
    renderWith(
      <DiagnosisView
        diagnosis={{
          ...diagnosis,
          bottlenecks: [{ ...diagnosis.bottlenecks[0], criterion: LR, cause: 'RANGE', errors: [] }],
        }}
      />,
    )
    const card = screen.getByRole('listitem', { name: 'Lexical Resource' })
    expect(within(card).getByText('Thiếu yêu cầu của band kế tiếp')).toBeInTheDocument()
  })
})

describe('AttemptDiagnosis', () => {
  it('titles the section by status', async () => {
    vi.mocked(api.diagnosis).mockResolvedValue(diagnosis)
    renderWith(<AttemptDiagnosis submissionId="s1" />)
    expect(
      await screen.findByRole('heading', { name: 'Vì sao chưa đạt band mục tiêu' }),
    ).toBeInTheDocument()
    expect(api.diagnosis).toHaveBeenCalledWith('s1')
    expect(diagnosisHeading({ status: 'TARGET_REACHED', aimBand: 7 })).toBe('Để lên band 7.0')
  })

  it('shows nothing for an attempt that cannot be diagnosed', async () => {
    vi.mocked(api.diagnosis).mockResolvedValue(null)
    const { container } = renderWith(<AttemptDiagnosis submissionId="s1" />)
    await vi.waitFor(() => expect(container).toBeEmptyDOMElement())
  })

  it('a KG that is down shows a message with retry', async () => {
    vi.mocked(api.diagnosis).mockRejectedValue(
      new AxiosError('down', '503', undefined, undefined, {
        status: 503,
        data: { code: 'KG_UNAVAILABLE' },
      } as AxiosResponse),
    )
    renderWith(<AttemptDiagnosis submissionId="s1" />)
    expect(await screen.findByRole('status')).toHaveTextContent(
      'Knowledge Graph đang tạm thời không khả dụng',
    )
    vi.mocked(api.diagnosis).mockResolvedValue(diagnosis)
    await userEvent.click(screen.getByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByText(/mục tiêu của bạn là 6.5/)).toBeInTheDocument()
  })
})

describe('AttemptDiagnosisSummary', () => {
  it('shows the headline and the plan, the rest folded and without the quotes', async () => {
    vi.mocked(api.diagnosis).mockResolvedValue(diagnosis)
    renderWith(<AttemptDiagnosisSummary submissionId="s1" />)

    expect(await screen.findByText(/mục tiêu của bạn là 6.5/)).toBeInTheDocument()
    expect(screen.getByText('Grammatical Range & Accuracy: 5 → 6')).toBeVisible()
    const details = screen.getByText('Xem phân tích chi tiết').closest('details')!
    expect(details).not.toHaveAttribute('open')
    const card = within(details).getByRole('listitem', { name: 'Grammatical Range & Accuracy' })
    expect(within(card).getByText('Lặp lại từ bài trước')).toBeInTheDocument()
    expect(within(card).queryByText('“Government should invest”')).not.toBeInTheDocument()
  })
})

describe('diagnoseMock', () => {
  it('follows the backend rules: lowest criteria first, errors vs range', () => {
    const d = diagnoseMock(
      's1',
      'WRITING',
      {
        criteria: {
          CRIT_W_TR: { band: 6, evidence: [] },
          CRIT_W_CC: { band: 6, evidence: [] },
          CRIT_W_LR: { band: 5, evidence: [] },
          CRIT_W_GRA: {
            band: 5,
            evidence: [{ error_type: 'ERR_ARTICLE' }, { error_type: 'ERR_SVA' }],
          },
        },
      },
      6.5,
    )!
    expect(d.status).toBe('BELOW_TARGET')
    expect(d.plan.map((p) => p.criterion.id)).toEqual(['CRIT_W_GRA', 'CRIT_W_LR', 'CRIT_W_TR'])
    expect(d.bottlenecks.map((b) => b.cause)).toEqual(['ERRORS', 'RANGE', 'RANGE'])
    expect(d.projectedBand).toBe(6.5)
  })
})
