import { describe, expect, it } from 'vitest'
import {
  groupPracticeItems,
  practiceItemOfExercise,
  practiceItemPath,
  savedResourceIds,
} from './practice'
import type { PracticeItem } from './types'

const base: PracticeItem = {
  id: 'p1',
  resourceId: 'RES_W_ARTICLE_01',
  exerciseId: 'ex-1',
  skill: 'SKILL_W',
  mode: 'REPAIR',
  kind: 'drill',
  nameVi: 'Bài tập mạo từ cơ bản',
  nameEn: null,
  errorType: { id: 'ERR_ARTICLE', nameVi: 'Lỗi mạo từ', nameEn: 'Article' },
  subSkill: null,
  criterion: null,
  reasonVi: null,
  source: 'SUBMISSION',
  sourceRef: 'sub-1',
  status: 'SUGGESTED',
  attemptCount: 0,
  lastSubmissionId: null,
  lastPercentage: null,
  createdAt: '2026-12-01T10:00:00.000Z',
  updatedAt: '2026-12-01T10:00:00.000Z',
  completedAt: null,
}

const item = (over: Partial<PracticeItem>): PracticeItem => ({ ...base, ...over })

describe('groupPracticeItems', () => {
  it('groups by error first, then band-up and topic, keeping the suggested order inside a group', () => {
    const groups = groupPracticeItems([
      item({ id: 'topic', mode: 'TOPIC', errorType: null, updatedAt: '2026-12-05T00:00:00.000Z' }),
      item({ id: 'lesson', kind: 'lesson', createdAt: '2026-12-01T10:00:01.000Z' }),
      item({ id: 'drill', createdAt: '2026-12-01T10:00:00.000Z' }),
      item({ id: 'band', mode: 'BAND_UP', errorType: null }),
      item({
        id: 'sva',
        errorType: { id: 'ERR_SVA', nameVi: 'Lỗi hòa hợp chủ ngữ', nameEn: null },
        updatedAt: '2026-12-03T00:00:00.000Z',
      }),
    ])

    expect(groups.map((g) => g.key)).toEqual([
      'REPAIR:ERR_SVA',
      'REPAIR:ERR_ARTICLE',
      'BAND_UP',
      'TOPIC',
    ])
    expect(groups[1].badge).toBe('Lỗi mạo từ')
    expect(groups[1].items.map((i) => i.id)).toEqual(['drill', 'lesson'])
  })
})

describe('helpers', () => {
  it('finds the visible item of an exercise and the saved resources', () => {
    const items = [
      item({ id: 'a', exerciseId: 'ex-1', status: 'DISMISSED' }),
      item({ id: 'b', resourceId: 'RES_B', exerciseId: 'ex-2', status: 'DONE' }),
    ]
    expect(practiceItemOfExercise(items, 'ex-1')).toBeNull()
    expect(practiceItemOfExercise(items, 'ex-2')?.id).toBe('b')
    expect([...savedResourceIds(items)]).toEqual(['RES_B'])
    expect(practiceItemPath('a b')).toBe('/practice?item=a%20b')
  })
})
