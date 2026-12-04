import { beforeEach, describe, expect, it } from 'vitest'
import type { KgRecommendation } from '@/lib/types'
import { personalizationFixture } from './fixtures/personalization'
import {
  addSubmissionSuggestions,
  errorsOfFeedback,
  PracticeRequestError,
  practiceItemsOf,
  practiceLibrary,
  recordPracticeAttempt,
  resetPracticeItems,
  savePracticeItem,
  setPracticeItemStatus,
} from './practice'

const rec = (
  resourceId: string,
  exerciseId: string,
  kind: 'drill' | 'lesson',
): KgRecommendation => ({
  resourceId,
  nameVi: `${resourceId} vi`,
  nameEn: null,
  type: 'exercise',
  sqlRef: `exercises:${exerciseId}`,
  bandMatch: 'exact',
  kind,
  path: {
    errorType: { id: 'ERR_ARTICLE', nameVi: 'Lỗi mạo từ', nameEn: null },
    subSkill: { id: 'SUB_ARTICLE', nameVi: 'Mạo từ', nameEn: null },
    criterion: { id: 'CRIT_W_GRA', nameVi: null, nameEn: 'Grammatical Range & Accuracy' },
  },
})

describe('mock "My practice"', () => {
  beforeEach(() => resetPracticeItems())

  it('adds the recommendations of a graded attempt once per resource', () => {
    addSubmissionSuggestions('u1', 'SKILL_W', 'sub-1', [
      rec('RES_W_ARTICLE_01', 'ex-drill', 'drill'),
      rec('RES_W_ARTICLE_01', 'ex-drill', 'drill'),
      rec('RES_LESSON_ARTICLE_01', 'ex-lesson', 'lesson'),
    ])

    const items = practiceItemsOf('u1')
    expect(items).toHaveLength(2)
    expect(items.every((i) => i.status === 'SUGGESTED' && i.sourceRef === 'sub-1')).toBe(true)
    expect(practiceItemsOf('u2')).toEqual([])
  })

  it('marks an item done after an attempt, suggests it again if the error comes back, keeps a hidden one hidden', () => {
    addSubmissionSuggestions('u1', 'SKILL_W', 'sub-1', [
      rec('RES_W_ARTICLE_01', 'ex-drill', 'drill'),
      rec('RES_LESSON_ARTICLE_01', 'ex-lesson', 'lesson'),
    ])
    recordPracticeAttempt('u1', 'ex-drill', 'sub-2', 3, 4)
    const lesson = practiceItemsOf('u1').find((i) => i.resourceId === 'RES_LESSON_ARTICLE_01')!
    setPracticeItemStatus('u1', lesson.id, 'DISMISSED')

    const drill = practiceItemsOf('u1').find((i) => i.resourceId === 'RES_W_ARTICLE_01')!
    expect(drill).toMatchObject({ status: 'DONE', attemptCount: 1, lastPercentage: 75 })

    addSubmissionSuggestions('u1', 'SKILL_W', 'sub-3', [
      rec('RES_W_ARTICLE_01', 'ex-drill', 'drill'),
      rec('RES_LESSON_ARTICLE_01', 'ex-lesson', 'lesson'),
    ])
    const byResource = Object.fromEntries(
      practiceItemsOf('u1').map((i) => [i.resourceId, i.status]),
    )
    expect(byResource).toEqual({
      RES_W_ARTICLE_01: 'SUGGESTED',
      RES_LESSON_ARTICLE_01: 'DISMISSED',
    })
  })

  it('saves a suggestion of the personalization page, and rejects an unknown one', () => {
    const personalization = personalizationFixture({})
    const weakness = personalization.skills[0].weaknesses[0]
    const resource = weakness.resources[0]

    const saved = savePracticeItem(
      'u1',
      {
        resourceId: resource.resourceId,
        skill: 'SKILL_W',
        mode: 'REPAIR',
        errorType: weakness.errorType.id,
      },
      personalization,
    )
    expect(saved).toMatchObject({
      source: 'PERSONALIZATION',
      exerciseId: resource.exerciseId,
      nameVi: resource.nameVi,
    })
    expect(() =>
      savePracticeItem(
        'u1',
        { resourceId: 'RES_NOPE', skill: 'SKILL_W', mode: 'BAND_UP' },
        personalization,
      ),
    ).toThrow(PracticeRequestError)
  })

  it('builds the library from the KG CSV, with the skills derived from the graph', () => {
    addSubmissionSuggestions('u1', 'SKILL_W', 'sub-1', [
      rec('RES_W_ARTICLE_01', '60000000-0000-0000-0000-000000000001', 'drill'),
    ])
    const library = practiceLibrary(
      'u1',
      () => true,
      (id) => (id === '60000000-0000-0000-0000-000000000001' ? 2 : 0),
    )
    const byId = Object.fromEntries(library.map((i) => [i.resourceId, i]))

    expect(library).toHaveLength(117)
    // Articles: a SubSkill of both Grammar criteria
    expect(byId.RES_W_ARTICLE_01).toMatchObject({
      skills: ['SKILL_W', 'SKILL_S'],
      practicedCount: 2,
    })
    expect(byId.RES_W_ARTICLE_01.fixes.map((f) => f.id)).toContain('ERR_ARTICLE')
    expect(byId.RES_W_ARTICLE_01.practiceItemId).not.toBeNull()
    // A topic word list linked to no criterion helps both skills
    expect(byId.RES_TOPIC_EDUCATION_DRILL_01.skills).toEqual(['SKILL_W', 'SKILL_S'])
    expect(byId.RES_TOPIC_EDUCATION_DRILL_01.topics.map((t) => t.id)).toEqual(['TOPIC_EDUCATION'])
    // A Reading strategy reaches its skill through the question type it targets
    expect(byId.RES_R_TFNG_01.skills).toEqual(['SKILL_R'])
    // Only the exercises that exist are listed
    expect(
      practiceLibrary(
        'u1',
        () => false,
        () => 0,
      ),
    ).toEqual([])
  })

  it('reads the error codes of a stored feedback', () => {
    expect(
      errorsOfFeedback({
        criteria: {
          CRIT_W_GRA: { evidence: [{ error_type: 'ERR_ARTICLE' }, { error_type: 'ERR_SVA' }] },
          CRIT_W_LR: { evidence: [{ error_type: 'ERR_ARTICLE' }] },
        },
      }),
    ).toEqual(['ERR_ARTICLE', 'ERR_SVA'])
    expect(errorsOfFeedback(null)).toEqual([])
  })
})
