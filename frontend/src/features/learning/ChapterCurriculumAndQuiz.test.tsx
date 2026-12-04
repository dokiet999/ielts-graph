import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter, Outlet, Route, Routes } from 'react-router-dom'
import { TooltipProvider } from '@/components/ui/menu'
import { api } from '@/lib/api'
import type { CourseDetail, Exercise, Lesson, Section } from '@/lib/types'
import { useSessionStore } from '@/stores/session'
import { LessonPage } from './LessonPage'
import { SyllabusPage } from './SyllabusPage'

vi.mock('@/lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/lib/api')>()
  return {
    ...actual,
    api: {
      ...actual.api,
      course: vi.fn(),
      lesson: vi.fn(),
      lessonExercises: vi.fn(),
      lessonFlashcardDecks: vi.fn(),
      completeLesson: vi.fn(),
      uncompleteLesson: vi.fn(),
      exercise: vi.fn(),
      checkAnswer: vi.fn(),
      submit: vi.fn(),
    },
  }
})

const quizSummaryFixture = {
  id: 'quiz-1',
  lessonId: 'les-1',
  lessonTitle: 'MD20. Các kênh lớp vật lý của 5G',
  sectionId: 'sec-1',
  title: 'Chọn 1 đáp án đúng',
  exerciseType: 'LESSON' as const,
  skillType: 'READING' as const,
  timeLimit: null,
  questionCount: 1,
  attemptCount: 0,
  bestScore: null,
  maxScore: 1,
  lastSubmissionId: null,
}

const section1Fixture: Section = {
  id: 'sec-1',
  courseId: 'c-1',
  title: 'Giao diện vô tuyến 5G',
  description: null,
  ordering: 1,
  exerciseCount: 1,
  completedExerciseCount: 0,
  bandMin: null,
  bandMax: null,
  mockTestCount: 0,
  lessons: [
    {
      id: 'les-1',
      sectionId: 'sec-1',
      title: 'MD20. Các kênh lớp vật lý của 5G',
      lessonType: 'VIDEO',
      videoDuration: 600,
      ordering: 1,
      exerciseCount: 1,
      completed: false,
      exercises: [quizSummaryFixture],
    },
    {
      id: 'les-2',
      sectionId: 'sec-1',
      title: 'MD21. Các tín hiệu tham chuẩn lớp vật lý 5G',
      lessonType: 'VIDEO',
      videoDuration: 480,
      ordering: 2,
      exerciseCount: 0,
      completed: true,
      exercises: [],
    },
  ],
}

const section2Fixture: Section = {
  id: 'sec-2',
  courseId: 'c-1',
  title: 'Hệ thống thông tin di động LTE',
  description: null,
  ordering: 2,
  exerciseCount: 0,
  completedExerciseCount: 0,
  bandMin: null,
  bandMax: null,
  mockTestCount: 0,
  lessons: [
    {
      id: 'les-3',
      sectionId: 'sec-2',
      title: 'Tổng quan kiến trúc LTE',
      lessonType: 'DOCUMENT',
      videoDuration: null,
      ordering: 1,
      exerciseCount: 0,
      completed: false,
      exercises: [],
    },
  ],
}

const courseFixture: CourseDetail = {
  id: 'c-1',
  title: 'IELTS Reading Intensive',
  description: null,
  thumbnail: null,
  level: 'INTERMEDIATE',
  categoryName: 'Academic',
  teacher: { id: 't-1', fullName: 'Demo Teacher', avatarUrl: null },
  estimatedDuration: 120,
  enrollmentStatus: 'IN_PROGRESS',
  enrolledAt: '2026-10-01T08:00:00',
  completedAt: null,
  sectionCount: 2,
  exerciseCount: 1,
  completedExerciseCount: 0,
  learnerBand: null,
  recommendedSectionId: null,
  sections: [section1Fixture, section2Fixture],
}

const lessonDetailFixture: Lesson = {
  id: 'les-1',
  sectionId: 'sec-1',
  title: 'MD20. Các kênh lớp vật lý của 5G',
  lessonType: 'VIDEO',
  videoUrl: 'https://example.com/v.mp4',
  videoDuration: 600,
  documentUrl: null,
  ordering: 1,
  exerciseCount: 1,
  completed: false,
  exercises: [quizSummaryFixture],
}

const quizExerciseFixture: Exercise = {
  id: 'quiz-1',
  lessonId: 'les-1',
  sectionId: 'sec-1',
  courseId: 'c-1',
  title: 'Chọn 1 đáp án đúng',
  instruction: null,
  audioUrl: null,
  content: null,
  exerciseType: 'LESSON',
  skillType: 'READING',
  timeLimit: null,
  maxAttempts: 5,
  questionGroups: [
    {
      id: 'g-1',
      groupTitle: 'Chọn 1 đáp án đúng',
      groupInstruction: null,
      questionType: 'MULTIPLE_CHOICE',
      questionRange: '1',
      questions: [
        {
          id: 'q-1',
          number: 1,
          questionText: 'Skimming helps readers find the main idea quickly.',
          questionType: 'MULTIPLE_CHOICE',
          points: 1,
          options: [
            { id: 'opt-a', optionText: 'True statement', ordering: 1 },
            { id: 'opt-b', optionText: 'False statement', ordering: 2 },
          ],
        },
      ],
    },
  ],
}

describe('ChapterCurriculumAccordion, SyllabusPage, standalone LessonPage and InlineLessonQuiz', () => {
  beforeEach(() => {
    localStorage.clear()
    useSessionStore.getState().clear('quiz-1')
    vi.mocked(api.course).mockReset()
    vi.mocked(api.lesson).mockReset()
    vi.mocked(api.lessonExercises).mockReset()
    vi.mocked(api.lessonFlashcardDecks).mockReset()
    vi.mocked(api.completeLesson).mockReset()
    vi.mocked(api.uncompleteLesson).mockReset()
    vi.mocked(api.exercise).mockReset()
    vi.mocked(api.checkAnswer).mockReset()
    vi.mocked(api.submit).mockReset()

    vi.mocked(api.course).mockResolvedValue(courseFixture)
    vi.mocked(api.lesson).mockResolvedValue(lessonDetailFixture)
    vi.mocked(api.lessonExercises).mockResolvedValue([quizSummaryFixture])
    vi.mocked(api.lessonFlashcardDecks).mockResolvedValue([])
    vi.mocked(api.completeLesson).mockResolvedValue({ lessonId: 'les-1', completed: true })
    vi.mocked(api.uncompleteLesson).mockResolvedValue({ lessonId: 'les-1', completed: false })
    vi.mocked(api.exercise).mockResolvedValue(quizExerciseFixture)
    vi.mocked(api.checkAnswer).mockResolvedValue({
      correct: true,
      correctOptionIds: ['opt-a'],
      acceptedAnswers: ['True statement'],
      explanation: 'Skimming focuses on headings and topic sentences.',
    })
    vi.mocked(api.submit).mockResolvedValue({ id: 'sub-quiz-1' })
  })

  it('keeps SyllabusPage chapter & lesson/quiz accordion intact and redirects to standalone video page on click', async () => {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } })

    render(
      <QueryClientProvider client={qc}>
        <TooltipProvider>
          <MemoryRouter initialEntries={['/learn/c-1/sec-1/syllabus']}>
            <Routes>
              <Route element={<Outlet context={{ course: courseFixture, section: section1Fixture }} />}>
                <Route path="/learn/:courseId/:sectionId/syllabus" element={<SyllabusPage />} />
              </Route>
              <Route
                path="/learn/:courseId/:sectionId/lessons/:lessonId"
                element={<LessonPage />}
              />
            </Routes>
          </MemoryRouter>
        </TooltipProvider>
      </QueryClientProvider>,
    )

    expect(screen.getByText('CHƯƠNG 1. GIAO DIỆN VÔ TUYẾN 5G')).toBeInTheDocument()
    expect(screen.getByText('CHƯƠNG 2. HỆ THỐNG THÔNG TIN DI ĐỘNG LTE')).toBeInTheDocument()

    // Active chapter is expanded by default, showing both lessons and the attached quiz item
    expect(screen.getByText('MD20. Các kênh lớp vật lý của 5G')).toBeInTheDocument()
    expect(screen.getByText('Chọn 1 đáp án đúng')).toBeInTheDocument()
    expect(
      screen.getByLabelText('MD21. Các tín hiệu tham chuẩn lớp vật lý 5G: Đã hoàn thành'),
    ).toBeInTheDocument()

    // Chapter 2 starts collapsed and expands on click
    expect(screen.queryByText('Tổng quan kiến trúc LTE')).not.toBeInTheDocument()
    await userEvent.click(
      screen.getByRole('button', { name: /CHƯƠNG 2\. HỆ THỐNG THÔNG TIN DI ĐỘNG LTE/i }),
    )
    expect(screen.getByText('Tổng quan kiến trúc LTE')).toBeInTheDocument()

    // Clicking a lesson redirects out to the standalone Coursera-style LessonPage
    await userEvent.click(screen.getByRole('link', { name: /MD20\. Các kênh lớp vật lý của 5G/i }))
    expect(
      await screen.findByRole('heading', { name: 'MD20. Các kênh lớp vật lý của 5G' }),
    ).toBeInTheDocument()
    expect(screen.getByText(/Tiến độ chương · 1\/3 mục/i)).toBeInTheDocument()
  })

  it('renders dedicated Coursera-style video player, saves notes, marks complete, and advances to inline quiz', async () => {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } })

    const { container } = render(
      <QueryClientProvider client={qc}>
        <TooltipProvider>
          <MemoryRouter initialEntries={['/learn/c-1/sec-1/lessons/les-1']}>
            <Routes>
              <Route
                path="/learn/:courseId/:sectionId/lessons/:lessonId"
                element={<LessonPage />}
              />
            </Routes>
          </MemoryRouter>
        </TooltipProvider>
      </QueryClientProvider>,
    )

    expect(
      await screen.findByRole('heading', { name: 'MD20. Các kênh lớp vật lý của 5G' }),
    ).toBeInTheDocument()

    // Dedicated video stage is rendered without exercise list cards underneath
    const videoEl = container.querySelector('video')
    expect(videoEl).not.toBeNull()
    expect(videoEl).toHaveAttribute('src', 'https://example.com/v.mp4')
    expect(screen.queryByText('Quiz & Bài luyện của bài học')).not.toBeInTheDocument()

    // Collapsible left curriculum sidebar shows course title, chapter goal card, and module items
    const sidebar = screen.getByLabelText('Nội dung khóa học')
    expect(within(sidebar).getByText('IELTS Reading Intensive')).toBeInTheDocument()
    expect(within(sidebar).getByText(/Tiến độ chương · 1\/3 mục/i)).toBeInTheDocument()
    expect(within(sidebar).getByText('Video · 10 phút')).toBeInTheDocument()

    // Save a timestamped note via "Lưu ghi chú"
    await userEvent.click(screen.getByRole('button', { name: /Lưu ghi chú/i }))
    const noteInput = screen.getByPlaceholderText(/Nhập ghi chú quan trọng/i)
    await userEvent.type(noteInput, 'Ghi nhớ kênh vật lý PDSCH')
    await userEvent.click(
      within(noteInput.closest('aside')!).getByRole('button', { name: 'Lưu ghi chú' }),
    )
    expect(screen.getByText('Ghi nhớ kênh vật lý PDSCH')).toBeInTheDocument()

    // Mark lesson completed manually
    await userEvent.click(screen.getByRole('button', { name: /Đánh dấu hoàn thành/i }))
    expect(api.completeLesson).toHaveBeenCalledWith('les-1')

    // Click "Mục tiếp theo" -> advances sequentially from lesson video to its attached quiz
    await userEvent.click(screen.getByRole('button', { name: /Mục tiếp theo/i }))

    expect(
      await screen.findByText('Skimming helps readers find the main idea quickly.'),
    ).toBeInTheDocument()

    // Select option A -> Check answer -> Submit inline quiz
    await userEvent.click(screen.getByRole('radio', { name: /True statement/i }))
    await userEvent.click(screen.getByRole('button', { name: 'Kiểm tra' }))

    expect(api.checkAnswer).toHaveBeenCalledWith('quiz-1', 'q-1', ['opt-a'])
    expect(await screen.findByText('Chính xác!')).toBeInTheDocument()
    expect(
      screen.getByText('Skimming focuses on headings and topic sentences.'),
    ).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: /Hoàn thành & Lưu điểm/i }))
    expect(api.submit).toHaveBeenCalledWith(
      expect.objectContaining({
        exerciseId: 'quiz-1',
        answers: { 'q-1': ['opt-a'] },
      }),
    )
    expect(await screen.findByText('Đã hoàn thành Quiz bài học!')).toBeInTheDocument()
    expect(screen.getByText('1/1 câu đúng')).toBeInTheDocument()
  })
})
