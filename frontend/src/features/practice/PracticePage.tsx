import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import {
  ArrowRight,
  BookOpenCheck,
  ClipboardList,
  EyeOff,
  Library,
  RotateCcw,
  Undo2,
} from 'lucide-react'
import { PageTitle } from '@/components/PageHeading'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState, ErrorState, Skeleton } from '@/components/ui/states'
import { errorMessage } from '@/lib/api'
import { criterionName, KIND_LABEL, nodeName } from '@/lib/personalization'
import {
  groupPracticeItems,
  KG_SKILL_LABEL,
  type LibraryView,
  PRACTICE_SOURCE_LABEL,
  PRACTICE_STATUS_LABEL,
  practiceItemName,
} from '@/lib/practice'
import { usePracticeItems, useSetPracticeItemStatus } from '@/lib/queries'
import type { LibrarySkill, PracticeItem, PracticeItemStatus } from '@/lib/types'
import { cn, formatDate } from '@/lib/utils'
import { PracticeLibrary } from './PracticeLibrary'

const STATUSES: PracticeItemStatus[] = ['SUGGESTED', 'DONE', 'DISMISSED']

const EMPTY: Record<PracticeItemStatus, { title: string; description: string }> = {
  SUGGESTED: {
    title: 'Chưa có bài luyện nào cần làm',
    description:
      'Bài luyện được thêm vào đây khi bài Writing hoặc Speaking của bạn được chấm và có lỗi, hoặc khi bạn lưu một gợi ý ở trang Cá nhân hóa.',
  },
  DONE: {
    title: 'Chưa làm bài luyện nào',
    description: 'Bài luyện bạn đã làm sẽ hiện ở đây cùng điểm lần gần nhất.',
  },
  DISMISSED: {
    title: 'Không có bài nào bị bỏ qua',
    description: 'Bài bạn bỏ qua sẽ hiện ở đây và có thể khôi phục.',
  },
}

function SourceLine({ item }: { item: PracticeItem }) {
  const label = PRACTICE_SOURCE_LABEL[item.source]
  if (item.source === 'SUBMISSION' && item.sourceRef) {
    return (
      <Link to={`/submissions/${item.sourceRef}`} className="hover:text-primary hover:underline">
        {label} {formatDate(item.createdAt)}
      </Link>
    )
  }
  return (
    <span>
      {label} {formatDate(item.createdAt)}
    </span>
  )
}

function PracticeCard({ item, highlighted }: { item: PracticeItem; highlighted: boolean }) {
  const ref = useRef<HTMLLIElement>(null)
  const setStatus = useSetPracticeItemStatus()
  const name = practiceItemName(item)

  useEffect(() => {
    if (highlighted) ref.current?.scrollIntoView?.({ block: 'center', behavior: 'smooth' })
  }, [highlighted])

  return (
    <li
      ref={ref}
      className={cn('card space-y-2 p-4 transition-shadow', highlighted && 'ring-2 ring-primary')}
      aria-label={name}
      aria-current={highlighted ? 'true' : undefined}
    >
      <div className="flex flex-wrap items-center gap-2">
        <p className="min-w-0 flex-1 font-semibold">{name}</p>
        {item.kind && <Badge tone="info">{KIND_LABEL[item.kind]}</Badge>}
        <Badge>{KG_SKILL_LABEL[item.skill]}</Badge>
      </div>
      {item.subSkill && item.criterion && (
        <p className="text-sm text-muted-foreground">
          Luyện kỹ năng {nodeName(item.subSkill)} · tiêu chí {criterionName(item.criterion)}
        </p>
      )}
      {item.reasonVi && (
        <p className="text-sm">
          <span className="font-medium">Vì sao: </span>
          {item.reasonVi}
        </p>
      )}
      <div className="flex flex-wrap items-center gap-x-4 gap-y-2 text-xs text-muted-foreground">
        <SourceLine item={item} />
        {item.attemptCount > 0 && (
          <span>
            Đã làm {item.attemptCount} lần
            {item.lastPercentage !== null && (
              <>
                {' · lần gần nhất '}
                {item.lastSubmissionId ? (
                  <Link
                    to={`/submissions/${item.lastSubmissionId}`}
                    className="font-medium text-foreground hover:text-primary hover:underline"
                  >
                    {Math.round(item.lastPercentage)}%
                  </Link>
                ) : (
                  `${Math.round(item.lastPercentage)}%`
                )}
              </>
            )}
          </span>
        )}
      </div>
      <div className="flex flex-wrap items-center gap-2 pt-1">
        {item.status !== 'DISMISSED' && (
          <Button size="sm" variant={item.status === 'DONE' ? 'outline' : 'primary'} asChild>
            <Link to={`/run/${item.exerciseId}`} aria-label={`Luyện ngay: ${name}`}>
              {item.status === 'DONE' ? (
                <>
                  <RotateCcw /> Làm lại
                </>
              ) : (
                <>
                  Luyện ngay <ArrowRight />
                </>
              )}
            </Link>
          </Button>
        )}
        {item.status === 'DISMISSED' ? (
          <Button
            size="sm"
            variant="outline"
            disabled={setStatus.isPending}
            onClick={() => setStatus.mutate({ id: item.id, status: 'SUGGESTED' })}
            aria-label={`Khôi phục: ${name}`}
          >
            <Undo2 /> Khôi phục
          </Button>
        ) : (
          <Button
            size="sm"
            variant="ghost"
            disabled={setStatus.isPending}
            onClick={() => setStatus.mutate({ id: item.id, status: 'DISMISSED' })}
            aria-label={`Bỏ qua: ${name}`}
          >
            <EyeOff /> Bỏ qua
          </Button>
        )}
      </div>
      {setStatus.isError && (
        <p role="alert" className="text-sm text-danger">
          {errorMessage(setStatus.error)}
        </p>
      )}
    </li>
  )
}

function SuggestedView({
  items: all,
  highlightId,
  onOpenLibrary,
}: {
  items: PracticeItem[]
  highlightId: string | null
  onOpenLibrary: () => void
}) {
  const highlighted = all.find((i) => i.id === highlightId)
  // Opened on one item (from the chatbot or another page): the tab that holds it, until the learner picks one
  const [chosen, setStatus] = useState<PracticeItemStatus | null>(null)
  const status = chosen ?? highlighted?.status ?? 'SUGGESTED'

  const groups = groupPracticeItems(all.filter((i) => i.status === status))
  const count = (s: PracticeItemStatus) => all.filter((i) => i.status === s).length

  return (
    <>
      <div className="mb-6 flex flex-wrap gap-2" role="tablist" aria-label="Trạng thái bài luyện">
        {STATUSES.map((s) => (
          <button
            key={s}
            type="button"
            role="tab"
            aria-selected={status === s}
            onClick={() => setStatus(s)}
            className={cn(
              'rounded-xl px-3 py-1.5 text-sm font-medium transition-colors',
              status === s ? 'bg-primary-soft text-primary' : 'text-foreground/80 hover:bg-muted',
            )}
          >
            {PRACTICE_STATUS_LABEL[s]} ({count(s)})
          </button>
        ))}
      </div>

      {groups.length === 0 ? (
        <EmptyState
          icon={status === 'SUGGESTED' ? ClipboardList : BookOpenCheck}
          title={EMPTY[status].title}
          description={EMPTY[status].description}
          action={
            status === 'SUGGESTED' ? (
              <div className="flex flex-wrap justify-center gap-2">
                <Button onClick={onOpenLibrary}>
                  <Library /> Tự chọn trong thư viện bài luyện
                </Button>
                <Button variant="outline" asChild>
                  <Link to="/personalization">Xem gợi ý Nâng band</Link>
                </Button>
              </div>
            ) : undefined
          }
        />
      ) : (
        <div className="space-y-8">
          {groups.map((g) => (
            <section key={g.key} aria-label={g.badge ? `${g.title} ${g.badge}` : g.title}>
              <h2 className="mb-3 flex flex-wrap items-center gap-2 text-sm font-semibold">
                {g.title} {g.badge && <Badge tone="warning">{g.badge}</Badge>}
              </h2>
              <ul className="space-y-3">
                {g.items.map((item) => (
                  <PracticeCard key={item.id} item={item} highlighted={item.id === highlightId} />
                ))}
              </ul>
            </section>
          ))}
        </div>
      )}
    </>
  )
}

const VIEW_LABEL: Record<LibraryView, string> = {
  suggested: 'Gợi ý cho bạn',
  library: 'Thư viện bài luyện',
}

const LIBRARY_SKILLS: LibrarySkill[] = ['SKILL_W', 'SKILL_S', 'SKILL_R', 'SKILL_L']

/**
 * "My practice": the exercises suggested to the learner (from the errors of their attempts and the personalization
 * page) and the library of every practice exercise. `?view=library&skill=SKILL_W` opens the library on a skill,
 * `?item=<id>` opens the suggestions on one item.
 */
export function PracticePage() {
  const { data, isLoading, error, refetch } = usePracticeItems()
  const [params, setParams] = useSearchParams()
  const highlightId = params.get('item')
  const asked = params.get('view')
  const skillParam = params.get('skill')
  const initialSkill = LIBRARY_SKILLS.find((s) => s === skillParam) ?? 'ALL'
  const visible = (data ?? []).filter((i) => i.status !== 'DISMISSED').length
  // Nothing suggested yet (a new learner): the library is the useful view
  const view: LibraryView =
    asked === 'library' || asked === 'suggested'
      ? asked
      : !highlightId && data && visible === 0
        ? 'library'
        : 'suggested'
  const open = (v: LibraryView) => setParams({ view: v }, { replace: true })

  return (
    <div>
      <PageTitle
        title="Bài luyện của tôi"
        subtitle="Bài luyện được gợi ý từ lỗi trong bài làm của bạn, và thư viện mọi bài luyện để tự chọn."
      />

      <div className="mb-6 flex flex-wrap gap-2 border-b" role="tablist" aria-label="Bài luyện">
        {(['suggested', 'library'] as const).map((v) => (
          <button
            key={v}
            type="button"
            role="tab"
            aria-selected={view === v}
            onClick={() => open(v)}
            className={cn(
              '-mb-px border-b-2 px-4 py-2.5 text-sm font-semibold transition-colors',
              view === v
                ? 'border-primary text-primary'
                : 'border-transparent text-foreground/70 hover:text-foreground',
            )}
          >
            {VIEW_LABEL[v]}
            {v === 'suggested' && data ? ` (${visible})` : ''}
          </button>
        ))}
      </div>

      {view === 'library' ? (
        <PracticeLibrary key={initialSkill} initialSkill={initialSkill} />
      ) : isLoading ? (
        <div aria-busy="true" aria-label="Đang tải bài luyện" className="space-y-3">
          <Skeleton className="h-24" />
          <Skeleton className="h-24" />
        </div>
      ) : error ? (
        <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />
      ) : (
        <SuggestedView
          items={data ?? []}
          highlightId={highlightId}
          onOpenLibrary={() => open('library')}
        />
      )}
    </div>
  )
}
