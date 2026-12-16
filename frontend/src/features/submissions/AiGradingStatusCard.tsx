import { Link } from 'react-router-dom'
import { AlertTriangle, Loader2, RefreshCw, RotateCcw } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { errorMessage } from '@/lib/api'
import { useRetrySubmissionGrading } from '@/lib/queries'
import type { SubmissionDetail } from '@/lib/types'

function failedExplanation(code: string | null | undefined): string {
  switch (code) {
    case 'LLM_QUOTA_EXHAUSTED':
    case 'LLM_API_KEY_INVALID':
      return 'Hệ thống chấm AI hiện đã hết hạn mức (API key quota). Bài làm của bạn đã được lưu an toàn và không bị trừ lượt làm. Bạn có thể bấm "Chấm lại bài này" sau khi quản trị viên bổ sung hạn mức, hoặc chờ giảng viên chấm trực tiếp.'
    case 'AUDIO_TOO_SHORT':
      return 'Bản ghi âm quá ngắn hoặc không nhận diện đủ giọng nói (cần tối thiểu 10 từ). Lượt làm đã được hoàn lại, vui lòng ghi âm và nộp lại.'
    case 'AUDIO_STORAGE_FAILED':
      return 'Hệ thống chưa lưu được tệp âm thanh. Lượt làm đã được hoàn lại, vui lòng ghi âm và nộp lại.'
    case 'ASR_UNAVAILABLE':
    case 'ASR_TIMEOUT':
      return 'Dịch vụ nhận diện giọng nói tạm thời gián đoạn. Bài nói của bạn đã được lưu và không bị trừ lượt, bạn có thể bấm "Chấm lại bài này".'
    default:
      return 'Hệ thống AI tạm thời quá tải hoặc phản hồi chậm. Bài làm của bạn đã được lưu an toàn và không bị trừ lượt.'
  }
}

export function AiGradingStatusCard({ sub }: { sub: SubmissionDetail }) {
  const retryMutation = useRetrySubmissionGrading()

  if (sub.status === 'PENDING' || sub.status === 'GRADING') {
    const isSpeaking = sub.skillType === 'SPEAKING'
    const attempts = sub.gradingAttempts ?? 0
    return (
      <div
        role="status"
        aria-live="polite"
        className="mt-6 flex flex-col items-center rounded-2xl border bg-surface p-8 text-center shadow-sm"
      >
        <Loader2 className="size-9 animate-spin text-primary" />
        <h2 className="mt-4 text-lg font-semibold">
          {isSpeaking ? 'AI đang chấm bài nói của bạn...' : 'AI đang chấm bài của bạn...'}
        </h2>
        <p className="mt-2 max-w-lg text-sm text-muted-foreground">
          {isSpeaking
            ? 'Hệ thống đang chuyển giọng nói thành văn bản và chấm điểm theo 4 tiêu chí IELTS. Trang sẽ tự động cập nhật sau vài giây.'
            : 'Hệ thống đang phân tích bài viết và chấm điểm theo 4 tiêu chí IELTS. Trang sẽ tự động cập nhật sau vài giây.'}
        </p>
        <p className="mt-1 text-xs text-muted-foreground">
          Bạn có thể thoát ra học tiếp nội dung khác — chuông thông báo sẽ báo ngay khi có điểm.
        </p>
        {(attempts > 1 || sub.gradingErrorCode) && (
          <p className="mt-4 rounded-xl bg-warning-soft px-3.5 py-2 text-xs font-medium text-warning">
            Hệ thống AI đang bận, đang tự động thử chấm lại (lần {Math.max(1, attempts)})...
          </p>
        )}
      </div>
    )
  }

  if (sub.status === 'FAILED') {
    const code = sub.gradingErrorCode ?? sub.aiFeedback ?? 'GRADING_FAILED'
    const canRetryInPlace = code !== 'AUDIO_TOO_SHORT' && code !== 'AUDIO_STORAGE_FAILED'
    return (
      <div
        role="alert"
        className="mt-6 rounded-2xl border border-danger/30 bg-danger-soft/60 p-6"
      >
        <div className="flex items-start gap-3">
          <AlertTriangle className="mt-0.5 size-5 shrink-0 text-danger" />
          <div className="min-w-0 flex-1 space-y-2">
            <h2 className="font-semibold text-danger">Chấm bài tự động chưa hoàn tất</h2>
            <p className="text-sm leading-relaxed text-foreground/90">{failedExplanation(code)}</p>
            {retryMutation.error && (
              <p className="text-sm font-medium text-danger">{errorMessage(retryMutation.error)}</p>
            )}
            <div className="flex flex-wrap gap-2 pt-2">
              {canRetryInPlace && (
                <Button
                  type="button"
                  size="sm"
                  loading={retryMutation.isPending}
                  onClick={() => retryMutation.mutate(sub.id)}
                >
                  <RefreshCw className="size-4" /> Chấm lại bài này
                </Button>
              )}
              <Button variant="outline" size="sm" asChild>
                <Link to={`/run/${sub.exerciseId}`}>
                  <RotateCcw className="size-4" /> Làm lại bài mới
                </Link>
              </Button>
            </div>
          </div>
        </div>
      </div>
    )
  }

  return null
}
