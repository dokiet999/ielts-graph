import nodesCsv from '../../../kg/data/nodes.csv?raw'
import relationshipsCsv from '../../../kg/data/relationships.csv?raw'
import type {
  CriterionRef,
  KgNodeRef,
  KgRecommendation,
  KgSkill,
  LibrarySkill,
  Personalization,
  PracticeItem,
  PracticeItemStatus,
  PracticeLibraryItem,
  PracticeResource,
  ResourceKind,
  SavePracticeItemInput,
} from '@/lib/types'
import { parseCsv } from './kg'

/**
 * Mock of the "My practice" tab (/api/practice/items): same rules as the backend (PracticeItemServiceImpl), in
 * memory like the target bands.
 */
const itemsByUser = new Map<string, PracticeItem[]>()

const EXERCISE_REF = /^exercises:([0-9a-zA-Z-]+)$/

export class PracticeRequestError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
  ) {
    super(message)
  }
}

export function resetPracticeItems() {
  itemsByUser.clear()
}

export function practiceItemsOf(userId: string): PracticeItem[] {
  return [...(itemsByUser.get(userId) ?? [])].sort((a, b) => b.createdAt.localeCompare(a.createdAt))
}

function store(userId: string, item: PracticeItem) {
  const items = itemsByUser.get(userId) ?? []
  itemsByUser.set(userId, [...items.filter((i) => i.id !== item.id), item])
  return item
}

const byResource = (userId: string, resourceId: string) =>
  itemsByUser.get(userId)?.find((i) => i.resourceId === resourceId)

function newItem(resourceId: string, exerciseId: string, skill: KgSkill): PracticeItem {
  const now = new Date().toISOString()
  return {
    id: `practice-${crypto.randomUUID()}`,
    resourceId,
    exerciseId,
    skill,
    mode: 'REPAIR',
    kind: null,
    nameVi: null,
    nameEn: null,
    errorType: null,
    subSkill: null,
    criterion: null,
    reasonVi: null,
    source: 'SUBMISSION',
    sourceRef: null,
    status: 'SUGGESTED',
    attemptCount: 0,
    lastSubmissionId: null,
    lastPercentage: null,
    createdAt: now,
    updatedAt: now,
    completedAt: null,
  }
}

/** Distinct error codes of the evidence of a stored structured feedback (`criteria` keyed by criterion). */
export function errorsOfFeedback(feedback: Record<string, unknown> | null | undefined): string[] {
  const criteria = feedback?.criteria
  if (!criteria || typeof criteria !== 'object') return []
  const codes: string[] = []
  for (const body of Object.values(criteria as Record<string, unknown>)) {
    const evidence = (body as { evidence?: unknown } | null)?.evidence
    if (!Array.isArray(evidence)) continue
    for (const ev of evidence as { error_type?: unknown; errorType?: unknown }[]) {
      const code = ev?.error_type ?? ev?.errorType
      if (typeof code === 'string' && code.trim() && !codes.includes(code)) codes.push(code)
    }
  }
  return codes.slice(0, 10)
}

/** A graded Writing/Speaking attempt: its recommended Resources join the list (source SUBMISSION). */
export function addSubmissionSuggestions(
  userId: string,
  skill: KgSkill,
  submissionId: string,
  recommendations: KgRecommendation[],
) {
  const seen = new Set<string>()
  for (const rec of recommendations) {
    if (seen.has(rec.resourceId)) continue
    seen.add(rec.resourceId)
    const exerciseId = EXERCISE_REF.exec(rec.sqlRef ?? '')?.[1]
    if (!exerciseId) continue
    const existing = byResource(userId, rec.resourceId)
    const item = existing ?? newItem(rec.resourceId, exerciseId, skill)
    // Done before but the error is still there: to do again. A hidden item stays hidden.
    const status: PracticeItemStatus = existing?.status === 'DONE' ? 'SUGGESTED' : item.status
    store(userId, {
      ...item,
      exerciseId,
      skill,
      mode: 'REPAIR',
      kind: rec.kind ?? null,
      nameVi: rec.nameVi,
      nameEn: rec.nameEn,
      errorType: rec.path.errorType,
      subSkill: rec.path.subSkill,
      criterion: rec.path.criterion,
      reasonVi: null,
      source: 'SUBMISSION',
      sourceRef: submissionId,
      status,
      updatedAt: new Date().toISOString(),
    })
  }
}

/** A graded attempt on an exercise: its items become DONE. */
export function recordPracticeAttempt(
  userId: string,
  exerciseId: string,
  submissionId: string,
  score: number,
  maxScore: number,
) {
  const now = new Date().toISOString()
  for (const item of itemsByUser.get(userId) ?? []) {
    if (item.exerciseId !== exerciseId) continue
    store(userId, {
      ...item,
      status: 'DONE',
      attemptCount: item.attemptCount + 1,
      lastSubmissionId: submissionId,
      lastPercentage: maxScore > 0 ? Math.round((score * 10000) / maxScore) / 100 : null,
      completedAt: item.completedAt ?? now,
      updatedAt: now,
    })
  }
}

/** The resource as shown on the personalization page (the mock has no Neo4j to read it from). */
function findResource(personalization: Personalization, resourceId: string) {
  for (const profile of personalization.skills) {
    const recs = profile.recommendations
    const all: { resource: PracticeResource; fixes: string[] }[] = [
      ...profile.weaknesses.flatMap((w) =>
        w.resources.map((resource) => ({
          resource,
          fixes: resource.fixesError ? [w.errorType.id] : [],
        })),
      ),
      ...[...(recs?.repair ?? []), ...(recs?.bandUp ?? []), ...(recs?.topic ?? [])].map((r) => ({
        resource: r.resource,
        fixes: r.mode === 'REPAIR' && r.path[0]?.id.startsWith('ERR_') ? [r.path[0].id] : [],
      })),
    ]
    const found = all.filter((x) => x.resource.resourceId === resourceId)
    if (found.length) {
      return {
        resource: found[0].resource,
        skill: profile.kgSkill,
        fixes: found.flatMap((x) => x.fixes),
        errorNames: new Map(profile.weaknesses.map((w) => [w.errorType.id, w.errorType])),
      }
    }
  }
  return null
}

export function savePracticeItem(
  userId: string,
  body: SavePracticeItemInput,
  personalization: Personalization,
): PracticeItem {
  if (!body.resourceId || !['SKILL_W', 'SKILL_S'].includes(body.skill)) {
    throw new PracticeRequestError(400, 'VALIDATION_ERROR', 'resourceId and skill are required')
  }
  if (!['REPAIR', 'BAND_UP', 'TOPIC'].includes(body.mode)) {
    throw new PracticeRequestError(400, 'VALIDATION_ERROR', 'mode must be REPAIR, BAND_UP or TOPIC')
  }
  const found = findResource(personalization, body.resourceId)
  if (!found)
    throw new PracticeRequestError(404, 'NOT_FOUND', `Resource not found: ${body.resourceId}`)
  if (found.skill !== body.skill) {
    throw new PracticeRequestError(400, 'PRACTICE_SKILL_MISMATCH', 'Resource of the other skill')
  }
  if (!found.resource.exerciseId) {
    throw new PracticeRequestError(400, 'PRACTICE_NO_EXERCISE', 'Resource has no practice exercise')
  }
  const existing = byResource(userId, body.resourceId)
  const item = existing ?? {
    ...newItem(body.resourceId, found.resource.exerciseId, body.skill),
    source: 'PERSONALIZATION' as const,
  }
  const error =
    body.errorType && found.fixes.includes(body.errorType)
      ? (found.errorNames.get(body.errorType) ?? { id: body.errorType, nameVi: null, nameEn: null })
      : null
  return store(userId, {
    ...item,
    status:
      item.status === 'DISMISSED' ? (item.attemptCount > 0 ? 'DONE' : 'SUGGESTED') : item.status,
    skill: body.skill,
    mode: body.mode,
    kind: found.resource.kind ?? null,
    nameVi: found.resource.nameVi,
    nameEn: found.resource.nameEn,
    reasonVi: body.reasonVi?.trim() || item.reasonVi,
    errorType: error ?? item.errorType,
    updatedAt: new Date().toISOString(),
  })
}

export function setPracticeItemStatus(userId: string, id: string, status: string): PracticeItem {
  if (status !== 'SUGGESTED' && status !== 'DISMISSED') {
    throw new PracticeRequestError(400, 'VALIDATION_ERROR', 'status must be SUGGESTED or DISMISSED')
  }
  const item = itemsByUser.get(userId)?.find((i) => i.id === id)
  if (!item) throw new PracticeRequestError(404, 'NOT_FOUND', `Practice item not found: ${id}`)
  const next: PracticeItemStatus =
    status === 'DISMISSED'
      ? 'DISMISSED'
      : item.status === 'DISMISSED'
        ? item.attemptCount > 0
          ? 'DONE'
          : 'SUGGESTED'
        : item.status
  return store(userId, { ...item, status: next, updatedAt: new Date().toISOString() })
}

// ---------------------------------------------------------------- practice library (GET /api/practice/library)

const SKILL_ORDER: LibrarySkill[] = ['SKILL_W', 'SKILL_S', 'SKILL_R', 'SKILL_L']

/** Every Resource of the KG (v0 and v1) with what it trains, as KgGraphClient.findLibraryResources reads it. */
function libraryRows() {
  const nodes = new Map(parseCsv(nodesCsv).map((n) => [n.id, n]))
  const rels = parseCsv(relationshipsCsv)
  const out = (type: string, from: string) =>
    rels.filter((r) => r.type === type && r.from_id === from).map((r) => r.to_id)
  const ref = (id: string): KgNodeRef => ({
    id,
    nameVi: nodes.get(id)?.name_vi || null,
    nameEn: nodes.get(id)?.name_en || null,
  })
  const criteriaOf = (subSkill: string) =>
    rels.filter((r) => r.type === 'HAS_SUBSKILL' && r.to_id === subSkill).map((r) => r.from_id)
  const skillOfQuestionType = (qt: string) =>
    rels.find((r) => r.type === 'HAS_QUESTION_TYPE' && r.to_id === qt)?.from_id
  const unique = <T extends { id: string }>(xs: T[]) =>
    [...new Map(xs.map((x) => [x.id, x])).values()].sort((a, b) => a.id.localeCompare(b.id))

  return [...nodes.values()]
    .filter((n) => n.label === 'Resource')
    .sort((a, b) => a.id.localeCompare(b.id))
    .map((n) => {
      const subSkills = [...out('PRACTICES', n.id), ...out('TEACHES', n.id)]
      const criteria: CriterionRef[] = unique(
        subSkills.flatMap(criteriaOf).map((c) => ({
          ...ref(c),
          skill: (nodes.get(c)?.skill || null) as LibrarySkill | null,
        })),
      )
      const skills = new Set<LibrarySkill>()
      if (n.skill) skills.add(n.skill as LibrarySkill)
      criteria.forEach((c) => c.skill && skills.add(c.skill))
      out('TARGETS', n.id).forEach((qt) => {
        const skill = skillOfQuestionType(qt)
        if (skill) skills.add(skill as LibrarySkill)
      })
      if (skills.size === 0) {
        skills.add('SKILL_W')
        skills.add('SKILL_S')
      }
      return {
        resourceId: n.id,
        exerciseId: EXERCISE_REF.exec(n.sql_ref ?? '')?.[1] ?? null,
        nameVi: n.name_vi || null,
        nameEn: n.name_en || null,
        kind: (n.kind || 'drill') as ResourceKind,
        skills: SKILL_ORDER.filter((s) => skills.has(s)),
        subSkills: unique(subSkills.map(ref)),
        criteria,
        bands: [...new Set(out('SUITABLE_FOR', n.id).map((b) => Number(nodes.get(b)?.value)))].sort(
          (a, b) => a - b,
        ),
        topics: unique(out('ABOUT', n.id).map(ref)),
        fixes: unique(out('FIXES', n.id).map(ref)),
      }
    })
}

let cachedRows: ReturnType<typeof libraryRows> | null = null

/** The library of a learner: Resources whose exercise exists, with their attempts and listed item. */
export function practiceLibrary(
  userId: string,
  exerciseExists: (id: string) => boolean,
  attemptsOf: (exerciseId: string) => number,
): PracticeLibraryItem[] {
  cachedRows ??= libraryRows()
  const listed = new Map(
    (itemsByUser.get(userId) ?? [])
      .filter((i) => i.status !== 'DISMISSED')
      .map((i) => [i.resourceId, i.id]),
  )
  return cachedRows.flatMap((row) =>
    row.exerciseId && exerciseExists(row.exerciseId)
      ? [
          {
            ...row,
            exerciseId: row.exerciseId,
            practicedCount: attemptsOf(row.exerciseId),
            practiceItemId: listed.get(row.resourceId) ?? null,
          },
        ]
      : [],
  )
}
