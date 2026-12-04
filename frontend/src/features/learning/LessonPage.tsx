import { useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Circle,
  ExternalLink,
  FileText,
  Flag,
  FolderOpen,
  Layers,
  PanelLeftOpen,
  SquarePen,
  ThumbsDown,
  ThumbsUp,
  Trash2,
  X,
} from 'lucide-react'
import { Logo } from '@/components/Logo'
import { Button } from '@/components/ui/button'
import { ErrorState, PageLoader } from '@/components/ui/states'
import { ThemeToggle, UserMenu } from '@/layouts/UserMenu'
import { errorMessage } from '@/lib/api'
import {
  useCompleteLesson,
  useCourse,
  useLesson,
  useLessonExercises,
  useLessonFlashcardDecks,
  useUncompleteLesson,
} from '@/lib/queries'
import type { CourseDetail, ExerciseSummary, LessonSummary } from '@/lib/types'
import { cn } from '@/lib/utils'
import { InlineLessonQuiz } from './InlineLessonQuiz'

type UtilityTab = 'overview' | 'notes' | 'files'

interface LessonNote {
  id: string
  timestampSec: number
  content: string
  createdAt: string
}

interface SequenceItem {
  key: string
  type: 'lesson' | 'quiz'
  sectionId: string
  lessonId: string
  quizId?: string
  isExternalRunner?: boolean
  title: string
}

const NOTES_STORAGE_PREFIX = 'ielts-lesson-notes:'

function loadNotes(lessonId: string): LessonNote[] {
  try {
    const raw = localStorage.getItem(`${NOTES_STORAGE_PREFIX}${lessonId}`)
    if (!raw) return []
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? (parsed as LessonNote[]) : []
  } catch {
    return []
  }
}

function persistNotes(lessonId: string, notes: LessonNote[]) {
  try {
    localStorage.setItem(`${NOTES_STORAGE_PREFIX}${lessonId}`, JSON.stringify(notes))
  } catch {
    // Ignore storage quota errors in restricted environments.
  }
}

function formatDurationLabel(seconds: number | null | undefined): string {
  if (!seconds || seconds <= 0) return '5 phút'
  if (seconds < 60) return `${seconds} giây`
  return `${Math.max(1, Math.round(seconds / 60))} phút`
}

function formatLessonSubtitle(lesson: LessonSummary): string {
  if (lesson.lessonType === 'VIDEO') {
    return `Video · ${formatDurationLabel(lesson.videoDuration)}`
  }
  if (lesson.lessonType === 'DOCUMENT') {
    return 'Tài liệu đọc'
  }
  return 'Bài đọc lý thuyết'
}

function formatQuizSubtitle(quiz: ExerciseSummary): string {
  const timePart = quiz.timeLimit ? `${quiz.timeLimit} phút` : `${quiz.questionCount} câu`
  if (quiz.bestScore !== null) {
    return `Quiz bài học · ${timePart} · ${quiz.bestScore}/${quiz.maxScore}`
  }
  return `Quiz bài học · ${timePart}`
}

function formatTimestamp(seconds: number): string {
  const safe = Math.max(0, Math.floor(seconds))
  const mins = Math.floor(safe / 60)
  const secs = safe % 60
  return `${mins}:${String(secs).padStart(2, '0')}`
}

function buildCourseSequence(
  course: CourseDetail,
  currentLessonId: string,
  liveExercises?: ExerciseSummary[],
): SequenceItem[] {
  const items: SequenceItem[] = []
  const orderedSections = [...course.sections].sort((a, b) => a.ordering - b.ordering)

  for (const sec of orderedSections) {
    const orderedLessons = [...sec.lessons].sort((a, b) => a.ordering - b.ordering)
    for (const les of orderedLessons) {
      items.push({
        key: `lesson:${les.id}`,
        type: 'lesson',
        sectionId: sec.id,
        lessonId: les.id,
        title: les.title,
      })

      const quizzes =
        les.id === currentLessonId && liveExercises ? liveExercises : (les.exercises ?? [])
      for (const q of quizzes) {
        const isExternalRunner = q.skillType === 'WRITING' || q.skillType === 'SPEAKING'
        items.push({
          key: `quiz:${q.id}`,
          type: 'quiz',
          sectionId: sec.id,
          lessonId: les.id,
          quizId: q.id,
          isExternalRunner,
          title: q.title,
        })
      }
    }
  }

  return items
}

function SidebarStatusIcon({ completed, label }: { completed: boolean; label: string }) {
  if (completed) {
    return (
      <CheckCircle2
        className="mt-0.5 size-5 shrink-0 fill-success text-white"
        aria-label={`${label}: Đã hoàn thành`}
      />
    )
  }
  return (
    <span
      className="mt-0.5 size-5 shrink-0 rounded-full bg-muted-foreground/15"
      aria-label={`${label}: Chưa hoàn thành`}
    />
  )
}

export function LessonPage() {
  const { courseId, sectionId, lessonId } = useParams()
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const quizId = searchParams.get('quiz')

  const courseQuery = useCourse(courseId)
  const lessonQuery = useLesson(lessonId)
  const exercisesQuery = useLessonExercises(lessonId)
  const flashcardDecksQuery = useLessonFlashcardDecks(lessonId)
  const completeLesson = useCompleteLesson()
  const uncompleteLesson = useUncompleteLesson()

  const videoRef = useRef<HTMLVideoElement | null>(null)
  const noteInputRef = useRef<HTMLTextAreaElement | null>(null)

  const [sidebarOpen, setSidebarOpen] = useState(true)
  const [goalOpen, setGoalOpen] = useState(true)
  const [activeUtility, setActiveUtility] = useState<UtilityTab | null>(null)
  const [noteDraft, setNoteDraft] = useState('')
  const [noteTimestamp, setNoteTimestamp] = useState(0)
  const [notesVersion, setNotesVersion] = useState(0)
  const [reactionByLesson, setReactionByLesson] = useState<Record<string, 'up' | 'down' | null>>({})

  const activeSectionIdParam = sectionId ?? ''
  const [openSections, setOpenSections] = useState<Record<string, boolean>>(() =>
    activeSectionIdParam ? { [activeSectionIdParam]: true } : {},
  )
  const [prevSectionId, setPrevSectionId] = useState(activeSectionIdParam)

  if (prevSectionId !== activeSectionIdParam) {
    setPrevSectionId(activeSectionIdParam)
    if (activeSectionIdParam) {
      setOpenSections((prev) => ({ ...prev, [activeSectionIdParam]: true }))
    }
  }

  if (courseQuery.isLoading || lessonQuery.isLoading) return <PageLoader />

  if (courseQuery.error || !courseQuery.data) {
    return (
      <div className="p-6">
        <ErrorState
          message={errorMessage(courseQuery.error)}
          onRetry={() => courseQuery.refetch()}
        />
      </div>
    )
  }

  if (lessonQuery.error || !lessonQuery.data) {
    return (
      <div className="p-6">
        <ErrorState
          message={errorMessage(lessonQuery.error)}
          onRetry={() => lessonQuery.refetch()}
        />
      </div>
    )
  }

  const course = courseQuery.data
  const lesson = lessonQuery.data
  const orderedSections = [...course.sections].sort((a, b) => a.ordering - b.ordering)
  const section =
    orderedSections.find((s) => s.id === (sectionId ?? lesson.sectionId)) ?? orderedSections[0]

  const syllabusPath = section
    ? `/learn/${course.id}/${section.id}/syllabus`
    : `/courses/${course.id}`

  const sectionLessonSummary = section?.lessons.find((l) => l.id === lesson.id)
  const isCompleted = Boolean(lesson.completed ?? sectionLessonSummary?.completed)
  const lessonQuizzes = exercisesQuery.data ?? sectionLessonSummary?.exercises ?? []
  const flashcardDecks = flashcardDecksQuery.data ?? []

  // Compute current chapter goal progress (lessons + attached quizzes)
  const sectionLessons = section ? [...section.lessons].sort((a, b) => a.ordering - b.ordering) : []
  let totalSectionItems = 0
  let doneSectionItems = 0
  for (const les of sectionLessons) {
    totalSectionItems += 1
    const lesDone = les.id === lesson.id ? isCompleted : Boolean(les.completed)
    if (lesDone) doneSectionItems += 1

    const quizzes = les.id === lesson.id ? lessonQuizzes : (les.exercises ?? [])
    for (const q of quizzes) {
      totalSectionItems += 1
      if (q.attemptCount > 0) doneSectionItems += 1
    }
  }

  // Sequential navigation ("Go to next item ->")
  const sequence = buildCourseSequence(course, lesson.id, exercisesQuery.data)
  const activeKey = quizId ? `quiz:${quizId}` : `lesson:${lesson.id}`
  const currentSeqIdx = sequence.findIndex((item) => item.key === activeKey)
  const nextSeqItem = currentSeqIdx >= 0 ? sequence[currentSeqIdx + 1] : undefined

  const goToSequenceItem = (item: SequenceItem) => {
    if (item.type === 'quiz' && item.quizId) {
      if (item.isExternalRunner) {
        navigate(`/run/${item.quizId}`)
        return
      }
      navigate(`/learn/${course.id}/${item.sectionId}/lessons/${item.lessonId}?quiz=${item.quizId}`)
      return
    }
    navigate(`/learn/${course.id}/${item.sectionId}/lessons/${item.lessonId}`)
  }

  const markCompletedIfNeeded = () => {
    if (!isCompleted && !completeLesson.isPending) {
      completeLesson.mutate(lesson.id)
    }
  }

  // Re-read notes whenever lesson.id or notesVersion changes
  void notesVersion
  const notes = loadNotes(lesson.id)
  const currentReaction = reactionByLesson[lesson.id] ?? null

  const handleOpenSaveNote = () => {
    const currentSec = Math.floor(videoRef.current?.currentTime ?? 0)
    setNoteTimestamp(currentSec)
    setActiveUtility('notes')
    setTimeout(() => noteInputRef.current?.focus(), 0)
  }

  const handleSaveNote = () => {
    const trimmed = noteDraft.trim()
    if (!trimmed) return
    const nextNotes: LessonNote[] = [
      {
        id: `${Date.now()}`,
        timestampSec: noteTimestamp,
        content: trimmed,
        createdAt: new Date().toISOString(),
      },
      ...notes,
    ]
    persistNotes(lesson.id, nextNotes)
    setNoteDraft('')
    setNotesVersion((v) => v + 1)
  }

  const handleDeleteNote = (noteId: string) => {
    const nextNotes = notes.filter((n) => n.id !== noteId)
    persistNotes(lesson.id, nextNotes)
    setNotesVersion((v) => v + 1)
  }

  const toggleUtility = (tab: UtilityTab) => {
    setActiveUtility((prev) => (prev === tab ? null : tab))
  }

  const toggleSection = (targetSectionId: string) => {
    setOpenSections((prev) => ({
      ...prev,
      [targetSectionId]: !(prev[targetSectionId] ?? targetSectionId === section?.id),
    }))
  }

  return (
    <div className="min-h-screen bg-muted/35 text-foreground">
      {/* Standalone Top Header (Coursera player bar) */}
      <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-4 border-b bg-surface px-4 lg:px-6">
        <div className="flex min-w-0 items-center gap-3 sm:gap-4">
          <Logo compact />
          <Link
            to="/"
            className="hidden text-lg font-extrabold tracking-tight text-primary sm:inline"
          >
            IELTS Graph
          </Link>
          <span className="h-5 w-px shrink-0 bg-border" aria-hidden />
          <Link
            to={syllabusPath}
            className="truncate text-xs font-bold uppercase tracking-wider text-muted-foreground transition-colors hover:text-primary"
          >
            {course.categoryName ?? 'KHÓA HỌC'}
          </Link>
        </div>

        <div className="flex shrink-0 items-center gap-2.5">
          <Button variant="ghost" size="sm" asChild className="hidden sm:inline-flex">
            <Link to={syllabusPath}>
              <ArrowLeft className="size-4" /> Danh sách chương
            </Link>
          </Button>
          <ThemeToggle />
          <UserMenu />
        </div>
      </header>

      {/* Main 3-column workspace */}
      <div className="mx-auto flex max-w-[1680px] flex-col gap-4 p-3 sm:p-4 lg:flex-row lg:items-start lg:gap-5 lg:p-5">
        {/* Left Collapsible Course Curriculum Sidebar */}
        {sidebarOpen ? (
          <aside
            aria-label="Nội dung khóa học"
            className="flex w-full shrink-0 flex-col overflow-hidden rounded-2xl border bg-surface shadow-xs lg:sticky lg:top-[4.75rem] lg:max-h-[calc(100vh-6rem)] lg:w-80 xl:w-[340px]"
          >
            {/* Course title + close sidebar button */}
            <div className="flex items-start justify-between gap-3 px-5 pb-3 pt-5">
              <div className="min-w-0">
                <Link
                  to={syllabusPath}
                  className="line-clamp-2 text-base font-bold leading-snug text-foreground transition-colors hover:text-primary"
                >
                  {course.title}
                </Link>
                <Link
                  to={syllabusPath}
                  className="mt-1 inline-flex items-center gap-1 text-xs font-medium text-muted-foreground hover:text-primary"
                >
                  <ArrowLeft className="size-3.5" /> Quay lại chương & bài học
                </Link>
              </div>
              <button
                type="button"
                onClick={() => setSidebarOpen(false)}
                aria-label="Ẩn mục lục khóa học"
                className="rounded-lg p-1.5 text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
              >
                <X className="size-5" />
              </button>
            </div>

            {/* Chapter Goal / Progress Card (Coursera "Today's goal" style) */}
            {section && totalSectionItems > 0 && (
              <div className="mx-4 mb-4 overflow-hidden rounded-xl border bg-surface shadow-2xs">
                <button
                  type="button"
                  onClick={() => setGoalOpen((o) => !o)}
                  aria-expanded={goalOpen}
                  className="flex w-full items-center justify-between gap-3 bg-primary-soft/35 px-3.5 py-2.5 text-left transition-colors hover:bg-primary-soft/55"
                >
                  <span className="text-xs font-bold text-foreground">
                    Tiến độ chương · {doneSectionItems}/{totalSectionItems} mục
                  </span>
                  <span className="flex items-center gap-2">
                    <span className="flex size-7 items-center justify-center rounded-full bg-primary/15 text-primary">
                      <Flag className="size-3.5" />
                    </span>
                    {goalOpen ? (
                      <ChevronUp className="size-4 text-muted-foreground" />
                    ) : (
                      <ChevronDown className="size-4 text-muted-foreground" />
                    )}
                  </span>
                </button>

                {goalOpen && (
                  <div className="space-y-2 border-t px-3.5 py-3">
                    <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
                      <div
                        className="h-full rounded-full bg-primary transition-all duration-300"
                        style={{
                          width: `${Math.round((doneSectionItems / totalSectionItems) * 100)}%`,
                        }}
                      />
                    </div>
                    <p className="text-xs leading-relaxed text-muted-foreground">
                      {doneSectionItems >= totalSectionItems
                        ? 'Tuyệt vời! Bạn đã hoàn thành toàn bộ mục học tập trong chương này.'
                        : `Hoàn thành đủ ${totalSectionItems} bài giảng & quiz trong chương để giữ nhịp học tập tốt!`}
                    </p>
                  </div>
                )}
              </div>
            )}

            {/* Scrollable Modules / Chapters */}
            <div className="flex-1 divide-y overflow-y-auto border-t">
              {orderedSections.map((sec) => {
                const isOpen = openSections[sec.id] ?? sec.id === section?.id
                const secLessons = [...sec.lessons].sort((a, b) => a.ordering - b.ordering)

                return (
                  <div key={sec.id} className="px-3 py-3">
                    <button
                      type="button"
                      onClick={() => toggleSection(sec.id)}
                      aria-expanded={isOpen}
                      className="flex w-full items-start justify-between gap-2 rounded-xl px-2 py-1.5 text-left transition-colors hover:bg-muted/50"
                    >
                      <div className="min-w-0">
                        <span className="block text-xs font-medium text-muted-foreground">
                          Chương {sec.ordering}
                        </span>
                        <span className="mt-0.5 block text-sm font-bold leading-snug text-foreground">
                          {sec.title}
                        </span>
                      </div>
                      {isOpen ? (
                        <ChevronUp className="mt-1 size-4 shrink-0 text-muted-foreground" />
                      ) : (
                        <ChevronDown className="mt-1 size-4 shrink-0 text-muted-foreground" />
                      )}
                    </button>

                    {isOpen && (
                      <ul className="mt-2 space-y-1">
                        {secLessons.map((les) => {
                          const lesCompleted =
                            les.id === lesson.id ? isCompleted : Boolean(les.completed)
                          const isLessonActive = !quizId && les.id === lesson.id
                          const quizzes =
                            les.id === lesson.id && exercisesQuery.data
                              ? exercisesQuery.data
                              : (les.exercises ?? [])

                          return (
                            <li key={les.id} className="space-y-1">
                              <Link
                                to={`/learn/${course.id}/${sec.id}/lessons/${les.id}`}
                                className={cn(
                                  'flex items-start gap-3 rounded-xl px-3 py-2.5 transition-colors',
                                  isLessonActive
                                    ? 'bg-primary-soft/75 text-foreground'
                                    : 'hover:bg-muted/60',
                                )}
                              >
                                <SidebarStatusIcon completed={lesCompleted} label={les.title} />
                                <span className="min-w-0 flex-1">
                                  <span
                                    className={cn(
                                      'block text-sm leading-snug',
                                      isLessonActive
                                        ? 'font-bold text-foreground'
                                        : 'font-medium text-foreground/90',
                                    )}
                                  >
                                    {les.title}
                                  </span>
                                  <span className="mt-0.5 block text-xs text-muted-foreground">
                                    {formatLessonSubtitle(les)}
                                  </span>
                                </span>
                              </Link>

                              {quizzes.map((q) => {
                                const quizDone = q.attemptCount > 0
                                const isQuizActive = quizId === q.id
                                const isExternalRunner =
                                  q.skillType === 'WRITING' || q.skillType === 'SPEAKING'
                                const quizHref = isExternalRunner
                                  ? `/run/${q.id}`
                                  : `/learn/${course.id}/${sec.id}/lessons/${les.id}?quiz=${q.id}`

                                return (
                                  <Link
                                    key={q.id}
                                    to={quizHref}
                                    className={cn(
                                      'flex items-start gap-3 rounded-xl px-3 py-2.5 transition-colors',
                                      isQuizActive
                                        ? 'bg-primary-soft/75 text-foreground'
                                        : 'hover:bg-muted/60',
                                    )}
                                  >
                                    <SidebarStatusIcon completed={quizDone} label={q.title} />
                                    <span className="min-w-0 flex-1">
                                      <span
                                        className={cn(
                                          'block text-sm leading-snug',
                                          isQuizActive
                                            ? 'font-bold text-foreground'
                                            : 'font-medium text-foreground/90',
                                        )}
                                      >
                                        {q.title}
                                      </span>
                                      <span className="mt-0.5 block text-xs text-muted-foreground">
                                        {formatQuizSubtitle(q)}
                                      </span>
                                    </span>
                                  </Link>
                                )
                              })}
                            </li>
                          )
                        })}
                      </ul>
                    )}
                  </div>
                )
              })}
            </div>
          </aside>
        ) : null}

        {/* Center Focused Video / Lesson / Quiz Stage */}
        <main className="min-w-0 flex-1">
          {!sidebarOpen && (
            <div className="mb-3">
              <Button variant="outline" size="sm" onClick={() => setSidebarOpen(true)}>
                <PanelLeftOpen className="size-4" /> Mở mục lục khóa học
              </Button>
            </div>
          )}

          {quizId ? (
            <div className="rounded-2xl border bg-surface p-4 shadow-xs sm:p-6 lg:p-8">
              <InlineLessonQuiz
                key={quizId}
                exerciseId={quizId}
                onBackToLesson={() => setSearchParams({})}
              />
              {nextSeqItem && (
                <div className="mt-6 flex justify-end border-t pt-4">
                  <Button
                    variant="outline"
                    className="rounded-xl px-5 font-semibold"
                    onClick={() => goToSequenceItem(nextSeqItem)}
                  >
                    Mục tiếp theo <ArrowRight className="size-4" />
                  </Button>
                </div>
              )}
            </div>
          ) : (
            <div className="rounded-2xl border bg-surface p-4 shadow-xs sm:p-6 lg:p-7">
              {/* Dedicated Media Stage (No exercise cards or flashcard lists underneath!) */}
              {lesson.videoUrl ? (
                <div className="overflow-hidden rounded-xl bg-black">
                  <video
                    ref={videoRef}
                    key={lesson.videoUrl}
                    src={lesson.videoUrl}
                    controls
                    onEnded={markCompletedIfNeeded}
                    className="aspect-video max-h-[68vh] w-full bg-black object-contain"
                  />
                </div>
              ) : lesson.documentUrl ? (
                <div className="flex min-h-72 flex-col items-center justify-center rounded-xl border bg-muted/30 p-8 text-center">
                  <FileText className="size-12 text-primary" />
                  <h2 className="mt-4 text-lg font-bold">Tài liệu đọc bài giảng</h2>
                  <p className="mt-1 max-w-md text-sm text-muted-foreground">
                    Mở tài liệu đính kèm để xem chi tiết nội dung của bài học này.
                  </p>
                  <Button className="mt-5" asChild onClick={markCompletedIfNeeded}>
                    <a href={lesson.documentUrl} target="_blank" rel="noreferrer">
                      Mở tài liệu bài học <ExternalLink className="size-4" />
                    </a>
                  </Button>
                </div>
              ) : (
                <div className="flex min-h-72 flex-col items-center justify-center rounded-xl border bg-muted/30 p-8 text-center">
                  <FileText className="size-12 text-primary" />
                  <h2 className="mt-4 text-lg font-bold">{lesson.title}</h2>
                  <p className="mt-1 max-w-md text-sm text-muted-foreground">
                    Bài học lý thuyết. Sau khi nắm nội dung, bạn có thể nhấn Mục tiếp theo để chuyển
                    sang bài Quiz hoặc bài giảng kế tiếp.
                  </p>
                </div>
              )}

              {/* Title + Save note + Mark complete row */}
              <div className="mt-5 flex flex-wrap items-start justify-between gap-4">
                <h1 className="text-xl font-bold tracking-tight text-foreground sm:text-2xl">
                  {lesson.title}
                </h1>

                <div className="flex flex-wrap items-center gap-2">
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={handleOpenSaveNote}
                    className="font-semibold text-primary hover:bg-primary-soft hover:text-primary"
                  >
                    <SquarePen className="size-4" /> Lưu ghi chú
                  </Button>

                  {isCompleted ? (
                    <Button
                      size="sm"
                      variant="soft"
                      className="bg-success-soft text-success hover:bg-success-soft/80"
                      disabled={uncompleteLesson.isPending}
                      onClick={() => uncompleteLesson.mutate(lesson.id)}
                    >
                      <CheckCircle2 className="size-4" /> Đã hoàn thành
                    </Button>
                  ) : (
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={completeLesson.isPending}
                      onClick={() => completeLesson.mutate(lesson.id)}
                    >
                      <Circle className="size-4" /> Đánh dấu hoàn thành
                    </Button>
                  )}
                </div>
              </div>

              {/* Feedback icons + "Go to next item ->" row */}
              <div className="mt-5 flex flex-wrap items-center justify-between gap-4 pt-2">
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    aria-label="Bài giảng hữu ích"
                    onClick={() =>
                      setReactionByLesson((prev) => ({
                        ...prev,
                        [lesson.id]: prev[lesson.id] === 'up' ? null : 'up',
                      }))
                    }
                    className={cn(
                      'rounded-lg p-2 transition-colors',
                      currentReaction === 'up'
                        ? 'bg-primary-soft text-primary'
                        : 'text-muted-foreground hover:bg-muted hover:text-foreground',
                    )}
                  >
                    <ThumbsUp className="size-4" />
                  </button>
                  <button
                    type="button"
                    aria-label="Bài giảng cần cải thiện"
                    onClick={() =>
                      setReactionByLesson((prev) => ({
                        ...prev,
                        [lesson.id]: prev[lesson.id] === 'down' ? null : 'down',
                      }))
                    }
                    className={cn(
                      'rounded-lg p-2 transition-colors',
                      currentReaction === 'down'
                        ? 'bg-danger-soft text-danger'
                        : 'text-muted-foreground hover:bg-muted hover:text-foreground',
                    )}
                  >
                    <ThumbsDown className="size-4" />
                  </button>
                </div>

                {nextSeqItem ? (
                  <Button
                    variant="outline"
                    className="rounded-xl border-foreground/25 px-5 font-semibold"
                    onClick={() => goToSequenceItem(nextSeqItem)}
                  >
                    Mục tiếp theo <ArrowRight className="size-4" />
                  </Button>
                ) : (
                  <Button variant="outline" className="rounded-xl px-5 font-semibold" asChild>
                    <Link to={syllabusPath}>
                      Về danh sách chương <ArrowRight className="size-4" />
                    </Link>
                  </Button>
                )}
              </div>
            </div>
          )}
        </main>

        {/* Optional Expanded Utility Drawer (Overview / Notes / Files) */}
        {activeUtility && (
          <aside className="w-full shrink-0 rounded-2xl border bg-surface p-4 shadow-xs lg:sticky lg:top-[4.75rem] lg:max-h-[calc(100vh-6rem)] lg:w-80 lg:overflow-y-auto">
            <div className="mb-3 flex items-center justify-between border-b pb-2.5">
              <h2 className="text-sm font-bold">
                {activeUtility === 'overview' && 'Thông tin bài giảng'}
                {activeUtility === 'notes' && 'Ghi chú bài giảng'}
                {activeUtility === 'files' && 'Tài liệu & Từ vựng'}
              </h2>
              <button
                type="button"
                onClick={() => setActiveUtility(null)}
                aria-label="Đóng bảng tiện ích"
                className="rounded-lg p-1 text-muted-foreground hover:bg-muted hover:text-foreground"
              >
                <X className="size-4" />
              </button>
            </div>

            {activeUtility === 'overview' && (
              <div className="space-y-3 text-sm">
                <div>
                  <p className="text-xs font-medium text-muted-foreground">Chương hiện tại</p>
                  <p className="mt-0.5 font-semibold">
                    {section ? `Chương ${section.ordering}: ${section.title}` : course.title}
                  </p>
                </div>
                <div>
                  <p className="text-xs font-medium text-muted-foreground">Bài học</p>
                  <p className="mt-0.5 font-semibold">{lesson.title}</p>
                </div>
                {lesson.videoDuration ? (
                  <div>
                    <p className="text-xs font-medium text-muted-foreground">Thời lượng</p>
                    <p className="mt-0.5">{formatDurationLabel(lesson.videoDuration)}</p>
                  </div>
                ) : null}
                {lessonQuizzes.length > 0 && (
                  <div className="border-t pt-3">
                    <p className="mb-2 text-xs font-medium text-muted-foreground">
                      Quiz đi kèm ({lessonQuizzes.length})
                    </p>
                    <div className="space-y-1.5">
                      {lessonQuizzes.map((q) => (
                        <button
                          key={q.id}
                          type="button"
                          onClick={() => setSearchParams({ quiz: q.id })}
                          className="flex w-full items-center justify-between rounded-xl border px-3 py-2 text-left text-xs font-semibold transition-colors hover:bg-muted"
                        >
                          <span className="truncate pr-2">{q.title}</span>
                          <ArrowRight className="size-3.5 shrink-0 text-primary" />
                        </button>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            )}

            {activeUtility === 'notes' && (
              <div className="space-y-4">
                <div className="space-y-2">
                  <div className="flex items-center justify-between text-xs text-muted-foreground">
                    <span>Mốc thời gian: {formatTimestamp(noteTimestamp)}</span>
                    <button
                      type="button"
                      onClick={() =>
                        setNoteTimestamp(Math.floor(videoRef.current?.currentTime ?? 0))
                      }
                      className="font-medium text-primary hover:underline"
                    >
                      Lấy mốc hiện tại
                    </button>
                  </div>
                  <textarea
                    ref={noteInputRef}
                    rows={3}
                    value={noteDraft}
                    onChange={(e) => setNoteDraft(e.target.value)}
                    placeholder="Nhập ghi chú quan trọng cho bài giảng..."
                    className="w-full rounded-xl border bg-background px-3 py-2 text-sm focus:border-primary focus:outline-none"
                  />
                  <div className="flex justify-end">
                    <Button size="sm" onClick={handleSaveNote} disabled={!noteDraft.trim()}>
                      Lưu ghi chú
                    </Button>
                  </div>
                </div>

                {notes.length === 0 ? (
                  <p className="rounded-xl border border-dashed p-4 text-center text-xs text-muted-foreground">
                    Chưa có ghi chú nào cho bài giảng này.
                  </p>
                ) : (
                  <ul className="space-y-2">
                    {notes.map((n) => (
                      <li key={n.id} className="rounded-xl border bg-muted/25 p-3 text-xs">
                        <div className="mb-1 flex items-center justify-between">
                          <button
                            type="button"
                            onClick={() => {
                              if (videoRef.current) {
                                videoRef.current.currentTime = n.timestampSec
                              }
                            }}
                            className="rounded bg-primary-soft px-1.5 py-0.5 font-bold text-primary"
                          >
                            {formatTimestamp(n.timestampSec)}
                          </button>
                          <button
                            type="button"
                            aria-label="Xóa ghi chú"
                            onClick={() => handleDeleteNote(n.id)}
                            className="text-muted-foreground hover:text-danger"
                          >
                            <Trash2 className="size-3.5" />
                          </button>
                        </div>
                        <p className="whitespace-pre-line leading-relaxed text-foreground">
                          {n.content}
                        </p>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            )}

            {activeUtility === 'files' && (
              <div className="space-y-3 text-sm">
                {lesson.documentUrl ? (
                  <a
                    href={lesson.documentUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="flex items-center justify-between rounded-xl border p-3 font-medium transition-colors hover:bg-muted"
                  >
                    <span className="flex items-center gap-2 truncate">
                      <FileText className="size-4 shrink-0 text-primary" />
                      <span className="truncate">Tài liệu bài giảng</span>
                    </span>
                    <ExternalLink className="size-4 shrink-0 text-muted-foreground" />
                  </a>
                ) : null}

                {flashcardDecks.length > 0 ? (
                  <div className="space-y-2">
                    <p className="text-xs font-medium text-muted-foreground">
                      Bộ từ vựng của bài học
                    </p>
                    {flashcardDecks.map((deck) => (
                      <Link
                        key={deck.id}
                        to={`/vocabulary/${deck.id}`}
                        className="flex items-center justify-between rounded-xl border p-3 text-xs font-semibold transition-colors hover:bg-muted"
                      >
                        <span className="flex items-center gap-2 truncate">
                          <Layers className="size-4 shrink-0 text-primary" />
                          <span className="truncate">{deck.title}</span>
                        </span>
                        <span className="shrink-0 text-muted-foreground">{deck.cardCount} thẻ</span>
                      </Link>
                    ))}
                  </div>
                ) : null}

                {!lesson.documentUrl && flashcardDecks.length === 0 && (
                  <p className="rounded-xl border border-dashed p-4 text-center text-xs text-muted-foreground">
                    Bài học này chưa có tài liệu đính kèm.
                  </p>
                )}
              </div>
            )}
          </aside>
        )}

        {/* Far-Right Utility Rail (Coursera Transcript / Notes / Files style) */}
        <nav
          aria-label="Công cụ bài giảng"
          className="hidden w-20 shrink-0 flex-col items-center gap-5 rounded-2xl border bg-surface py-5 shadow-xs md:flex lg:sticky lg:top-[4.75rem]"
        >
          <button
            type="button"
            onClick={() => toggleUtility('overview')}
            className={cn(
              'flex w-16 flex-col items-center gap-1.5 rounded-xl py-2 text-[11px] font-medium transition-colors',
              activeUtility === 'overview'
                ? 'bg-primary-soft font-semibold text-primary'
                : 'text-muted-foreground hover:bg-muted hover:text-foreground',
            )}
          >
            <FileText className="size-5" />
            <span>Nội dung</span>
          </button>

          <button
            type="button"
            onClick={() => toggleUtility('notes')}
            className={cn(
              'flex w-16 flex-col items-center gap-1.5 rounded-xl py-2 text-[11px] font-medium transition-colors',
              activeUtility === 'notes'
                ? 'bg-primary-soft font-semibold text-primary'
                : 'text-muted-foreground hover:bg-muted hover:text-foreground',
            )}
          >
            <SquarePen className="size-5" />
            <span>Ghi chú</span>
          </button>

          <button
            type="button"
            onClick={() => toggleUtility('files')}
            className={cn(
              'flex w-16 flex-col items-center gap-1.5 rounded-xl py-2 text-[11px] font-medium transition-colors',
              activeUtility === 'files'
                ? 'bg-primary-soft font-semibold text-primary'
                : 'text-muted-foreground hover:bg-muted hover:text-foreground',
            )}
          >
            <FolderOpen className="size-5" />
            <span>Tài liệu</span>
          </button>
        </nav>
      </div>
    </div>
  )
}
