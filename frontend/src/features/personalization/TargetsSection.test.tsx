import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { api } from '@/lib/api'
import type { Targets } from '@/lib/types'
import { personalizationFixture } from '@/mocks/fixtures/personalization'
import { TargetsSection } from './TargetsSection'

vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: { setTargetBand: vi.fn() },
}))

function renderSection(targets: Targets) {
  const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <TargetsSection targets={targets} />
    </QueryClientProvider>,
  )
}

beforeEach(() => {
  vi.mocked(api.setTargetBand).mockReset()
  vi.mocked(api.setTargetBand).mockResolvedValue(personalizationFixture({ OVERALL: 7 }))
})

describe('TargetsSection', () => {
  it('asks for an overall target before suggesting skill targets', async () => {
    renderSection(personalizationFixture({}).targets!)

    expect(screen.getByText(/Chọn band tổng mục tiêu/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Dùng mục tiêu gợi ý/ })).not.toBeInTheDocument()

    await userEvent.selectOptions(screen.getByLabelText('Band tổng mục tiêu'), '7')
    expect(api.setTargetBand).toHaveBeenCalledWith('OVERALL', 7)
  })

  it('shows the current band, the suggested split and applies it', async () => {
    const targets = personalizationFixture({ OVERALL: 7 }).targets!
    renderSection(targets)

    const writing = screen.getByRole('row', { name: /Writing/ })
    expect(within(writing).getByText('6.7')).toBeInTheDocument()
    // Strong Reading and Listening: Writing and Speaking stay below 7.0
    const suggested = targets.skills.map((s) => s.suggestedBand)
    expect(suggested.every((b) => b !== null)).toBe(true)
    expect(Math.min(...(suggested as number[]))).toBeLessThan(7)

    await userEvent.click(screen.getByRole('button', { name: /Dùng mục tiêu gợi ý/ }))
    expect(api.setTargetBand).toHaveBeenCalledTimes(4)
    expect(api.setTargetBand).toHaveBeenCalledWith('READING', targets.skills[0].suggestedBand)
  })
})
