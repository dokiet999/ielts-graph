import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  Activity,
  ArrowLeft,
  ChevronDown,
  History,
  Info,
  ListChecks,
  Mic,
  RotateCcw,
  TriangleAlert,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { AskAssistantButton } from '@/features/chat/AskAssistantButton'
import { AttemptDiagnosisSummary } from '@/features/diagnosis/DiagnosisPanel'
import { formatBand } from '@/lib/band'
import { segmentText } from '@/lib/highlight'
import {
  AI_DISCLAIMER_SHORT,
  bandTone,
  SPEAKING_CRITERIA_LABELS,
  SPEAKING_CRITERION_SHORT,
  speakingErrorLabel,
  speakingEvidenceHighlights,
  speakingPartInfo,
} from '@/lib/speaking'
import type {
  PronunciationSource,
  SpeakingCriterion,
  SpeakingFeatures,
  SpeakingFeedback,
  SpeakingPronunciation,
  SubmissionDetail,
} from '@/lib/types'
import { cn, EXERCISE_TYPE_LABEL, formatDateTime, formatDuration, SKILL_LABEL } from '@/lib/utils'
import { countWords } from '@/lib/writing'
import { useSpeakingResultsStore } from '@/stores/speakingResults'
import { AiGradingStatusCard } from './AiGradingStatusCard'
import { ExercisePager } from './ExercisePager'
import { Improvements } from './Improvements'
import { RecommendedPractice } from './RecommendedPractice'
import { SubmissionAudioPlayer } from './SubmissionAudioPlayer'
import { TeacherFeedbackCard } from './TeacherFeedbackCard'

/** Where the pronunciation scores come from: an AI estimate must not look like a measurement. */
const PRONUNCIATION_SOURCE_NOTE: Record<PronunciationSource, string> = {
  gemini: 'AI ước lượng từ bản ghi âm, không phải phép đo âm học.',
}

const TONE_TEXT = { success: 'text-success', warning: 'text-warning', danger: 'text-danger' }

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

/** The four criterion bands on one row, next to the overall band. */
function BandRow({ criteria }: { criteria: SpeakingCriterion[] }) {
  return (
    <ul className="grid min-w-64 flex-1 grid-cols-4 gap-2" aria-label="Band theo tiêu chí">
      {criteria.map((c) => (
        <li
          key={c.id}
          className="rounded-xl bg-muted/60 px-2 py-2 text-center"
          title={SPEAKING_CRITERIA_LABELS[c.id].name}
          aria-label={`${SPEAKING_CRITERIA_LABELS[c.id].name}: band ${formatBand(c.band)}`}
        >
          <p className="text-xs font-medium text-muted-foreground">
            {SPEAKING_CRITERION_SHORT[c.id]}
          </p>
          <p className={cn('text-xl font-bold tabular-nums', TONE_TEXT[bandTone(c.band)])}>
            {formatBand(c.band)}
          </p>
        </li>
      ))}
    </ul>
  )
}

/** Band and one comment; the errors of the criterion open on demand. */
function CriterionCard({ criterion }: { criterion: SpeakingCriterion }) {
  const [open, setOpen] = useState(false)
  const label = SPEAKING_CRITERIA_LABELS[criterion.id]
  const count = criterion.evidence.length
  return (
    <article className="card p-4" aria-label={label.name}>
      <div className="flex items-start justify-between gap-3">
        <h3 className="font-semibold" title={label.hint}>
          {label.name}
        </h3>
        <BandBadge band={criterion.band} />
      </div>
      {criterion.comment && (
        <p className="mt-2 text-sm leading-relaxed text-muted-foreground">{criterion.comment}</p>
      )}
      {count > 0 && (
        <>
          <button
            type="button"
            aria-expanded={open}
            onClick={() => setOpen((v) => !v)}
            className="mt-3 inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline"
          >
            <ChevronDown className={cn('size-4 transition-transform', open && 'rotate-180')} />
            {open ? 'Ẩn lỗi' : `Xem ${count} lỗi`}
          </button>
          {open && (
            <ul className="mt-3 space-y-2">
              {criterion.evidence.map((e, i) => (
                <li key={i} className="rounded-xl bg-muted/60 p-3 text-sm">
                  <p className="font-medium">{speakingErrorLabel(e.errorType)}</p>
                  <p className="mt-1 italic">“{e.quote}”</p>
                  {e.suggestion && <p className="mt-1 text-muted-foreground">{e.suggestion}</p>}
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </article>
  )
}

function Stat({ label, value, title }: { label: string; value: string; title?: string }) {
  return (
    <div className="rounded-xl bg-muted/60 px-3 py-2" title={title}>
      <p className="text-xs text-muted-foreground">{label}</p>
      <p className="font-semibold tabular-nums">{value}</p>
    </div>
  )
}

/** Speech rate, pauses and pronunciation scores in one card. */
function SpeechMetrics({
  features,
  pronunciation,
}: {
  features: SpeakingFeatures | null
  pronunciation: SpeakingPronunciation | null
}) {
  if (!features && !pronunciation) return null
  return (
    <div className="card space-y-4 p-5">
      <h3 className="flex items-center gap-2 font-semibold">
        <Activity className="size-4 text-primary" /> Số đo bài nói
      </h3>
      {features && (
        <section aria-label="Chỉ số giọng nói">
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
            <Stat label="Tốc độ nói" value={`${features.speechRateWpm.toFixed(1)} WPM`} />
            <Stat label="Số lần ngừng" value={String(features.pauseCount)} />
            <Stat label="Tổng thời gian ngừng" value={`${features.totalPauseSec.toFixed(1)}s`} />
            <Stat label="Ngừng dài nhất" value={`${features.longestPauseSec.toFixed(1)}s`} />
          </div>
        </section>
      )}
      {pronunciation && (
        <section aria-label="Đánh giá phát âm">
          <p className="mb-2 text-xs text-muted-foreground">
            Phát âm (thang 100)
            {pronunciation.source && <> · {PRONUNCIATION_SOURCE_NOTE[pronunciation.source]}</>}
          </p>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
            <Stat label="Độ chính xác" title="Accuracy" value={pronunciation.accuracy.toFixed(1)} />
            <Stat label="Độ trôi chảy" title="Fluency" value={pronunciation.fluency.toFixed(1)} />
            {pronunciation.completeness !== null && (
              <Stat
                label="Độ đầy đủ"
                title="Completeness"
                value={pronunciation.completeness.toFixed(1)}
              />
            )}
            {pronunciation.prosody !== null && (
              <Stat label="Ngữ điệu" title="Prosody" value={pronunciation.prosody.toFixed(1)} />
            )}
          </div>
        </section>
      )}
    </div>
  )
}

/** The transcript with each error highlighted; a highlight opens its error and fix below. */
function TranscriptWithEvidence({
  transcript,
  feedback,
}: {
  transcript: string
  feedback: SpeakingFeedback | null
}) {
  const [active, setActive] = useState<number | null>(null)
  const evidence = feedback?.criteria.flatMap((c) => c.evidence) ?? []
  const highlights = speakingEvidenceHighlights(transcript, evidence)
  const segments = segmentText(transcript, highlights)
  const selected = active === null ? null : evidence[active]
  const toggle = (index: number) => setActive((v) => (v === index ? null : index))
  return (
    <>
      {highlights.length > 0 && (
        <p className="mb-3 text-xs text-muted-foreground">
          Bấm vào phần tô màu để xem lỗi và cách sửa.
        </p>
      )}
      <p className="whitespace-pre-wrap leading-relaxed">
        {segments.map((seg, i) => {
          if (!seg.highlight) return <span key={i}>{seg.text}</span>
          const index = Number(seg.highlight.id.slice(2))
          return (
            <mark
              key={i}
              role="button"
              tabIndex={0}
              aria-pressed={active === index}
              className={cn(
                'cursor-pointer rounded bg-warning-soft px-0.5 text-foreground',
                active === index && 'ring-2 ring-warning',
              )}
              title={speakingErrorLabel(evidence[index].errorType)}
              onClick={() => toggle(index)}
              onKeyDown={(event) => {
                if (event.key === 'Enter' || event.key === ' ') {
                  event.preventDefault()
                  toggle(index)
                }
              }}
            >
              {seg.text}
            </mark>
          )
        })}
      </p>
      {selected && (
        <div role="status" className="mt-4 rounded-xl bg-warning-soft/60 p-3 text-sm">
          <p className="font-medium">{speakingErrorLabel(selected.errorType)}</p>
          {selected.suggestion && <p className="mt-1">{selected.suggestion}</p>}
        </div>
      )}
    </>
  )
}

/** Result of a graded Speaking answer: band per criterion, overall band, comments and evidence. */
export function SpeakingResultPage({ sub }: { sub: SubmissionDetail }) {
  const cached = useSpeakingResultsStore((s) => s.results[sub.id])
  const feedback = sub.speakingFeedback ?? cached ?? null
  const transcript = sub.transcript || feedback?.transcript || ''
  const ex = sub.exercise
  // Grading runs in the background: until it is done there is no band or comment to show
  const isGraded = sub.status === 'GRADED'
  const overall = sub.teacherScore ?? feedback?.overallBand ?? sub.score
  const criteria = feedback?.criteria ?? []
  const partInfo = speakingPartInfo(feedback?.part)
  const wordCount = feedback?.features?.wordCount ?? countWords(transcript)
  const listTab =
    ex.exerciseType === 'FINAL_TEST'
      ? 'final-test'
      : ex.exerciseType === 'MOCK_TEST'
        ? 'mock-tests'
        : 'exercises'
  const backTo =
    ex.courseId && ex.sectionId ? `/learn/${ex.courseId}/${ex.sectionId}/${listTab}` : '/history'
  const meta = [
    SKILL_LABEL[sub.skillType],
    partInfo.name,
    EXERCISE_TYPE_LABEL[sub.exerciseType],
    `Lần ${sub.attemptNumber}`,
    `Nộp ${formatDateTime(sub.submittedAt)}`,
    formatDuration(sub.timeSpent),
    ...(wordCount > 0 ? [`${wordCount} từ`] : []),
  ]

  return (
    <div>
      <Button variant="ghost" size="sm" asChild className="-ml-3 mb-4">
        <Link to={backTo}>
          <ArrowLeft /> Quay lại
        </Link>
      </Button>

      <div className="card p-6">
        <h1 className="text-2xl font-bold tracking-tight">{sub.exerciseTitle}</h1>
        <p className="mt-1 text-sm text-muted-foreground">{meta.join(' · ')}</p>

        {isGraded && (
          <>
            <div className="mt-5 flex flex-wrap items-center gap-5">
              <div className="rounded-2xl bg-primary-soft/60 px-6 py-3 text-center">
                <p className="text-xs text-muted-foreground">Band tổng</p>
                <p
                  className="text-4xl font-bold tabular-nums"
                  aria-label={`Band tổng ${formatBand(overall)}`}
                >
                  {formatBand(overall)}
                </p>
              </div>
              {criteria.length > 0 && <BandRow criteria={criteria} />}
            </div>

            {feedback?.summary ? (
              <p className="mt-5 leading-relaxed">{feedback.summary}</p>
            ) : (
              <p className="mt-5 text-sm text-muted-foreground">
                Nhận xét chi tiết theo từng tiêu chí hiện chưa khả dụng cho lượt nộp này.
              </p>
            )}
            {feedback?.outOfCalibrationRange && (
              <p className="mt-4 flex items-start gap-2 rounded-xl bg-warning-soft px-3 py-2 text-sm text-warning">
                <TriangleAlert className="mt-0.5 size-4 shrink-0" />
                Band này nằm ngoài vùng 4–8 mà AI được hiệu chuẩn, nên có thể kém chính xác hơn.
              </p>
            )}
            <p role="note" className="mt-4 flex items-start gap-1.5 text-xs text-muted-foreground">
              <Info className="mt-px size-3.5 shrink-0" /> {AI_DISCLAIMER_SHORT}
            </p>
          </>
        )}
      </div>

      {!isGraded && <AiGradingStatusCard sub={sub} />}

      <TeacherFeedbackCard sub={sub} />

      {isGraded && criteria.length > 0 && (
        <>
          <h2 className="mb-4 mt-10 text-xl font-semibold">Nhận xét theo tiêu chí</h2>
          <div className="grid gap-4 md:grid-cols-2">
            {criteria.map((c) => (
              <CriterionCard key={c.id} criterion={c} />
            ))}
          </div>
        </>
      )}

      {isGraded && (
        <section aria-labelledby="next-steps-heading">
          <h2
            id="next-steps-heading"
            className="mb-4 mt-10 flex items-center gap-2 text-xl font-semibold"
          >
            <ListChecks className="size-5 text-primary" /> Việc nên làm tiếp
          </h2>
          <div className="space-y-4">
            <AttemptDiagnosisSummary submissionId={sub.id} />
            {feedback && feedback.improvements.length > 0 && (
              <Improvements items={feedback.improvements} />
            )}
            <SpeechMetrics
              features={feedback?.features ?? null}
              pronunciation={feedback?.pronunciation ?? null}
            />
          </div>
          <RecommendedPractice
            skill="SKILL_S"
            criteria={criteria.length > 0 ? criteria : null}
            overallBand={overall}
            compact
          />
        </section>
      )}

      {(sub.audioAvailable || transcript) && (
        <>
          <h2 className="mb-4 mt-10 flex items-center gap-2 text-xl font-semibold">
            <Mic className="size-5" /> Bài nói của bạn
          </h2>
          <div className="card space-y-4 p-5">
            {sub.audioAvailable && <SubmissionAudioPlayer submissionId={sub.id} />}
            {transcript && <TranscriptWithEvidence transcript={transcript} feedback={feedback} />}
          </div>
        </>
      )}

      <div className="mt-8 flex flex-wrap items-center gap-3">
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
        {isGraded && <AskAssistantButton type="SUBMISSION" id={sub.id} label={sub.exerciseTitle} />}
      </div>

      <ExercisePager
        sectionId={ex.sectionId}
        exerciseId={sub.exerciseId}
        exerciseType={sub.exerciseType}
      />
    </div>
  )
}
