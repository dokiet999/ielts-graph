import { Link } from 'react-router-dom'
import { AlertTriangle, ArrowRight, ListChecks, Repeat, Stethoscope } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/states'
import { formatBand } from '@/lib/band'
import { CAUSE_LABEL, CAUSE_TONE, diagnosisErrorMessage, diagnosisHeading } from '@/lib/diagnosis'
import { criterionName, KIND_LABEL, nodeName } from '@/lib/personalization'
import { useDiagnosis } from '@/lib/queries'
import type { Bottleneck, Diagnosis, DiagnosisAction } from '@/lib/types'

const MAX_ERRORS_SHOWN = 3

function BottleneckCard({ b, showQuotes = true }: { b: Bottleneck; showQuotes?: boolean }) {
  const name = criterionName(b.criterion)
  return (
    <li className="card space-y-3 p-5" aria-label={name}>
      <div className="flex flex-wrap items-center gap-2">
        <p className="min-w-0 flex-1 font-semibold">{name}</p>
        <Badge tone={CAUSE_TONE[b.cause]}>{CAUSE_LABEL[b.cause]}</Badge>
        <Badge>
          Band {b.band} → {b.nextBand}
        </Badge>
      </div>
      <p className="text-sm">{b.causeVi}</p>
      {b.errors.length > 0 && (
        <ul className="space-y-2" aria-label={`Lỗi ở ${name}`}>
          {b.errors.slice(0, MAX_ERRORS_SHOWN).map((e) => (
            <li key={e.errorType.id} className="rounded-xl bg-muted/60 p-3 text-sm">
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-medium">{nodeName(e.errorType)}</span>
                {e.count > 1 && <Badge>{e.count} lần</Badge>}
                {e.recurring && (
                  <Badge tone="danger">
                    <Repeat className="mr-1 size-3" /> Lặp lại từ bài trước
                  </Badge>
                )}
              </div>
              {showQuotes && e.quote && (
                <blockquote className="mt-2 border-l-2 border-warning pl-3 italic">
                  “{e.quote}”
                </blockquote>
              )}
              {showQuotes && e.suggestion && (
                <p className="mt-1 text-muted-foreground">{e.suggestion}</p>
              )}
            </li>
          ))}
        </ul>
      )}
      {b.descriptorVi && (
        <p className="rounded-xl bg-info-soft p-3 text-sm text-info">
          <span className="font-medium">Band {b.nextBand} cần: </span>
          {b.descriptorVi}
        </p>
      )}
      {b.requiredSubSkills.length > 0 && (
        <div className="flex flex-wrap items-center gap-2 text-sm">
          <span className="text-muted-foreground">Kỹ năng cần có:</span>
          {b.requiredSubSkills.map((s) => (
            <Badge key={s.subSkill.id} tone="info">
              {nodeName(s.subSkill)}
              {s.mastery !== null && ` · ${Math.round(s.mastery * 100)}%`}
            </Badge>
          ))}
        </div>
      )}
    </li>
  )
}

function ActionItem({ a, index }: { a: DiagnosisAction; index: number }) {
  const r = a.resource
  const name = r ? (r.nameVi ?? r.nameEn ?? r.resourceId) : null
  return (
    <li className="flex gap-3">
      <span className="flex size-7 shrink-0 items-center justify-center rounded-full bg-primary-soft text-sm font-semibold text-primary">
        {index + 1}
      </span>
      <div className="min-w-0 flex-1 space-y-1">
        <p className="font-semibold">{a.titleVi}</p>
        <p className="text-sm text-muted-foreground">{a.detailVi}</p>
        {r && name && (
          <div className="flex flex-wrap items-center gap-2 pt-1">
            {r.kind && <Badge tone="info">{KIND_LABEL[r.kind]}</Badge>}
            <span className="text-sm">{name}</span>
            {r.exerciseId && (
              <Button size="sm" variant="outline" asChild>
                <Link to={`/run/${r.exerciseId}`} aria-label={`Luyện ngay: ${name}`}>
                  Luyện ngay <ArrowRight />
                </Link>
              </Button>
            )}
          </div>
        )}
      </div>
    </li>
  )
}

function PlanBadges({ d }: { d: Diagnosis }) {
  if (d.plan.length === 0) return null
  return (
    <div className="flex flex-wrap items-center gap-2" aria-label="Các tiêu chí cần nâng">
      {d.plan.map((p) => (
        <Badge key={p.criterion.id} tone="warning">
          {criterionName(p.criterion)}: {p.fromBand} → {p.toBand}
        </Badge>
      ))}
      {d.projectedBand !== null && (
        <span className="text-sm text-muted-foreground">
          → band tổng {formatBand(d.projectedBand)}
        </span>
      )}
    </div>
  )
}

/**
 * The diagnosis of one attempt: plan to the band aimed at, bottleneck criteria and the next actions.
 * `hideSummary` leaves out the headline and the plan, for a page that already shows them.
 */
export function DiagnosisView({
  diagnosis: d,
  hideSummary = false,
}: {
  diagnosis: Diagnosis
  hideSummary?: boolean
}) {
  return (
    <div className="space-y-4">
      {!hideSummary && <p className="leading-relaxed">{d.headlineVi}</p>}
      {!hideSummary && <PlanBadges d={d} />}
      {d.actions.length > 0 && (
        <div className="card space-y-4 p-5">
          <p className="flex items-center gap-2 font-semibold">
            <ListChecks className="size-4 text-primary" /> Việc nên làm tiếp
          </p>
          <ol className="space-y-4" aria-label="Việc nên làm tiếp">
            {d.actions.map((a, i) => (
              <ActionItem key={`${a.type}-${a.criterion.id}`} a={a} index={i} />
            ))}
          </ol>
        </div>
      )}
      {d.bottlenecks.length > 0 && (
        <ul className="grid gap-4 md:grid-cols-2" aria-label="Tiêu chí đang kéo band xuống">
          {d.bottlenecks.map((b) => (
            <BottleneckCard key={b.criterion.id} b={b} />
          ))}
        </ul>
      )}
    </div>
  )
}

const HEADING_ID = 'diagnosis-heading'

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section aria-labelledby={HEADING_ID}>
      <h2 id={HEADING_ID} className="mb-4 mt-10 flex items-center gap-2 text-xl font-semibold">
        <Stethoscope className="size-5 text-primary" /> {title}
      </h2>
      {children}
    </section>
  )
}

/**
 * Result page: why this attempt is not at the target band (GET /api/personalization/diagnosis/{id}). A failing
 * Knowledge Graph never hides the rest of the page; an attempt that cannot be diagnosed shows nothing.
 */
export function AttemptDiagnosis({ submissionId }: { submissionId: string }) {
  const query = useDiagnosis(submissionId)
  if (query.isPending) {
    return (
      <Section title="Chẩn đoán bài làm">
        <div aria-busy="true" aria-label="Đang chẩn đoán bài làm" className="space-y-3">
          <Skeleton className="h-6 w-3/4" />
          <Skeleton className="h-28" />
        </div>
      </Section>
    )
  }
  if (query.isError) {
    return (
      <Section title="Chẩn đoán bài làm">
        <div
          role="status"
          className="flex flex-wrap items-center gap-3 rounded-xl bg-warning-soft px-4 py-3 text-sm text-warning"
        >
          <AlertTriangle className="size-4 shrink-0" />
          <p className="min-w-0 flex-1">{diagnosisErrorMessage(query.error)}</p>
          <Button size="sm" variant="outline" onClick={() => query.refetch()}>
            Thử lại
          </Button>
        </div>
      </Section>
    )
  }
  if (!query.data) return null
  return (
    <Section title={diagnosisHeading(query.data)}>
      <DiagnosisView diagnosis={query.data} />
    </Section>
  )
}

/**
 * Short diagnosis for a result page that already lists the errors: the headline and the plan, with the actions
 * and the bottleneck criteria (without the quotes) folded under "details".
 */
export function AttemptDiagnosisSummary({ submissionId }: { submissionId: string }) {
  const query = useDiagnosis(submissionId)
  if (query.isPending) {
    return (
      <div aria-busy="true" aria-label="Đang chẩn đoán bài làm" className="space-y-2">
        <Skeleton className="h-5 w-3/4" />
        <Skeleton className="h-6 w-1/2" />
      </div>
    )
  }
  if (query.isError) {
    return (
      <div
        role="status"
        className="flex flex-wrap items-center gap-3 rounded-xl bg-warning-soft px-4 py-3 text-sm text-warning"
      >
        <AlertTriangle className="size-4 shrink-0" />
        <p className="min-w-0 flex-1">{diagnosisErrorMessage(query.error)}</p>
        <Button size="sm" variant="outline" onClick={() => query.refetch()}>
          Thử lại
        </Button>
      </div>
    )
  }
  const d = query.data
  if (!d) return null
  const hasDetails = d.actions.length > 0 || d.bottlenecks.length > 0
  return (
    <div className="space-y-3" aria-label="Chẩn đoán bài làm">
      <p className="leading-relaxed">{d.headlineVi}</p>
      <PlanBadges d={d} />
      {hasDetails && (
        <details className="group">
          <summary className="cursor-pointer text-sm font-medium text-primary">
            Xem phân tích chi tiết
          </summary>
          <div className="mt-4 space-y-4">
            {d.actions.length > 0 && (
              <ol className="space-y-4" aria-label="Việc nên làm tiếp">
                {d.actions.map((a, i) => (
                  <ActionItem key={`${a.type}-${a.criterion.id}`} a={a} index={i} />
                ))}
              </ol>
            )}
            {d.bottlenecks.length > 0 && (
              <ul className="grid gap-4 md:grid-cols-2" aria-label="Tiêu chí đang kéo band xuống">
                {d.bottlenecks.map((b) => (
                  <BottleneckCard key={b.criterion.id} b={b} showQuotes={false} />
                ))}
              </ul>
            )}
          </div>
        </details>
      )}
    </div>
  )
}
