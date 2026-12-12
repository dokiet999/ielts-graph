import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  ArrowRight,
  BookmarkCheck,
  BookmarkPlus,
  BookOpenCheck,
  ChevronDown,
  ChevronRight,
  CircleCheck,
  Lightbulb,
  Sparkles,
  Stethoscope,
  Target,
  TrendingUp,
} from 'lucide-react'
import { PageTitle, SectionLabel } from '@/components/PageHeading'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ProgressBar } from '@/components/ui/progress'
import { Select } from '@/components/ui/select'
import { EmptyState, ErrorState, Skeleton } from '@/components/ui/states'
import { AskAssistantButton } from '@/features/chat/AskAssistantButton'
import { DiagnosisView } from '@/features/diagnosis/DiagnosisPanel'
import { TargetsSection } from './TargetsSection'
import { errorMessage } from '@/lib/api'
import { bandRangeLabel, formatBand } from '@/lib/band'
import { diagnosisHeading } from '@/lib/diagnosis'
import {
  bandRange,
  criterionHint,
  criterionName,
  KIND_LABEL,
  MASTERY_LABEL,
  MODE_LABEL,
  masteryLevel,
  nodeName,
  personalizationErrorMessage,
  STATUS_LABEL,
  STATUS_TONE,
  TARGET_BANDS,
  TRIGGER_NOTE,
  weaknessMessage,
} from '@/lib/personalization'
import { PRACTICE_PATH, savedResourceIds } from '@/lib/practice'
import {
  usePersonalization,
  usePracticeItems,
  useSavePracticeItem,
  useSetTargetBand,
} from '@/lib/queries'
import type {
  BandPoint,
  CriterionGap,
  CriterionProfile,
  KgNodeRef,
  KgSkill,
  ProfileSkill,
  Recommendation,
  RecommendationMode,
  ResourceKind,
  SkillProfile,
  Weakness,
} from '@/lib/types'
import { cn, formatDate } from '@/lib/utils'

const SKILL_LABEL: Record<ProfileSkill, string> = { WRITING: 'Writing', SPEAKING: 'Speaking' }

/** Overall band of every attempt, with the target as a dashed line. */
function BandChart({ points, target }: { points: BandPoint[]; target: number | null }) {
  if (points.length < 2) return null
  const w = 320
  const h = 96
  const pad = 8
  const bands = points.map((p) => p.band).concat(target ?? [])
  const lo = Math.max(0, Math.floor(Math.min(...bands)) - 0.5)
  const hi = Math.min(9, Math.ceil(Math.max(...bands)) + 0.5)
  const x = (i: number) => pad + (i * (w - 2 * pad)) / (points.length - 1)
  const y = (b: number) => h - pad - ((b - lo) * (h - 2 * pad)) / (hi - lo || 1)
  return (
    <svg
      viewBox={`0 0 ${w} ${h}`}
      className="h-24 w-full max-w-sm"
      role="img"
      aria-label={`Band qua ${points.length} lần làm bài, lần gần nhất ${formatBand(points[points.length - 1].band)}`}
    >
      {target !== null && (
        <line
          x1={pad}
          x2={w - pad}
          y1={y(target)}
          y2={y(target)}
          className="stroke-success"
          strokeDasharray="4 4"
          strokeWidth={1.5}
        />
      )}
      <polyline
        fill="none"
        className="stroke-primary"
        strokeWidth={2.5}
        strokeLinejoin="round"
        points={points.map((p, i) => `${x(i)},${y(p.band)}`).join(' ')}
      />
      {points.map((p, i) => (
        <circle key={p.submissionId} cx={x(i)} cy={y(p.band)} r={3.5} className="fill-primary" />
      ))}
    </svg>
  )
}

/** A button that shows or hides the details under it. */
function Toggle({
  open,
  onClick,
  children,
}: {
  open: boolean
  onClick: () => void
  children: React.ReactNode
}) {
  return (
    <button
      type="button"
      aria-expanded={open}
      onClick={onClick}
      className="inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline"
    >
      <ChevronDown className={cn('size-4 transition-transform', open && 'rotate-180')} />
      {children}
    </button>
  )
}

/**
 * Band now and target, the band history, and the diagnosis of the latest attempt in one card. The target is
 * chosen in the targets table above; the select is only here when that table is not available.
 */
function OverviewCard({
  profile,
  showTargetSelect,
}: {
  profile: SkillProfile
  showTargetSelect: boolean
}) {
  const setTarget = useSetTargetBand()
  const [details, setDetails] = useState(false)
  const d = profile.latestDiagnosis
  return (
    <div className="card p-5">
      <div className="flex flex-wrap items-center gap-6">
        <div>
          <p className="text-sm text-muted-foreground">Band hiện tại</p>
          <p className="text-3xl font-bold">{formatBand(profile.currentBand)}</p>
          <p className="text-xs text-muted-foreground">
            3 bài gần nhất · {profile.attemptCount} bài đã chấm
          </p>
        </div>
        <div>
          {showTargetSelect ? (
            <>
              <label htmlFor="target-band" className="text-sm text-muted-foreground">
                Band mục tiêu
              </label>
              <Select
                id="target-band"
                className="mt-1 w-36"
                value={profile.targetBand ?? ''}
                disabled={setTarget.isPending}
                onChange={(e) =>
                  e.target.value &&
                  setTarget.mutate({ skill: profile.skill, targetBand: Number(e.target.value) })
                }
              >
                <option value="">Chưa chọn</option>
                {TARGET_BANDS.map((b) => (
                  <option key={b} value={b}>
                    {b.toFixed(1)}
                  </option>
                ))}
              </Select>
              {setTarget.isError && (
                <p className="mt-1 text-sm text-danger">{errorMessage(setTarget.error)}</p>
              )}
            </>
          ) : (
            <>
              <p className="text-sm text-muted-foreground">Mục tiêu</p>
              {profile.targetBand !== null ? (
                <p className="text-3xl font-bold text-success">{formatBand(profile.targetBand)}</p>
              ) : (
                <p className="mt-2 text-sm text-muted-foreground">Chưa chọn (bảng ở trên)</p>
              )}
            </>
          )}
        </div>
        <div className="min-w-0 flex-1">
          <BandChart points={profile.bandHistory} target={profile.targetBand} />
        </div>
      </div>

      {d && (
        <section aria-labelledby="diagnosis-latest-heading" className="mt-5 border-t pt-4">
          <h3
            id="diagnosis-latest-heading"
            className="flex items-center gap-2 text-sm font-semibold text-muted-foreground"
          >
            <Stethoscope className="size-4" /> Bài gần nhất: {diagnosisHeading(d).toLowerCase()}
          </h3>
          <p className="mt-2 text-sm leading-relaxed">{d.headlineVi}</p>
          {d.plan.length > 0 && (
            <div
              className="mt-2 flex flex-wrap items-center gap-2"
              aria-label="Các tiêu chí cần nâng"
            >
              {d.plan.map((p) => (
                <Badge key={p.criterion.id} tone="warning">
                  {criterionName(p.criterion)}: {p.fromBand} → {p.toBand}
                </Badge>
              ))}
            </div>
          )}
          <div className="mt-3 flex flex-wrap items-center gap-4">
            {(d.actions.length > 0 || d.bottlenecks.length > 0) && (
              <Toggle open={details} onClick={() => setDetails((v) => !v)}>
                {details ? 'Ẩn phân tích' : 'Xem phân tích'}
              </Toggle>
            )}
            <Link
              to={`/submissions/${d.submissionId}`}
              className="inline-flex items-center text-sm font-medium text-primary hover:underline"
            >
              Xem bài làm <ChevronRight className="size-4" />
            </Link>
          </div>
          {details && (
            <div className="mt-4">
              <DiagnosisView diagnosis={d} hideSummary />
            </div>
          )}
        </section>
      )}
    </div>
  )
}

/** Criteria by their IELTS name, other nodes by their Vietnamese name. */
const pathStep = (n: KgNodeRef) => (n.id.startsWith('CRIT_') ? criterionName(n) : nodeName(n))

/** Error → SubSkill → Criterion: the path in the Knowledge Graph that explains the weakness. */
function KgPath({ w }: { w: Weakness }) {
  return <PathChips nodes={[w.errorType, w.subSkill, w.criterion]} />
}

function PathChips({ nodes }: { nodes: KgNodeRef[] }) {
  const steps = nodes.map(pathStep)
  return (
    <p
      className="flex flex-wrap items-center gap-1 text-xs text-muted-foreground"
      aria-label="Đường đi trong Knowledge Graph"
    >
      {steps.map((s, i) => (
        <span key={i} className="flex items-center gap-1">
          {i > 0 && <ChevronRight className="size-3" />}
          <span className="rounded-md bg-muted px-1.5 py-0.5">{s}</span>
        </span>
      ))}
    </p>
  )
}

/** Saves a suggestion to the "My practice" tab; once saved, links to it. */
function SaveToPracticeButton({
  name,
  input,
}: {
  name: string
  input: {
    resourceId: string
    skill: KgSkill
    mode: RecommendationMode
    errorType?: string
    reasonVi?: string
  }
}) {
  const { data: items } = usePracticeItems()
  const save = useSavePracticeItem()
  if (savedResourceIds(items).has(input.resourceId)) {
    return (
      <Button size="sm" variant="ghost" asChild>
        <Link to={PRACTICE_PATH} aria-label={`Đã lưu vào Bài luyện của tôi: ${name}`}>
          <BookmarkCheck /> Đã lưu
        </Link>
      </Button>
    )
  }
  return (
    <Button
      size="sm"
      variant="ghost"
      disabled={save.isPending}
      onClick={() => save.mutate(input)}
      aria-label={`Lưu vào Bài luyện của tôi: ${name}`}
      title={save.isError ? errorMessage(save.error) : undefined}
    >
      <BookmarkPlus /> {save.isError ? 'Lưu lại' : 'Lưu'}
    </Button>
  )
}

function MasteryBar({ mastery }: { mastery: number | null }) {
  const level = masteryLevel(mastery)
  return (
    <div className="flex items-center gap-2 text-xs text-muted-foreground">
      <ProgressBar
        value={Math.round((mastery ?? 0) * 100)}
        className="w-28"
        tone={level === 'strong' ? 'success' : level === 'developing' ? 'info' : 'primary'}
      />
      <span>
        {MASTERY_LABEL[level]}
        {mastery !== null && ` (${Math.round(mastery * 100)}%)`}
      </span>
    </div>
  )
}

/** One error per row: name, status and mastery; the explanation and the practice open on demand. */
function WeaknessCard({ w, skill }: { w: Weakness; skill: KgSkill }) {
  const [open, setOpen] = useState(false)
  const name = nodeName(w.errorType)
  return (
    <li className="card" aria-label={name}>
      <button
        type="button"
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
        className="flex w-full flex-wrap items-center gap-x-3 gap-y-2 p-4 text-left"
      >
        <span className="min-w-0 flex-1 font-semibold">{name}</span>
        <Badge tone={STATUS_TONE[w.status]}>{STATUS_LABEL[w.status]}</Badge>
        <MasteryBar mastery={w.mastery} />
        <ChevronDown
          className={cn('size-4 text-muted-foreground transition-transform', open && 'rotate-180')}
        />
      </button>
      {open && (
        <div className="space-y-3 border-t px-4 pb-4 pt-3">
          <p className="text-sm">{weaknessMessage(w)}</p>
          <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
            <KgPath w={w} />
            <span className="text-xs text-muted-foreground">
              Lần cuối: {formatDate(w.lastSeenAt)}
            </span>
          </div>
          {w.prerequisite && (
            <p className="flex items-start gap-2 rounded-xl bg-warning-soft p-3 text-sm text-warning">
              <Lightbulb className="mt-0.5 size-4 shrink-0" />
              Nên củng cố {nodeName(w.prerequisite)} trước: đây là kỹ năng nền của{' '}
              {nodeName(w.subSkill)} và đang yếu.
            </p>
          )}
          {w.resources.length > 0 ? (
            <ul className="space-y-2">
              {w.resources.map((r) => {
                const rname = r.nameVi ?? r.nameEn ?? r.resourceId
                return (
                  <li
                    key={r.resourceId}
                    className="flex flex-wrap items-center gap-2 rounded-xl bg-muted p-3"
                  >
                    <BookOpenCheck className="size-4 text-primary" />
                    <span className="min-w-0 flex-1 text-sm font-medium">{rname}</span>
                    {r.kind && <Badge tone={KIND_TONE[r.kind]}>{KIND_LABEL[r.kind]}</Badge>}
                    {r.exerciseId && (
                      <SaveToPracticeButton
                        name={rname}
                        input={{
                          resourceId: r.resourceId,
                          skill,
                          mode: 'REPAIR',
                          errorType: r.fixesError ? w.errorType.id : undefined,
                        }}
                      />
                    )}
                    {r.exerciseId && (
                      <Button size="sm" variant="outline" asChild>
                        <Link to={`/run/${r.exerciseId}`} aria-label={`Luyện ngay: ${rname}`}>
                          Luyện ngay <ArrowRight />
                        </Link>
                      </Button>
                    )}
                  </li>
                )
              })}
            </ul>
          ) : (
            <p className="text-sm text-muted-foreground">
              Chưa có bài luyện cho lỗi này. Hãy chú ý lỗi này ở bài làm tiếp theo.
            </p>
          )}
        </div>
      )}
    </li>
  )
}

const KIND_TONE: Record<ResourceKind, 'primary' | 'info' | 'warning' | 'success' | 'neutral'> = {
  lesson: 'info',
  drill: 'primary',
  strategy: 'warning',
  stretch: 'success',
  model: 'neutral',
}

const MODES: RecommendationMode[] = ['REPAIR', 'BAND_UP', 'TOPIC']

/** Name, kind and buttons with one line of reason; the graph path and the notes open on demand. */
function RecommendationCard({ rec, skill }: { rec: Recommendation; skill: KgSkill }) {
  const [open, setOpen] = useState(false)
  const r = rec.resource
  const name = r.nameVi ?? r.nameEn ?? r.resourceId
  const range = bandRange(r.bands)
  const note = TRIGGER_NOTE[rec.trigger]
  const promptBand = rec.prompt ? bandRangeLabel(rec.prompt.bandMin, rec.prompt.bandMax) : null
  return (
    <li className="card p-4" aria-label={name}>
      <div className="flex flex-wrap items-center gap-2">
        {r.kind && <Badge tone={KIND_TONE[r.kind]}>{KIND_LABEL[r.kind]}</Badge>}
        <p className="min-w-0 flex-1 font-semibold">{name}</p>
        {r.exerciseId && (
          <SaveToPracticeButton
            name={name}
            input={{
              resourceId: r.resourceId,
              skill,
              mode: rec.mode,
              errorType:
                rec.mode === 'REPAIR' && rec.path[0]?.id.startsWith('ERR_')
                  ? rec.path[0].id
                  : undefined,
              reasonVi: rec.reasonVi,
            }}
          />
        )}
        {r.exerciseId && (
          <Button size="sm" variant="outline" asChild>
            <Link to={`/run/${r.exerciseId}`} aria-label={`Luyện ngay: ${name}`}>
              Luyện ngay <ArrowRight />
            </Link>
          </Button>
        )}
      </div>
      <p className="mt-1 line-clamp-2 text-sm text-muted-foreground">{rec.reasonVi}</p>
      <div className="mt-2">
        <Toggle open={open} onClick={() => setOpen((v) => !v)}>
          {open ? 'Ẩn chi tiết' : 'Chi tiết'}
        </Toggle>
      </div>
      {open && (
        <div className="mt-3 space-y-3">
          <PathChips nodes={rec.path} />
          {(range || r.practicedCount > 0) && (
            <div className="flex flex-wrap gap-2">
              {range && <Badge>{range}</Badge>}
              {r.practicedCount > 0 && <Badge>Đã làm {r.practicedCount} lần</Badge>}
            </div>
          )}
          {note && (
            <p className="flex items-start gap-2 rounded-xl bg-info-soft p-3 text-sm text-info">
              <Lightbulb className="mt-0.5 size-4 shrink-0" />
              {note}
            </p>
          )}
          {rec.prompt && (
            <div className="flex flex-wrap items-center gap-2 rounded-xl bg-muted/60 p-3 text-sm">
              <span className="text-muted-foreground">Đề cùng chủ đề hợp với band của bạn:</span>
              <span className="font-medium">{rec.prompt.title}</span>
              {promptBand && <Badge tone="primary">{promptBand}</Badge>}
              {rec.prompt.attempts > 0 && <Badge>Đã làm {rec.prompt.attempts} lần</Badge>}
              <Button size="sm" variant="outline" asChild className="ml-auto">
                <Link
                  to={`/run/${rec.prompt.exerciseId}`}
                  aria-label={`Làm đề: ${rec.prompt.title}`}
                >
                  Làm đề <ArrowRight />
                </Link>
              </Button>
            </div>
          )}
        </div>
      )}
    </li>
  )
}

/** Suggestions shown per mode before "see more". */
const RECS_SHOWN = 3

function emptyModeMessage(mode: RecommendationMode, profile: SkillProfile): string {
  if (mode === 'REPAIR') return 'Không còn lỗi nào đang theo dõi.'
  if (mode === 'BAND_UP')
    return profile.targetBand === null
      ? 'Chưa có tiêu chí nào cần nâng lên band kế tiếp. Chọn band mục tiêu để hệ thống so sánh với mục tiêu của bạn.'
      : 'Các tiêu chí đã đạt band mục tiêu.'
  return 'Chưa thấy chủ đề nào yếu hơn hẳn các chủ đề khác. Gợi ý theo chủ đề dựa trên band và từ vựng của các đề có gắn chủ đề mà bạn đã làm.'
}

/** KG v1: suggestions in three modes, each with the reason taken from the Knowledge Graph path. */
function RecommendationsSection({ profile }: { profile: SkillProfile }) {
  const recs = profile.recommendations
  const lists: Record<RecommendationMode, Recommendation[]> = {
    REPAIR: recs?.repair ?? [],
    BAND_UP: recs?.bandUp ?? [],
    TOPIC: recs?.topic ?? [],
  }
  const [mode, setMode] = useState<RecommendationMode>(
    () => MODES.find((m) => lists[m].length > 0) ?? 'REPAIR',
  )
  const [all, setAll] = useState(false)
  if (!recs) return null
  const items = lists[mode]
  const shown = all ? items : items.slice(0, RECS_SHOWN)
  return (
    <section aria-labelledby="recommend-heading">
      <SectionLabel>
        <span id="recommend-heading" className="flex items-center gap-2">
          <Sparkles className="size-4" /> Đề xuất cho bạn
        </span>
      </SectionLabel>
      <div className="mb-4 flex flex-wrap gap-2" role="tablist" aria-label="Chế độ gợi ý">
        {MODES.map((m) => (
          <button
            key={m}
            type="button"
            role="tab"
            aria-selected={mode === m}
            onClick={() => {
              setMode(m)
              setAll(false)
            }}
            className={cn(
              'rounded-xl px-3 py-1.5 text-sm font-medium transition-colors',
              mode === m ? 'bg-primary-soft text-primary' : 'text-foreground/80 hover:bg-muted',
            )}
          >
            {MODE_LABEL[m]} ({lists[m].length})
          </button>
        ))}
      </div>
      {items.length > 0 ? (
        <>
          <ol className="space-y-3" aria-label={MODE_LABEL[mode]}>
            {shown.map((rec) => (
              <RecommendationCard key={rec.resource.resourceId} rec={rec} skill={profile.kgSkill} />
            ))}
          </ol>
          {items.length > RECS_SHOWN && (
            <Button size="sm" variant="link" className="mt-2 px-0" onClick={() => setAll((v) => !v)}>
              {all ? 'Thu gọn' : `Xem thêm ${items.length - RECS_SHOWN} gợi ý`}
            </Button>
          )}
        </>
      ) : (
        <p className="card p-5 text-sm text-muted-foreground">{emptyModeMessage(mode, profile)}</p>
      )}
    </section>
  )
}

/** Band of one criterion against the target, why it is below, and its sub-skills on demand. */
function CriterionCard({
  c,
  gap,
  target,
}: {
  c: CriterionProfile
  gap: CriterionGap | undefined
  target: number | null
}) {
  const [open, setOpen] = useState(false)
  const name = criterionName(c.criterion)
  return (
    <li className="card p-4" aria-label={name}>
      <div className="flex flex-wrap items-center gap-2">
        <p className="min-w-0 flex-1 font-semibold">{name}</p>
        <span className="text-sm font-semibold tabular-nums">
          {c.currentBand !== null ? formatBand(c.currentBand) : 'Chưa có dữ liệu'}
        </span>
        {gap ? (
          <Badge tone="warning">Mục tiêu {formatBand(gap.targetBand)}</Badge>
        ) : (
          target !== null &&
          c.currentBand !== null && <Badge tone="success">Đạt mục tiêu</Badge>
        )}
      </div>
      {gap && (
        <p className="mt-1 text-sm text-muted-foreground">
          {gap.activeErrorCount > 0
            ? `Còn ${gap.activeErrorCount} lỗi đang theo dõi ở tiêu chí này.`
            : 'Ít lỗi: band đang bị giới hạn bởi độ phong phú, không phải lỗi sai.'}
        </p>
      )}
      {c.subSkills.length > 0 && (
        <div className="mt-2">
          <Toggle open={open} onClick={() => setOpen((v) => !v)}>
            Kỹ năng con ({c.subSkills.length})
          </Toggle>
        </div>
      )}
      {open && (
        <div className="mt-3 space-y-2">
          {gap && (
            <p className="flex items-start gap-2 text-sm">
              <Lightbulb className="mt-0.5 size-4 shrink-0 text-primary" />
              {criterionHint(c.criterion.id)}
            </p>
          )}
          <ul className="space-y-2">
            {c.subSkills.map((s) => (
              <li
                key={s.subSkill.id}
                className="flex flex-wrap items-center justify-between gap-2"
              >
                <span className="text-sm">{nodeName(s.subSkill)}</span>
                <MasteryBar mastery={s.mastery} />
              </li>
            ))}
          </ul>
        </div>
      )}
    </li>
  )
}

function SkillView({
  profile,
  showTargetSelect,
}: {
  profile: SkillProfile
  showTargetSelect: boolean
}) {
  const active = profile.weaknesses.filter((w) => w.status !== 'RESOLVED')
  const resolved = profile.weaknesses.filter((w) => w.status === 'RESOLVED')

  if (profile.attemptCount === 0) {
    return (
      <EmptyState
        icon={Sparkles}
        title={`Chưa có bài ${SKILL_LABEL[profile.skill]} nào được chấm`}
        description="Hãy làm một bài để hệ thống bắt đầu theo dõi điểm mạnh và điểm yếu của bạn."
        action={
          <Button asChild>
            <Link to="/courses">Đến khóa học</Link>
          </Button>
        }
      />
    )
  }

  return (
    <div className="space-y-8">
      <OverviewCard profile={profile} showTargetSelect={showTargetSelect} />

      <RecommendationsSection key={profile.skill} profile={profile} />

      <section aria-labelledby="priority-heading">
        <SectionLabel>
          <span id="priority-heading" className="flex items-center gap-2">
            <Target className="size-4" /> Cần ưu tiên
          </span>
        </SectionLabel>
        {active.length > 0 ? (
          <ol className="space-y-2">
            {active.map((w) => (
              <WeaknessCard key={w.errorType.id} w={w} skill={profile.kgSkill} />
            ))}
          </ol>
        ) : (
          <p className="card p-5 text-sm text-muted-foreground">Không còn lỗi nào đang theo dõi.</p>
        )}
      </section>

      <section aria-labelledby="criteria-heading">
        <SectionLabel>
          <span id="criteria-heading" className="flex items-center gap-2">
            <TrendingUp className="size-4" /> Theo tiêu chí
          </span>
        </SectionLabel>
        {profile.targetBand === null && (
          <p className="mb-3 text-sm text-muted-foreground">
            Chọn band mục tiêu để xem tiêu chí nào còn cách mục tiêu.
          </p>
        )}
        <ul className="grid gap-3 md:grid-cols-2">
          {profile.criteria.map((c) => (
            <CriterionCard
              key={c.criterion.id}
              c={c}
              gap={profile.gaps.find((g) => g.criterion.id === c.criterion.id)}
              target={profile.targetBand}
            />
          ))}
        </ul>
      </section>

      {resolved.length > 0 && (
        <section aria-labelledby="resolved-heading">
          <SectionLabel>
            <span id="resolved-heading" className="flex items-center gap-2">
              <CircleCheck className="size-4" /> Đã khắc phục
            </span>
          </SectionLabel>
          <ul className="flex flex-wrap gap-2">
            {resolved.map((w) => (
              <li key={w.errorType.id} title={weaknessMessage(w)}>
                <Badge tone="success" className="px-2.5 py-1 text-sm">
                  {nodeName(w.errorType)}
                </Badge>
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  )
}

export function PersonalizationPage() {
  const { data, isLoading, error, refetch } = usePersonalization()
  const [skill, setSkill] = useState<ProfileSkill>('WRITING')
  const profile = data?.skills.find((s) => s.skill === skill)

  return (
    <div>
      <PageTitle
        title="Cá nhân hóa"
        subtitle="Điểm yếu và việc nên luyện tiếp, theo các bài Writing và Speaking đã chấm."
      />
      <div className="-mt-2 mb-6">
        <AskAssistantButton type="PERSONALIZATION">Hỏi trợ lý nên luyện gì</AskAssistantButton>
      </div>
      {data?.targets && <TargetsSection targets={data.targets} />}
      <div className="mb-6 flex gap-2" role="tablist" aria-label="Kỹ năng">
        {(['WRITING', 'SPEAKING'] as const).map((s) => (
          <button
            key={s}
            type="button"
            role="tab"
            aria-selected={skill === s}
            onClick={() => setSkill(s)}
            className={cn(
              'rounded-xl px-4 py-2 text-sm font-medium transition-colors',
              skill === s ? 'bg-primary-soft text-primary' : 'text-foreground/80 hover:bg-muted',
            )}
          >
            {SKILL_LABEL[s]}
          </button>
        ))}
      </div>

      {isLoading ? (
        <Skeleton className="h-96" />
      ) : error ? (
        <ErrorState message={personalizationErrorMessage(error)} onRetry={() => refetch()} />
      ) : profile ? (
        <SkillView profile={profile} showTargetSelect={!data?.targets} />
      ) : null}
    </div>
  )
}
