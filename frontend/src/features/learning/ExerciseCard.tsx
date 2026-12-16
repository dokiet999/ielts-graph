import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  ArrowRight,
  CalendarClock,
  CheckCircle2,
  Circle,
  CornerDownRight,
  History,
  Loader,
  Timer,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { isTestWithBand } from '@/lib/adapters'
import { estimateBand, formatBand } from '@/lib/band'
import type { ExerciseSummary } from '@/lib/types'
import { EXERCISE_TYPE_LABEL, formatDateTime, SKILL_LABEL } from '@/lib/utils'
import { answeredCount, useSessionStore } from '@/stores/session'
import { ExerciseHistoryDialog } from './ExerciseHistoryDialog'
import { exerciseStatus } from './exerciseStatus'

const ICON = {
  done: <CheckCircle2 className="size-5 fill-success text-white" aria-label="Đã hoàn thành" />,
  'in-progress': <Loader className="size-5 text-info" aria-label="Đang làm" />,
  todo: <Circle className="size-5 text-muted-foreground/60" aria-label="Chưa làm" />,
}

export function ExerciseCard({ exercise }: { exercise: ExerciseSummary }) {
  const session = useSessionStore((s) => s.sessions[exercise.id])
  const status = exerciseStatus(exercise, session)
  const answered = answeredCount(session)
  const [historyOpen, setHistoryOpen] = useState(false)
  const isAiBand = exercise.skillType === 'WRITING' || exercise.skillType === 'SPEAKING'
  const mockBand =
    isTestWithBand(exercise.exerciseType) && exercise.bestScore !== null
      ? isAiBand
        ? exercise.bestScore
        : estimateBand(exercise.skillType, exercise.bestScore, exercise.questionCount)
      : null

  const cardBody = (
    <>
      <div className="flex items-center gap-2 text-sm text-muted-foreground">
        {ICON[status]}
        <span>{SKILL_LABEL[exercise.skillType]}</span>
        <span>·</span>
        <span>{EXERCISE_TYPE_LABEL[exercise.exerciseType]}</span>
      </div>
      <p className="font-medium leading-snug group-hover:text-primary">{exercise.title}</p>
      {exercise.lessonTitle && (
        <p className="flex items-center gap-1.5 text-sm text-muted-foreground">
          <CornerDownRight className="size-4 shrink-0" /> {exercise.lessonTitle}
        </p>
      )}
      <div className="mt-auto flex flex-wrap items-center gap-2 pt-2">
        {exercise.bestScore !== null && (
          <Badge tone="success">
            {isAiBand
              ? `Band tốt nhất ${formatBand(exercise.bestScore)}`
              : mockBand !== null
                ? `Band tốt nhất ${formatBand(mockBand)} (${exercise.bestScore}/${exercise.maxScore})`
                : `Best score ${exercise.bestScore}/${exercise.maxScore}`}
          </Badge>
        )}
        {status === 'done' && (
          <Badge tone="neutral">
            <History className="size-3.5" /> {exercise.attemptCount} lần làm · Xem lịch sử
          </Badge>
        )}
        {status === 'in-progress' && (
          <>
            <Badge tone="info">
              {exercise.skillType === 'WRITING'
                ? 'Đang viết dở'
                : exercise.skillType === 'SPEAKING'
                  ? 'Đang luyện nói'
                  : `Đang làm ${answered}/${exercise.questionCount}`}
            </Badge>
            <Badge tone="primary" className="font-semibold">
              Vào làm tiếp <ArrowRight className="size-3.5" />
            </Badge>
          </>
        )}
        {exercise.bestScore === null && status === 'todo' && (
          <Badge>
            {exercise.skillType === 'WRITING'
              ? 'Bài luận'
              : exercise.skillType === 'SPEAKING'
                ? 'Bài nói'
                : `${exercise.questionCount} câu hỏi`}
          </Badge>
        )}
        {exercise.timeLimit && (
          <Badge>
            <Timer /> {Math.round(exercise.timeLimit / 60)} phút
          </Badge>
        )}
        {exercise.dueAt && (() => {
          const dueMs = new Date(exercise.dueAt).getTime()
          const diffMs = dueMs - Date.now()
          const overdue = diffMs < 0 && status !== 'done'
          const urgent = diffMs >= 0 && diffMs <= 24 * 60 * 60 * 1000 && status !== 'done'
          const tone = overdue ? 'danger' : urgent ? 'warning' : 'neutral'
          return (
            <Badge tone={tone}>
              <CalendarClock /> {overdue ? 'Quá hạn: ' : 'Hạn nộp: '}
              {formatDateTime(exercise.dueAt)}
            </Badge>
          )
        })()}
      </div>
    </>
  )

  if (status === 'done') {
    return (
      <>
        <button
          type="button"
          onClick={() => setHistoryOpen(true)}
          className="card group flex w-full cursor-pointer flex-col gap-2 p-5 text-left transition-shadow hover:shadow-md"
        >
          {cardBody}
        </button>
        {historyOpen && (
          <ExerciseHistoryDialog
            exercise={exercise}
            open={historyOpen}
            onOpenChange={setHistoryOpen}
          />
        )}
      </>
    )
  }

  return (
    <Link
      to={`/run/${exercise.id}`}
      className="card group flex flex-col gap-2 p-5 transition-shadow hover:shadow-md"
    >
      {cardBody}
    </Link>
  )
}
