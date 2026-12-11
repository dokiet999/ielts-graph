import { Link } from 'react-router-dom'
import {
  ArrowLeft,
  Clock,
  History,
  Info,
  Lightbulb,
  PenLine,
  RotateCcw,
  TriangleAlert,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { AskAssistantButton } from '@/features/chat/AskAssistantButton'
import { AttemptDiagnosis } from '@/features/diagnosis/DiagnosisPanel'
import { formatBand } from '@/lib/band'
import { segmentText } from '@/lib/highlight'
import type { SubmissionDetail, WritingCriterion, WritingFeedback } from '@/lib/types'
import { EXERCISE_TYPE_LABEL, formatDateTime, formatDuration, SKILL_LABEL } from '@/lib/utils'
import {
  AI_DISCLAIMER,
  bandTone,
  CRITERION_LABEL,
  countWords,
  errorLabel,
  evidenceHighlights,
} from '@/lib/writing'
import { useWritingResultsStore } from '@/stores/writingResults'
import { AiGradingStatusCard } from './AiGradingStatusCard'
import { ExercisePager } from './ExercisePager'
import { RecommendedPractice } from './RecommendedPractice'
import { TeacherFeedbackCard } from './TeacherFeedbackCard'

function BandBadge({ band }: { band: number }) {
  return (
    <Badge
      tone={bandTone(band)}
      className="shrink-0 whitespace-nowrap px-2.5 py-1 text-sm font-bold"
    >
      Band {formatBand(band)}
    </Badge>
  )
}

function CriterionCard({ criterion }: { criterion: WritingCriterion }) {
  const label = CRITERION_LABEL[criterion.id]
  return (
    <article className="card p-5" aria-label={label.name}>
      <div className="flex items-start justify-between gap-3">
        <div>
          <h3 className="font-semibold">{label.name}</h3>
          <p className="text-sm text-muted-foreground">{label.hint}</p>
        </div>
        <BandBadge band={criterion.band} />
      </div>
      {criterion.comment && <p className="mt-3 text-sm leading-relaxed">{criterion.comment}</p>}
      {criterion.evidence.length > 0 && (
        <ul className="mt-4 space-y-3">
          {criterion.evidence.map((e, i) => (
            <li key={i} className="rounded-xl bg-muted/60 p-3 text-sm">
              <div className="flex flex-wrap items-center gap-2">
                <Badge tone="warning">{errorLabel(e.errorType)}</Badge>
                <span className="text-xs text-muted-foreground">{e.errorType}</span>
              </div>
              <blockquote className="mt-2 border-l-2 border-warning pl-3 italic">
                “{e.quote}”
              </blockquote>
              {e.suggestion && <p className="mt-2 text-muted-foreground">{e.suggestion}</p>}
            </li>
          ))}
        </ul>
      )}
    </article>
  )
}

function EssayWithEvidence({
  essay,
  feedback,
}: {
  essay: string
  feedback: WritingFeedback | null
}) {
  const evidence = feedback?.criteria.flatMap((c) => c.evidence) ?? []
  const segments = segmentText(essay, evidenceHighlights(essay, evidence))
  return (
    <p className="whitespace-pre-wrap leading-relaxed">
      {segments.map((seg, i) =>
        seg.highlight ? (
          <mark
            key={i}
            className="rounded bg-warning-soft px-0.5 text-foreground"
            title={errorLabel(evidence[Number(seg.highlight.id.slice(2))].errorType)}
          >
            {seg.text}
          </mark>
        ) : (
          <span key={i}>{seg.text}</span>
        ),
      )}
    </p>
  )
}

/** Result of a graded Writing essay: band per criterion, overall band, comments and evidence. */
export function WritingResultPage({ sub }: { sub: SubmissionDetail }) {
  // The detail endpoint may not return the structured feedback: use what was kept after grading.
  const cached = useWritingResultsStore((s) => s.results[sub.id])
  const feedback = sub.writingFeedback ?? cached ?? null
  const essay = sub.essayText ?? ''
  const ex = sub.exercise
  const isGraded = sub.status === 'GRADED'
  const overall = sub.teacherScore ?? feedback?.overallBand ?? sub.score
  const listTab =
    ex.exerciseType === 'FINAL_TEST'
      ? 'final-test'
      : ex.exerciseType === 'MOCK_TEST'
        ? 'mock-tests'
        : 'exercises'
  const backTo =
    ex.courseId && ex.sectionId ? `/learn/${ex.courseId}/${ex.sectionId}/${listTab}` : '/history'

  return (
    <div>
      <Button variant="ghost" size="sm" asChild className="-ml-3 mb-4">
        <Link to={backTo}>
          <ArrowLeft /> Quay lại
        </Link>
      </Button>

      <div className="card overflow-hidden">
        <div className="border-b bg-primary-soft/50 p-6">
          <div className="flex flex-wrap gap-2">
            <Badge tone="info">{SKILL_LABEL[sub.skillType]}</Badge>
            <Badge>{EXERCISE_TYPE_LABEL[sub.exerciseType]}</Badge>
            <Badge>Lần làm thứ {sub.attemptNumber}</Badge>
          </div>
          <h1 className="mt-3 text-2xl font-bold tracking-tight">{sub.exerciseTitle}</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Nộp lúc {formatDateTime(sub.submittedAt)}
          </p>
        </div>
        {isGraded ? (
          <div className="grid gap-6 p-6 md:grid-cols-[auto_1fr]">
            <div className="flex flex-col items-center justify-center rounded-2xl bg-muted/60 px-10 py-6 text-center">
              <p className="text-sm text-muted-foreground">Band tổng</p>
              <p
                className="mt-1 text-5xl font-bold tabular-nums"
                aria-label={`Band tổng ${formatBand(overall)}`}
              >
                {formatBand(overall)}
              </p>
              <p className="mt-2 flex items-center gap-1.5 text-xs text-muted-foreground">
                <Clock className="size-3.5" /> {formatDuration(sub.timeSpent)} · {countWords(essay)}{' '}
                từ
              </p>
            </div>
            <div>
              {feedback?.summary ? (
                <>
                  <h2 className="font-semibold">Nhận xét chung</h2>
                  <p className="mt-2 leading-relaxed">{feedback.summary}</p>
                </>
              ) : (
                <p className="text-sm text-muted-foreground">
                  Nhận xét chi tiết theo từng tiêu chí chỉ xem được ngay sau khi chấm bài, nên lần
                  mở lại này chỉ hiển thị band tổng và bài viết của bạn.
                </p>
              )}
              {feedback?.outOfCalibrationRange && (
                <p className="mt-4 flex items-start gap-2 rounded-xl bg-warning-soft px-3 py-2 text-sm text-warning">
                  <TriangleAlert className="mt-0.5 size-4 shrink-0" />
                  Band này nằm ngoài vùng 4–8 mà AI được hiệu chuẩn, nên có thể kém chính xác hơn.
                </p>
              )}
            </div>
          </div>
        ) : (
          <div className="flex flex-wrap items-center gap-4 px-6 py-4 text-sm text-muted-foreground">
            <span className="inline-flex items-center gap-1.5">
              <Clock className="size-4" /> {formatDuration(sub.timeSpent)} · {countWords(essay)} từ
            </span>
          </div>
        )}
      </div>

      {!isGraded && <AiGradingStatusCard sub={sub} />}

      {isGraded && (
        <p
          role="note"
          className="mt-4 flex items-start gap-2 rounded-xl bg-info-soft px-4 py-3 text-sm text-info"
        >
          <Info className="mt-0.5 size-4 shrink-0" /> {AI_DISCLAIMER}
        </p>
      )}

      <TeacherFeedbackCard sub={sub} />

      {isGraded && (
        <>
          <div className="mt-6 flex flex-wrap items-center justify-between gap-3 rounded-xl bg-primary-soft/50 px-4 py-3">
            <p className="text-sm">
              Chưa rõ vì sao được band này, hay nên sửa gì trước? Hỏi trợ lý về bài này.
            </p>
            <AskAssistantButton type="SUBMISSION" id={sub.id} label={sub.exerciseTitle} />
          </div>

          <AttemptDiagnosis submissionId={sub.id} />

          {feedback && feedback.criteria.length > 0 && (
            <>
              <h2 className="mb-4 mt-10 text-xl font-semibold">Điểm theo tiêu chí</h2>
              <div className="grid gap-4 md:grid-cols-2">
                {feedback.criteria.map((c) => (
                  <CriterionCard key={c.id} criterion={c} />
                ))}
              </div>
            </>
          )}

          {feedback && feedback.improvements.length > 0 && (
            <>
              <h2 className="mb-4 mt-10 flex items-center gap-2 text-xl font-semibold">
                <Lightbulb className="size-5 text-warning" /> Cần cải thiện
              </h2>
              <ul className="card list-disc space-y-2 py-5 pl-9 pr-5 text-sm leading-relaxed">
                {feedback.improvements.map((item, i) => (
                  <li key={i}>{item}</li>
                ))}
              </ul>
            </>
          )}

          <RecommendedPractice
            skill="SKILL_W"
            criteria={feedback && feedback.criteria.length > 0 ? feedback.criteria : null}
            overallBand={overall}
          />
        </>
      )}

      {essay && (
        <>
          <h2 className="mb-4 mt-10 flex items-center gap-2 text-xl font-semibold">
            <PenLine className="size-5" /> Bài viết của bạn
          </h2>
          <div className="card p-5">
            <EssayWithEvidence essay={essay} feedback={feedback} />
          </div>
        </>
      )}

      <div className="mt-8 flex flex-wrap gap-3">
        <Button asChild>
          <Link to={`/run/${sub.exerciseId}`}>
            <RotateCcw /> Làm lại
          </Link>
        </Button>
        <Button variant="outline" asChild>
          <Link to="/history">
            <History /> Lịch sử làm bài
          </Link>
        </Button>
      </div>

      <ExercisePager
        sectionId={ex.sectionId}
        exerciseId={sub.exerciseId}
        exerciseType={sub.exerciseType}
      />
    </div>
  )
}
