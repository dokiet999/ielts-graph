import { criterionHint } from '@/lib/personalization'
import type {
  Bottleneck,
  Diagnosis,
  DiagnosisAction,
  DiagnosisError,
  KgNodeRef,
  ProfileSkill,
  RaiseStep,
} from '@/lib/types'

/**
 * Mock of GET /api/personalization/diagnosis/{id}: same rules as the backend (AttemptDiagnoser), without the
 * Knowledge Graph descriptors and resources (the criterion hint stands in for the descriptor).
 */

const CRITERION_ORDER = [
  'CRIT_W_TA',
  'CRIT_W_TR',
  'CRIT_W_CC',
  'CRIT_W_LR',
  'CRIT_W_GRA',
  'CRIT_S_FC',
  'CRIT_S_LR',
  'CRIT_S_GRA',
  'CRIT_S_P',
]

const CRITERION_NAME: Record<string, string> = {
  CRIT_W_TA: 'Task Achievement',
  CRIT_W_TR: 'Task Response',
  CRIT_W_CC: 'Coherence & Cohesion',
  CRIT_W_LR: 'Lexical Resource',
  CRIT_W_GRA: 'Grammatical Range & Accuracy',
  CRIT_S_FC: 'Fluency & Coherence',
  CRIT_S_LR: 'Lexical Resource',
  CRIT_S_GRA: 'Grammatical Range & Accuracy',
  CRIT_S_P: 'Pronunciation',
}

type Evidence = { error_type?: string; quote?: string; suggestion?: string }
type CriterionBody = { band?: number; evidence?: Evidence[] }

const node = (id: string): KgNodeRef => ({ id, nameVi: null, nameEn: CRITERION_NAME[id] ?? id })
const fmt = (b: number) => b.toFixed(1)
const overallOf = (bands: number[]) =>
  Math.round((bands.reduce((s, b) => s + b, 0) / bands.length) * 2) / 2

export function diagnoseMock(
  submissionId: string,
  skill: ProfileSkill,
  feedback: Record<string, unknown> | null | undefined,
  target: number | null,
  previousErrors: Set<string> = new Set(),
): Diagnosis | null {
  const criteria = (feedback?.criteria ?? {}) as Record<string, CriterionBody>
  const ids = Object.keys(criteria)
    .filter((id) => typeof criteria[id]?.band === 'number')
    .sort((a, b) => CRITERION_ORDER.indexOf(a) - CRITERION_ORDER.indexOf(b))
  if (ids.length === 0) return null
  const bands: Record<string, number> = Object.fromEntries(
    ids.map((id) => [id, criteria[id].band!]),
  )
  const evidence = (id: string) => (criteria[id].evidence ?? []).filter((e) => e.error_type)
  const overall = overallOf(Object.values(bands))
  const base = {
    submissionId,
    skill,
    kgSkill: skill === 'WRITING' ? ('SKILL_W' as const) : ('SKILL_S' as const),
    overallBand: overall,
    targetBand: target,
  }
  if (overall >= 9) {
    return {
      ...base,
      aimBand: null,
      status: 'TOP_BAND',
      headlineVi: `Bài này đạt band ${fmt(overall)}, không còn tiêu chí nào cần nâng.`,
      plan: [],
      projectedBand: null,
      bottlenecks: [],
      actions: [],
    }
  }
  const status =
    target === null ? 'NO_TARGET' : overall < target ? 'BELOW_TARGET' : 'TARGET_REACHED'
  const aim = status === 'BELOW_TARGET' ? target! : Math.min(9, overall + 0.5)

  // Raise the lowest criterion (not raised yet, more errors first) until the overall band reaches the aim
  const working = { ...bands }
  const raised: string[] = []
  for (let i = 0; i < 16 && overallOf(Object.values(working)) < aim; i++) {
    const next = ids
      .filter((id) => working[id] < 9)
      .sort(
        (a, b) =>
          working[a] - working[b] ||
          working[a] - bands[a] - (working[b] - bands[b]) ||
          evidence(b).length - evidence(a).length ||
          CRITERION_ORDER.indexOf(a) - CRITERION_ORDER.indexOf(b),
      )[0]
    if (!next) break
    working[next] += 1
    if (!raised.includes(next)) raised.push(next)
  }
  const plan: RaiseStep[] = raised.map((id) => ({
    criterion: node(id),
    fromBand: bands[id],
    toBand: working[id],
  }))

  const bottlenecks: Bottleneck[] = raised.map((id) => {
    const nextBand = Math.max(5, bands[id] + 1)
    const byError = new Map<string, Evidence[]>()
    evidence(id).forEach((e) =>
      byError.set(e.error_type!, [...(byError.get(e.error_type!) ?? []), e]),
    )
    const errors: DiagnosisError[] = [...byError.entries()]
      .map(([code, items]) => ({
        errorType: { id: code, nameVi: null, nameEn: code },
        count: items.length,
        quote: items[0].quote ?? null,
        suggestion: items[0].suggestion ?? null,
        recurring: previousErrors.has(code),
        remediable: true,
      }))
      .sort((a, b) => b.count - a.count)
    const count = errors.reduce((s, e) => s + e.count, 0)
    const recurring = errors.some((e) => e.recurring)
    const cause = count >= 2 || recurring ? 'ERRORS' : 'RANGE'
    return {
      criterion: node(id),
      band: bands[id],
      nextBand,
      descriptorId: null,
      descriptorVi: criterionHint(id),
      cause,
      causeVi:
        cause === 'ERRORS'
          ? `Có ${count} lỗi ở tiêu chí này. Sửa các lỗi này là cách nhanh nhất để lên band ${nextBand}.`
          : `Band đang bị giới hạn bởi những gì band ${nextBand} yêu cầu, không phải do lỗi.`,
      errors,
      requiredSubSkills: [],
      indirect: false,
    }
  })

  const actions: DiagnosisAction[] = bottlenecks.slice(0, 2).map((b) =>
    b.cause === 'ERRORS'
      ? {
          type: 'FIX_ERROR',
          criterion: b.criterion,
          titleVi: `Sửa lỗi "${b.errors[0].errorType.nameEn}" (${b.criterion.nameEn})`,
          detailVi: `Lỗi này có ${b.errors[0].count} lần trong bài.${b.errors[0].quote ? ` Ví dụ: “${b.errors[0].quote}”.` : ''}`,
          resource: null,
        }
      : {
          type: 'BUILD_RANGE',
          criterion: b.criterion,
          titleVi: `Nâng ${b.criterion.nameEn} lên band ${b.nextBand}`,
          detailVi: `Band ${b.nextBand} cần: ${b.descriptorVi}`,
          resource: null,
        },
  )

  const steps = plan.map((p) => `${p.criterion.nameEn} từ ${p.fromBand} lên ${p.toBand}`)
  const joined =
    steps.length > 1 ? `${steps.slice(0, -1).join(', ')} và ${steps[steps.length - 1]}` : steps[0]
  const lead =
    status === 'BELOW_TARGET'
      ? `, mục tiêu của bạn là ${fmt(target!)}.`
      : status === 'TARGET_REACHED'
        ? `, đã đạt mục tiêu ${fmt(target!)}.`
        : '.'
  return {
    ...base,
    aimBand: aim,
    status,
    headlineVi:
      `Bài này đạt band ${fmt(overall)}${lead}` +
      (joined ? ` Để đạt ${fmt(aim)}, cần nâng ${joined}.` : '') +
      (status === 'NO_TARGET' ? ' Đặt band mục tiêu ở tab Cá nhân hóa để chẩn đoán sát hơn.' : ''),
    plan,
    projectedBand: overallOf(Object.values(working)),
    bottlenecks,
    actions,
  }
}
