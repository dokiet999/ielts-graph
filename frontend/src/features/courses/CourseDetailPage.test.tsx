import { describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { api } from '@/lib/api'
import type { CourseDetail, Section } from '@/lib/types'
import { CourseDetailPage } from './CourseDetailPage'

vi.mock('@/lib/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/lib/api')>()),
  api: { course: vi.fn() },
}))

const section = (
  id: string,
  ordering: number,
  title: string,
  band: [number, number] | null,
): Section => ({
  id,
  courseId: 'c1',
  title,
  description: null,
  ordering,
  bandMin: band?.[0] ?? null,
  bandMax: band?.[1] ?? null,
  lessons: [],
  exerciseCount: band ? 5 : 0,
  completedExerciseCount: 0,
  mockTestCount: band ? 0 : 2,
})

const course: CourseDetail = {
  id: 'c1',
  title: 'IELTS Writing',
  description: null,
  level: 'INTERMEDIATE',
  categoryName: 'IELTS',
  teacher: { id: 't', fullName: 'Demo Teacher', avatarUrl: null },
  estimatedDuration: 60,
  enrollmentStatus: 'IN_PROGRESS',
  enrolledAt: '2026-11-01T00:00:00',
  completedAt: null,
  sectionCount: 3,
  exerciseCount: 15,
  completedExerciseCount: 0,
  sections: [
    section('s0', 1, 'Band dưới 4.0', [1, 3.5]),
    section('s2', 2, 'Band 5.5–6.0', [5.5, 6]),
    section('s4', 3, 'Band 7.5+', [7.5, 9]),
    section('s5', 4, 'Đề thi thử', null),
  ],
  learnerBand: 5.83,
  recommendedSectionId: 's2',
}

function renderPage(data: CourseDetail) {
  vi.mocked(api.course).mockResolvedValue(data)
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={['/courses/c1']}>
        <Routes>
          <Route path="/courses/:courseId" element={<CourseDetailPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('CourseDetailPage', () => {
  it('shows the band of each section and starts from the one that fits the learner', async () => {
    renderPage(course)

    expect(await screen.findByText('Hợp với band của bạn', { selector: 'p' })).toBeInTheDocument()
    expect(screen.getByText(/Band hiện tại của bạn ở kỹ năng này/)).toHaveTextContent('5.8')
    const cards = screen.getAllByRole('link', { name: /Giai đoạn/ })
    expect(within(cards[0]).getByRole('heading', { name: 'Band dưới 4.0' })).toBeInTheDocument()
    expect(within(cards[1]).getByText('Hợp với band của bạn')).toBeInTheDocument()
    expect(within(cards[2]).queryByText('Hợp với band của bạn')).not.toBeInTheDocument()
    // A mock-test section shows its mock tests, not "0/0 bài luyện"
    expect(within(cards[3]).getByText('2 đề thi thử')).toBeInTheDocument()
    expect(within(cards[3]).queryByText(/bài luyện đã làm/)).not.toBeInTheDocument()
  })

  it('without a band, starts from the first section not finished', async () => {
    renderPage({ ...course, learnerBand: null, recommendedSectionId: null })

    expect(await screen.findByText('Giai đoạn hiện tại')).toBeInTheDocument()
    expect(screen.queryByText('Hợp với band của bạn')).not.toBeInTheDocument()
  })
})
