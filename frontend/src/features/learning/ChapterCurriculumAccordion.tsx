import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  FileText,
  Lightbulb,
  PlayCircle,
} from 'lucide-react'
import type { CourseDetail, LessonSummary } from '@/lib/types'
import { cn } from '@/lib/utils'

const LESSON_ICON: Record<LessonSummary['lessonType'], typeof PlayCircle> = {
  VIDEO: PlayCircle,
  DOCUMENT: FileText,
  TEXT: FileText,
}

function formatChapterHeading(ordering: number, title: string): string {
  const trimmed = title.trim()
  if (/^chương\b/i.test(trimmed)) {
    return trimmed.toUpperCase()
  }
  return `CHƯƠNG ${ordering}. ${trimmed.toUpperCase()}`
}

function CompletionIndicator({
  completed,
  label,
}: {
  completed: boolean
  label: string
}) {
  if (completed) {
    return (
      <CheckCircle2
        className="size-5 shrink-0 fill-success text-white"
        aria-label={`${label}: Đã hoàn thành`}
      />
    )
  }
  return (
    <span
      className="size-5 shrink-0 rounded-full border-2 border-muted-foreground/30 bg-surface"
      aria-label={`${label}: Chưa hoàn thành`}
    />
  )
}

export interface ActiveCurriculumItem {
  type: 'lesson' | 'quiz'
  id: string
}

export function ChapterCurriculumAccordion({
  course,
  activeSectionId,
  activeItem,
  compact = false,
}: {
  course: CourseDetail
  activeSectionId: string
  activeItem?: ActiveCurriculumItem
  compact?: boolean
}) {
  const sections = [...course.sections].sort((a, b) => a.ordering - b.ordering)
  const [openIds, setOpenIds] = useState<Record<string, boolean>>(() => ({
    [activeSectionId]: true,
  }))
  const [prevActiveSectionId, setPrevActiveSectionId] = useState(activeSectionId)

  if (prevActiveSectionId !== activeSectionId) {
    setPrevActiveSectionId(activeSectionId)
    setOpenIds((prev) => ({ ...prev, [activeSectionId]: true }))
  }

  const toggleSection = (sectionId: string) => {
    setOpenIds((prev) => ({ ...prev, [sectionId]: !prev[sectionId] }))
  }

  return (
    <div className="space-y-3">
      {sections.map((section) => {
        const isOpen = Boolean(openIds[section.id])
        const lessons = [...section.lessons].sort((a, b) => a.ordering - b.ordering)

        return (
          <div
            key={section.id}
            className="overflow-hidden rounded-2xl border bg-surface shadow-xs transition-shadow"
          >
            <button
              type="button"
              onClick={() => toggleSection(section.id)}
              aria-expanded={isOpen}
              className={cn(
                'flex w-full items-center justify-between gap-3 text-left transition-colors hover:bg-muted/40',
                compact ? 'px-4 py-3.5' : 'px-5 py-4',
              )}
            >
              <span
                className={cn(
                  'font-bold tracking-tight text-foreground',
                  compact ? 'text-xs sm:text-sm' : 'text-sm sm:text-[15px]',
                )}
              >
                {formatChapterHeading(section.ordering, section.title)}
              </span>

              <span className="flex shrink-0 items-center gap-2 text-xs font-medium text-muted-foreground sm:text-sm">
                <span>{lessons.length} bài học</span>
                {isOpen ? <ChevronUp className="size-4" /> : <ChevronDown className="size-4" />}
              </span>
            </button>

            {isOpen && (
              <div className={cn('border-t', compact ? 'px-3 py-2.5' : 'px-5 py-3')}>
                {lessons.length === 0 ? (
                  <p className="py-2 text-sm text-muted-foreground">
                    Chương này chưa có bài học nào.
                  </p>
                ) : (
                  <ul className="space-y-1">
                    {lessons.map((lesson) => {
                      const LessonIcon = LESSON_ICON[lesson.lessonType]
                      const isLessonActive =
                        activeItem?.type === 'lesson' && activeItem.id === lesson.id
                      const quizzes = lesson.exercises ?? []

                      return (
                        <li key={lesson.id} className="space-y-1">
                          <Link
                            to={`/learn/${course.id}/${section.id}/lessons/${lesson.id}`}
                            className={cn(
                              'group flex items-center gap-3 rounded-xl px-2.5 py-2.5 text-sm transition-colors',
                              isLessonActive
                                ? 'bg-primary-soft/60 font-semibold text-foreground'
                                : 'text-muted-foreground hover:bg-muted/60 hover:text-foreground',
                            )}
                          >
                            <CompletionIndicator
                              completed={Boolean(lesson.completed)}
                              label={lesson.title}
                            />
                            <LessonIcon
                              className={cn(
                                'size-5 shrink-0',
                                isLessonActive
                                  ? 'text-primary'
                                  : 'text-foreground/70 group-hover:text-foreground',
                              )}
                            />
                            <span className="min-w-0 flex-1 leading-snug">{lesson.title}</span>
                            {!compact && lesson.videoDuration ? (
                              <span className="shrink-0 text-xs text-muted-foreground">
                                {Math.max(1, Math.round(lesson.videoDuration / 60))} phút
                              </span>
                            ) : null}
                          </Link>

                          {quizzes.map((quiz) => {
                            const isQuizActive =
                              activeItem?.type === 'quiz' && activeItem.id === quiz.id
                            const quizDone = quiz.attemptCount > 0

                            return (
                              <Link
                                key={quiz.id}
                                to={`/learn/${course.id}/${section.id}/lessons/${lesson.id}?quiz=${quiz.id}`}
                                className={cn(
                                  'group flex items-center gap-3 rounded-xl px-2.5 py-2.5 text-sm transition-colors',
                                  isQuizActive
                                    ? 'bg-primary-soft/60 font-semibold text-foreground'
                                    : 'text-muted-foreground hover:bg-muted/60 hover:text-foreground',
                                )}
                              >
                                <CompletionIndicator completed={quizDone} label={quiz.title} />
                                <Lightbulb
                                  className={cn(
                                    'size-5 shrink-0',
                                    isQuizActive
                                      ? 'text-primary'
                                      : 'text-amber-500/80 group-hover:text-amber-500',
                                  )}
                                />
                                <span className="min-w-0 flex-1 leading-snug">{quiz.title}</span>
                                {quiz.bestScore !== null && (
                                  <span className="shrink-0 rounded-full bg-success-soft px-2 py-0.5 text-xs font-medium text-success">
                                    {quiz.bestScore}/{quiz.maxScore}
                                  </span>
                                )}
                              </Link>
                            )
                          })}
                        </li>
                      )
                    })}
                  </ul>
                )}
              </div>
            )}
          </div>
        )
      })}
    </div>
  )
}
