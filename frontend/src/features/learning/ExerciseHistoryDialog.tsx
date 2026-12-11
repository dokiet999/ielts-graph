import { Link } from 'react-router-dom'
import { ChevronRight, Clock, RotateCcw } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent } from '@/components/ui/dialog'
import { ErrorState, Skeleton } from '@/components/ui/states'
import { isTestWithBand } from '@/lib/adapters'
import { errorMessage } from '@/lib/api'
import { estimateBand, formatBand } from '@/lib/band'
import { useMySubmissions } from '@/lib/queries'
import type { ExerciseSummary, Submission } from '@/lib/types'
import {
  EXERCISE_TYPE_LABEL,
  formatDateTime,
  formatDuration,
  percent,
  SKILL_LABEL,
} from '@/lib/utils'
import { bandTone } from '@/lib/writing'

function bestSummaryLabel(exercise: ExerciseSummary): string | null {
  if (exercise.bestScore === null) return null
  const isAiBand = exercise.skillType === 'WRITING' || exercise.skillType === 'SPEAKING'
  if (isAiBand) return `Band tốt nhất ${formatBand(exercise.bestScore)}`
  if (isTestWithBand(exercise.exerciseType)) {
    const band = estimateBand(exercise.skillType, exercise.bestScore, exercise.questionCount)
    if (band !== null) {
      return `Band tốt nhất ${formatBand(band)} (${exercise.bestScore}/${exercise.maxScore})`
    }
  }
  return `Điểm cao nhất ${exercise.bestScore}/${exercise.maxScore}`
}

function AttemptResultBadge({ s }: { s: Submission }) {
  const isAiBand = s.skillType === 'WRITING' || s.skillType === 'SPEAKING'
  if (isAiBand) {
    return (
      <Badge
        tone={
          s.status === 'GRADED' ? bandTone(s.score) : s.status === 'FAILED' ? 'danger' : 'info'
        }
      >
        {s.status === 'GRADED'
          ? `Band ${formatBand(s.score)}`
          : s.status === 'FAILED'
            ? 'Lỗi chấm'
            : 'Đang chấm...'}
      </Badge>
    )
  }
  if ((s.exerciseType === 'MOCK_TEST' || s.exerciseType === 'FINAL_TEST') && s.bandScore != null) {
    return (
      <Badge tone={bandTone(s.bandScore)}>
        Band {formatBand(s.bandScore)} · {s.correctCount}/{s.questionCount}
      </Badge>
    )
  }
  const pct = percent(s.correctCount, s.questionCount)
  return (
    <Badge tone={pct >= 80 ? 'success' : pct >= 50 ? 'warning' : 'danger'}>
      {s.correctCount}/{s.questionCount} · {pct}%
    </Badge>
  )
}

function actionLabelFor(s: Submission): string {
  if (s.status === 'PENDING' || s.status === 'GRADING') return 'Xem trạng thái'
  if (s.status === 'FAILED') return 'Xem / Chấm lại'
  return 'Xem chi tiết'
}

export function ExerciseHistoryDialog({
  exercise,
  open,
  onOpenChange,
}: {
  exercise: ExerciseSummary
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const { data, isLoading, error, refetch } = useMySubmissions({ enabled: open })
  const attempts = (data ?? [])
    .filter((s) => s.exerciseId === exercise.id)
    .sort(
      (a, b) =>
        b.attemptNumber - a.attemptNumber ||
        new Date(b.submittedAt).getTime() - new Date(a.submittedAt).getTime(),
    )
  const bestLabel = bestSummaryLabel(exercise)

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent
        title={exercise.title}
        description={`${SKILL_LABEL[exercise.skillType]} · ${EXERCISE_TYPE_LABEL[exercise.exerciseType]} · Đã làm ${exercise.attemptCount} lần`}
        className="max-w-xl"
      >
        {bestLabel && (
          <div className="mb-4 flex items-center justify-between rounded-xl bg-success-soft/60 px-3.5 py-2.5 text-sm">
            <span className="font-medium text-foreground">Thành tích cao nhất</span>
            <Badge tone="success">{bestLabel}</Badge>
          </div>
        )}

        {isLoading ? (
          <div className="space-y-2.5">
            {[1, 2, 3].map((i) => (
              <Skeleton key={i} className="h-14" />
            ))}
          </div>
        ) : error ? (
          <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />
        ) : attempts.length > 0 ? (
          <div className="max-h-[50vh] space-y-2.5 overflow-y-auto pr-1">
            {attempts.map((s) => (
              <Link
                key={s.id}
                to={`/submissions/${s.id}`}
                onClick={() => onOpenChange(false)}
                className="flex items-center justify-between gap-3 rounded-xl border p-3.5 transition-colors hover:bg-muted/50"
              >
                <div className="min-w-0 space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-semibold text-foreground">Lần #{s.attemptNumber}</span>
                    <AttemptResultBadge s={s} />
                  </div>
                  <p className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                    <span>{formatDateTime(s.submittedAt)}</span>
                    <span>·</span>
                    <span className="inline-flex items-center gap-1">
                      <Clock className="size-3" /> {formatDuration(s.timeSpent)}
                    </span>
                  </p>
                </div>
                <span className="inline-flex shrink-0 items-center gap-1 text-xs font-semibold text-primary">
                  {actionLabelFor(s)} <ChevronRight className="size-4" />
                </span>
              </Link>
            ))}
          </div>
        ) : exercise.lastSubmissionId ? (
          <Link
            to={`/submissions/${exercise.lastSubmissionId}`}
            onClick={() => onOpenChange(false)}
            className="flex items-center justify-between gap-3 rounded-xl border p-3.5 transition-colors hover:bg-muted/50"
          >
            <span className="font-medium text-foreground">Xem lần làm gần nhất</span>
            <ChevronRight className="size-4 text-primary" />
          </Link>
        ) : (
          <p className="rounded-xl bg-muted/50 p-4 text-sm text-muted-foreground">
            Chưa tìm thấy chi tiết lịch sử bài làm.
          </p>
        )}

        <div className="mt-5 flex flex-wrap items-center justify-end gap-2 border-t pt-4">
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            Đóng
          </Button>
          <Button asChild>
            <Link to={`/run/${exercise.id}`} onClick={() => onOpenChange(false)}>
              <RotateCcw className="size-4" /> Làm lại
            </Link>
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  )
}
