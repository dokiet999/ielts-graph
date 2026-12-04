import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowRight, Library, Search, Star } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { EmptyState, ErrorState, Skeleton } from '@/components/ui/states'
import { bandRange, criterionName, KIND_LABEL, nodeName } from '@/lib/personalization'
import {
  ALL_FILTER,
  filterLibrary,
  LIBRARY_SKILL_LABEL,
  libraryErrorMessage,
  libraryGroups,
  libraryOptions,
  type LibraryFilter,
  practiceItemPath,
} from '@/lib/practice'
import { usePracticeLibrary } from '@/lib/queries'
import type { LibrarySkill, PracticeLibraryItem, ResourceKind } from '@/lib/types'

function LibraryCard({ item, showSkills }: { item: PracticeLibraryItem; showSkills: boolean }) {
  const name = item.nameVi ?? item.nameEn ?? item.resourceId
  const range = bandRange(item.bands)
  return (
    <li className="card flex flex-wrap items-center gap-4 p-4" aria-label={name}>
      <div className="min-w-0 flex-1 space-y-1">
        <div className="flex flex-wrap items-center gap-2">
          <p className="font-semibold">{name}</p>
          <Badge tone="info">{KIND_LABEL[item.kind]}</Badge>
          {range && <Badge tone="primary">{range}</Badge>}
          {showSkills && item.skills.map((s) => <Badge key={s}>{LIBRARY_SKILL_LABEL[s]}</Badge>)}
          {item.practiceItemId && (
            <Link
              to={practiceItemPath(item.practiceItemId)}
              aria-label={`Gợi ý cho bạn: ${name}`}
              className="inline-flex"
            >
              <Badge tone="warning" className="gap-1">
                <Star className="size-3" /> Gợi ý cho bạn
              </Badge>
            </Link>
          )}
        </div>
        {item.subSkills.length > 0 && (
          <p className="text-sm text-muted-foreground">
            Luyện: {item.subSkills.map(nodeName).join(', ')}
          </p>
        )}
        {item.fixes.length > 0 && (
          <p className="text-sm text-muted-foreground">
            Sửa lỗi: {item.fixes.map(nodeName).join(', ')}
          </p>
        )}
        {item.practicedCount > 0 && (
          <p className="text-xs text-muted-foreground">Đã làm {item.practicedCount} lần</p>
        )}
      </div>
      <Button size="sm" variant="outline" asChild>
        <Link to={`/run/${item.exerciseId}`} aria-label={`Luyện: ${name}`}>
          Luyện <ArrowRight />
        </Link>
      </Button>
    </li>
  )
}

/**
 * Every practice exercise of the Knowledge Graph, to pick freely: filters by skill, criterion, kind, band and
 * topic, and a search on the name. Grammar and vocabulary shared by Writing and Speaking show under both skills.
 */
export function PracticeLibrary({ initialSkill = 'ALL' }: { initialSkill?: LibrarySkill | 'ALL' }) {
  const { data, isLoading, error, refetch } = usePracticeLibrary()
  const [filter, setFilter] = useState<LibraryFilter>({ ...ALL_FILTER, skill: initialSkill })
  const set = (patch: Partial<LibraryFilter>) => setFilter((f) => ({ ...f, ...patch }))

  if (isLoading) {
    return (
      <div aria-busy="true" aria-label="Đang tải thư viện bài luyện" className="space-y-3">
        <Skeleton className="h-11" />
        <Skeleton className="h-20" />
        <Skeleton className="h-20" />
      </div>
    )
  }
  if (error) {
    return <ErrorState message={libraryErrorMessage(error)} onRetry={() => refetch()} />
  }

  const items = data ?? []
  const options = libraryOptions(items, filter.skill)
  const shown = filterLibrary(items, filter)
  const groups = libraryGroups(shown, filter.skill)
  const filtered = JSON.stringify(filter) !== JSON.stringify({ ...ALL_FILTER, skill: filter.skill })

  return (
    <div>
      <div className="mb-3 grid gap-2 sm:grid-cols-2 lg:grid-cols-6">
        <div className="relative sm:col-span-2 lg:col-span-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={filter.q}
            onChange={(e) => set({ q: e.target.value })}
            placeholder="Tìm bài luyện"
            aria-label="Tìm bài luyện"
            className="pl-9"
          />
        </div>
        <Select
          aria-label="Kỹ năng"
          value={filter.skill}
          // The criteria differ by skill
          onChange={(e) =>
            set({ skill: e.target.value as LibraryFilter['skill'], criterion: 'ALL' })
          }
        >
          <option value="ALL">Mọi kỹ năng</option>
          {options.skills.map((s) => (
            <option key={s} value={s}>
              {LIBRARY_SKILL_LABEL[s]}
            </option>
          ))}
        </Select>
        <Select
          aria-label="Tiêu chí"
          value={filter.criterion}
          onChange={(e) => set({ criterion: e.target.value })}
        >
          <option value="ALL">Mọi tiêu chí</option>
          {options.criteria.map((c) => (
            <option key={c.id} value={c.id}>
              {filter.skill === 'ALL' && c.skill ? `${LIBRARY_SKILL_LABEL[c.skill]} · ` : ''}
              {criterionName(c)}
            </option>
          ))}
        </Select>
        <Select
          aria-label="Loại bài"
          value={filter.kind}
          onChange={(e) => set({ kind: e.target.value as ResourceKind | 'ALL' })}
        >
          <option value="ALL">Mọi loại bài</option>
          {options.kinds.map((k) => (
            <option key={k} value={k}>
              {KIND_LABEL[k]}
            </option>
          ))}
        </Select>
        <Select
          aria-label="Band"
          value={String(filter.band)}
          onChange={(e) => set({ band: e.target.value === 'ALL' ? 'ALL' : Number(e.target.value) })}
        >
          <option value="ALL">Mọi band</option>
          {options.bands.map((b) => (
            <option key={b} value={b}>
              Band {b}
            </option>
          ))}
        </Select>
        <Select
          aria-label="Chủ đề"
          value={filter.topic}
          onChange={(e) => set({ topic: e.target.value })}
        >
          <option value="ALL">Mọi chủ đề</option>
          {options.topics.map((t) => (
            <option key={t.id} value={t.id}>
              {nodeName(t)}
            </option>
          ))}
        </Select>
      </div>

      <div className="mb-6 flex flex-wrap items-center gap-3 text-sm text-muted-foreground">
        <span role="status">
          {shown.length} / {items.length} bài luyện
        </span>
        {filtered && (
          <Button
            size="sm"
            variant="link"
            onClick={() => setFilter({ ...ALL_FILTER, skill: filter.skill })}
          >
            Bỏ lọc
          </Button>
        )}
      </div>

      {groups.length === 0 ? (
        <EmptyState
          icon={Library}
          title={items.length === 0 ? 'Thư viện chưa có bài luyện' : 'Không có bài luyện phù hợp'}
          description={
            items.length === 0
              ? 'Các bài luyện của Knowledge Graph chưa được nạp vào hệ thống.'
              : 'Thử bỏ bớt bộ lọc hoặc tìm bằng từ khác.'
          }
        />
      ) : (
        <div className="space-y-8">
          {groups.map((g) => (
            <section key={g.key} aria-label={g.title}>
              <h2 className="mb-3 text-sm font-semibold">
                {g.title}{' '}
                <span className="font-normal text-muted-foreground">({g.items.length})</span>
              </h2>
              <ul className="space-y-3">
                {g.items.map((item) => (
                  <LibraryCard
                    key={item.resourceId}
                    item={item}
                    showSkills={filter.skill === 'ALL'}
                  />
                ))}
              </ul>
            </section>
          ))}
        </div>
      )}
    </div>
  )
}
