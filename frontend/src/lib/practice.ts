import axios from 'axios'
import { criterionName, nodeName } from './personalization'
import type {
  CriterionRef,
  KgSkill,
  LibrarySkill,
  PracticeItem,
  PracticeItemSource,
  PracticeItemStatus,
  PracticeLibraryItem,
  ResourceKind,
} from './types'

export const PRACTICE_PATH = '/practice'

export const PRACTICE_STATUS_LABEL: Record<PracticeItemStatus, string> = {
  SUGGESTED: 'Cần làm',
  DONE: 'Đã làm',
  DISMISSED: 'Đã bỏ qua',
}

export const PRACTICE_SOURCE_LABEL: Record<PracticeItemSource, string> = {
  SUBMISSION: 'Từ bài nộp',
  PERSONALIZATION: 'Từ trang Cá nhân hóa',
  CHAT: 'Từ Trợ lý',
}

export const KG_SKILL_LABEL: Record<KgSkill, string> = { SKILL_W: 'Writing', SKILL_S: 'Speaking' }

/** Link to one item of the tab, e.g. from a chatbot answer: the tab opens on it and highlights it. */
export function practiceItemPath(itemId: string) {
  return `${PRACTICE_PATH}?item=${encodeURIComponent(itemId)}`
}

export function practiceItemName(item: Pick<PracticeItem, 'nameVi' | 'nameEn' | 'resourceId'>) {
  return item.nameVi ?? item.nameEn ?? item.resourceId
}

export interface PracticeGroup {
  key: string
  /** "Lỗi: Mạo từ", "Nâng band", "Theo chủ đề". */
  title: string
  /** Shown as a badge after the title (the error name). */
  badge: string | null
  items: PracticeItem[]
}

/**
 * Items of one status grouped like the result page: one group per error (REPAIR), then band-up, then topic.
 * Groups with the newest item come first; inside a group the items keep the order they were suggested in
 * (the order the Knowledge Graph ranked them).
 */
export function groupPracticeItems(items: PracticeItem[]): PracticeGroup[] {
  const groups = new Map<string, PracticeGroup>()
  const order = (mode: PracticeItem['mode']) => (mode === 'REPAIR' ? 0 : mode === 'BAND_UP' ? 1 : 2)
  const sorted = [...items].sort((a, b) => a.createdAt.localeCompare(b.createdAt))
  for (const item of sorted) {
    let key: string
    let title: string
    let badge: string | null = null
    if (item.mode === 'REPAIR' && item.errorType) {
      key = `REPAIR:${item.errorType.id}`
      title = 'Lỗi:'
      badge = nodeName(item.errorType)
    } else if (item.mode === 'REPAIR') {
      key = 'REPAIR'
      title = 'Sửa lỗi'
    } else if (item.mode === 'BAND_UP') {
      key = 'BAND_UP'
      title = 'Nâng band'
    } else {
      key = 'TOPIC'
      title = 'Theo chủ đề'
    }
    const group = groups.get(key) ?? { key, title, badge, items: [] }
    group.items.push(item)
    groups.set(key, group)
  }
  const newest = (g: PracticeGroup) =>
    g.items.reduce((m, i) => (i.updatedAt > m ? i.updatedAt : m), '')
  return [...groups.values()].sort(
    (a, b) => order(a.items[0].mode) - order(b.items[0].mode) || newest(b).localeCompare(newest(a)),
  )
}

/** The item of an exercise that is still in the list (not hidden), for the result page of that exercise. */
export function practiceItemOfExercise(items: PracticeItem[] | undefined, exerciseId: string) {
  return items?.find((i) => i.exerciseId === exerciseId && i.status !== 'DISMISSED') ?? null
}

/** Resource ids already in the list (hidden ones can be saved again). */
export function savedResourceIds(items: PracticeItem[] | undefined): Set<string> {
  return new Set((items ?? []).filter((i) => i.status !== 'DISMISSED').map((i) => i.resourceId))
}

// ---------------------------------------------------------------- practice library

export const LIBRARY_SKILL_LABEL: Record<LibrarySkill, string> = {
  SKILL_W: 'Writing',
  SKILL_S: 'Speaking',
  SKILL_R: 'Reading',
  SKILL_L: 'Listening',
}

const SKILL_ORDER: LibrarySkill[] = ['SKILL_W', 'SKILL_S', 'SKILL_R', 'SKILL_L']

/** Model answers and band 7+ stretch tasks: grouped apart, after the basics. */
export const ADVANCED_KINDS: ResourceKind[] = ['stretch', 'model']

const KIND_ORDER: ResourceKind[] = ['lesson', 'drill', 'strategy', 'stretch', 'model']

export type LibraryView = 'suggested' | 'library'

/** The library is read from the Knowledge Graph: say so when it is down. */
export function libraryErrorMessage(error: unknown): string {
  const code = axios.isAxiosError(error)
    ? (error.response?.data as { code?: string } | undefined)?.code
    : undefined
  return code === 'KG_UNAVAILABLE'
    ? 'Knowledge Graph đang tạm thời không khả dụng nên chưa tải được thư viện bài luyện. Các bài được gợi ý cho bạn vẫn xem được ở tab bên cạnh.'
    : 'Chưa tải được thư viện bài luyện. Vui lòng thử lại sau.'
}

export interface LibraryFilter {
  skill: LibrarySkill | 'ALL'
  criterion: string
  kind: ResourceKind | 'ALL'
  band: number | 'ALL'
  topic: string
  q: string
}

export const ALL_FILTER: LibraryFilter = {
  skill: 'ALL',
  criterion: 'ALL',
  kind: 'ALL',
  band: 'ALL',
  topic: 'ALL',
  q: '',
}

/** Combining accents left by NFD (U+0300 to U+036F). */
const COMBINING_MARKS = new RegExp('[\\u0300-\\u036f]', 'g')

/** Lower case without Vietnamese accents, so "mao tu" finds "Mạo từ". */
export function foldText(text: string) {
  return text.normalize('NFD').replace(COMBINING_MARKS, '').replace(/[đĐ]/g, 'd').toLowerCase()
}

/** A Resource without bands suits every band. */
export function filterLibrary(items: PracticeLibraryItem[], f: LibraryFilter) {
  const q = foldText(f.q.trim())
  return items.filter(
    (i) =>
      (f.skill === 'ALL' || i.skills.includes(f.skill)) &&
      (f.criterion === 'ALL' || i.criteria.some((c) => c.id === f.criterion)) &&
      (f.kind === 'ALL' || i.kind === f.kind) &&
      (f.band === 'ALL' || i.bands.length === 0 || i.bands.includes(f.band)) &&
      (f.topic === 'ALL' || i.topics.some((t) => t.id === f.topic)) &&
      (!q ||
        [i.nameVi, i.nameEn, ...i.subSkills.map(nodeName), ...i.topics.map(nodeName)].some(
          (text) => text && foldText(text).includes(q),
        )),
  )
}

const skillRank = (skill: LibrarySkill | null) =>
  skill && SKILL_ORDER.includes(skill) ? SKILL_ORDER.indexOf(skill) : SKILL_ORDER.length

/** The criterion a Resource is listed under: of the chosen skill, else Writing first. */
function mainCriterion(item: PracticeLibraryItem, skill: LibraryFilter['skill']) {
  const candidates = item.criteria.filter((c) => skill === 'ALL' || c.skill === skill)
  return [...(candidates.length ? candidates : item.criteria)].sort(
    (a, b) => skillRank(a.skill) - skillRank(b.skill) || a.id.localeCompare(b.id),
  )[0] as CriterionRef | undefined
}

/** Options of the filters, from the exercises of the chosen skill. */
export function libraryOptions(items: PracticeLibraryItem[], skill: LibraryFilter['skill']) {
  const ofSkill = items.filter((i) => skill === 'ALL' || i.skills.includes(skill))
  const byId = <T extends { id: string }>(xs: T[]) => [
    ...new Map(xs.map((x) => [x.id, x])).values(),
  ]
  return {
    skills: SKILL_ORDER.filter((s) => items.some((i) => i.skills.includes(s))),
    criteria: byId(
      ofSkill.flatMap((i) => i.criteria).filter((c) => skill === 'ALL' || c.skill === skill),
    ).sort((a, b) => skillRank(a.skill) - skillRank(b.skill) || a.id.localeCompare(b.id)),
    kinds: KIND_ORDER.filter((k) => ofSkill.some((i) => i.kind === k)),
    bands: [...new Set(ofSkill.flatMap((i) => i.bands))].sort((a, b) => a - b),
    topics: byId(ofSkill.flatMap((i) => i.topics)).sort((a, b) =>
      nodeName(a).localeCompare(nodeName(b), 'vi'),
    ),
  }
}

export interface LibraryGroup {
  key: string
  title: string
  items: PracticeLibraryItem[]
}

/**
 * Groups of the library: one per criterion (with its skill), then one per topic, then the advanced exercises
 * (model answers, band 7+ stretch). Inside a group: by SubSkill, lesson before drill, then by name.
 */
export function libraryGroups(
  items: PracticeLibraryItem[],
  skill: LibraryFilter['skill'],
): LibraryGroup[] {
  const groups = new Map<string, LibraryGroup & { rank: number[] }>()
  for (const item of items) {
    let key: string
    let title: string
    let rank: number[]
    const criterion = mainCriterion(item, skill)
    if (ADVANCED_KINDS.includes(item.kind)) {
      key = 'ADVANCED'
      title = 'Nâng cao: bài mẫu và nâng band'
      rank = [3]
    } else if (item.topics.length > 0) {
      const topic = item.topics[0]
      key = `TOPIC:${topic.id}`
      title = `Chủ đề: ${nodeName(topic)}`
      rank = [2]
    } else if (criterion) {
      key = `CRIT:${criterion.id}`
      title = `${criterion.skill ? `${LIBRARY_SKILL_LABEL[criterion.skill]} · ` : ''}${criterionName(criterion)}`
      rank = [1, skillRank(criterion.skill)]
    } else {
      key = 'OTHER'
      title = 'Khác'
      rank = [4]
    }
    const group = groups.get(key) ?? { key, title, items: [], rank }
    group.items.push(item)
    groups.set(key, group)
  }
  const sub = (i: PracticeLibraryItem) => (i.subSkills[0] ? nodeName(i.subSkills[0]) : '')
  const name = (i: PracticeLibraryItem) => i.nameVi ?? i.nameEn ?? i.resourceId
  return [...groups.values()]
    .sort(
      (a, b) =>
        a.rank[0] - b.rank[0] || (a.rank[1] ?? 0) - (b.rank[1] ?? 0) || a.key.localeCompare(b.key),
    )
    .map(({ key, title, items: list }) => ({
      key,
      title,
      items: [...list].sort(
        (a, b) =>
          sub(a).localeCompare(sub(b), 'vi') ||
          KIND_ORDER.indexOf(a.kind) - KIND_ORDER.indexOf(b.kind) ||
          name(a).localeCompare(name(b), 'vi'),
      ),
    }))
}
