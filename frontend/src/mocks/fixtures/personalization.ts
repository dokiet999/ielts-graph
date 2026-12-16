import { diagnoseMock } from '../diagnosis'
import type {
  CriterionProfile,
  KgNodeRef,
  Personalization,
  PracticeResource,
  ProfileSkill,
  Recommendation,
  SkillProfile,
  SkillTarget,
  Targets,
  TargetSkill,
  Weakness,
} from '@/lib/types'

// Mock of GET /api/personalization, close to what the backend returns for the V16 demo learner.

const n = (id: string, nameVi: string, nameEn: string): KgNodeRef => ({ id, nameVi, nameEn })

const GRA = n('CRIT_W_GRA', 'Phạm vi và độ chính xác ngữ pháp', 'Grammatical Range & Accuracy')
const LR = n('CRIT_W_LR', 'Nguồn từ vựng', 'Lexical Resource')
const TR = n('CRIT_W_TR', 'Đáp ứng đề bài', 'Task Response')
const CC = n('CRIT_W_CC', 'Mạch lạc và liên kết', 'Coherence & Cohesion')
const S_FC = n('CRIT_S_FC', 'Độ trôi chảy và mạch lạc', 'Fluency & Coherence')
const S_GRA = n('CRIT_S_GRA', 'Phạm vi và độ chính xác ngữ pháp', 'Grammatical Range & Accuracy')

const DATES = [
  '2026-09-14',
  '2026-09-21',
  '2026-09-28',
  '2026-10-05',
  '2026-10-12',
  '2026-10-19',
  '2026-10-26',
  '2026-11-02',
]
const W_BANDS = [5.5, 6, 6, 6, 6.5, 6.5, 7, 6.5]

const weakness = (
  w: Partial<Weakness> & Pick<Weakness, 'errorType' | 'subSkill' | 'criterion' | 'status'>,
): Weakness => ({
  occurrences: 1,
  recentOccurrences: 0,
  recentWindow: 3,
  cleanStreak: 0,
  lastSeenAt: '2026-11-02T20:00:00',
  mastery: 0.5,
  criterionBand: 6,
  targetBand: null,
  priority: 0.4,
  prerequisite: null,
  prerequisiteMastery: null,
  resources: [],
  ...w,
})

const res = (
  r: Partial<PracticeResource> & Pick<PracticeResource, 'resourceId' | 'nameVi' | 'kind'>,
): PracticeResource => ({
  nameEn: null,
  exerciseId: null,
  fixesError: false,
  bands: [6, 7],
  practicedCount: 0,
  ...r,
})

const rec = (r: Recommendation): Recommendation => r

// KG v1 recommendations (three modes), as the backend builds them for this learner
const WRITING_RECS = {
  repair: [
    rec({
      mode: 'REPAIR',
      trigger: 'LOOP_GUARD',
      reasonVi:
        'Bạn đã làm bài luyện cho lỗi "Kết hợp từ không tự nhiên" 2 lần nhưng lỗi vẫn có trong bài gần nhất. Hãy xem lại phần giải thích trước khi luyện tiếp.',
      path: [
        n('ERR_COLLOCATION', 'Kết hợp từ không tự nhiên', 'Unnatural collocation'),
        n('SUB_COLLOCATION', 'Kết hợp từ (collocation)', 'Collocation'),
        LR,
      ],
      resource: res({
        resourceId: 'RES_LESSON_COLLOCATION_01',
        nameVi: 'Bài giải thích: Kết hợp từ tự nhiên',
        kind: 'lesson',
        exerciseId: 'a203a373-4799-5b72-b517-fa54e4248fe8',
        fixesError: true,
      }),
    }),
    rec({
      mode: 'REPAIR',
      trigger: 'FIRST_STEP',
      reasonVi:
        'Lỗi "Ý chưa được phát triển" có trong 2/3 bài gần nhất, ảnh hưởng tới kỹ năng Phát triển ý (Task Response).',
      path: [
        n('ERR_UNDERDEVELOPED', 'Ý chưa được phát triển', 'Underdeveloped ideas'),
        n('SUB_IDEA_DEV', 'Phát triển ý', 'Idea development'),
        TR,
      ],
      resource: res({
        resourceId: 'RES_W2_IDEA_DEV_01',
        nameVi: 'Luyện phát triển ý và dẫn chứng',
        kind: 'drill',
        exerciseId: '60000000-0000-0000-0000-000000000017',
        fixesError: true,
        bands: [6],
      }),
    }),
  ],
  bandUp: [
    rec({
      mode: 'BAND_UP',
      trigger: 'BAND_REQUIREMENT',
      reasonVi:
        'Lexical Resource của bạn hiện ở band 6.0. Band 7 cần: dùng từ ít phổ biến, có ý thức về văn phong và collocation. Kỹ năng nên luyện: Dùng từ ít phổ biến (chưa có dữ liệu về kỹ năng này).',
      path: [
        LR,
        n('BD_W_LR_7', 'Band 7', 'Band 7'),
        n('SUB_LESS_COMMON_VOCAB', 'Dùng từ ít phổ biến', 'Less common vocabulary'),
      ],
      resource: res({
        resourceId: 'RES_STRETCH_W_LR_01',
        nameVi: 'Nâng band: từ vựng chính xác hơn',
        kind: 'stretch',
        exerciseId: 'eaa2c22a-c30c-5838-8ca2-2f99e7e637ed',
        bands: [6, 7, 8],
      }),
      nextBand: 7,
      descriptorVi: 'Vốn từ đủ để diễn đạt linh hoạt và chính xác.',
    }),
    rec({
      mode: 'BAND_UP',
      trigger: 'BAND_REQUIREMENT',
      reasonVi:
        'Grammatical Range & Accuracy của bạn hiện ở band 6.7. Band 7 cần: dùng nhiều cấu trúc phức; nhiều câu không lỗi. Kỹ năng nên luyện: Đa dạng cấu trúc ngữ pháp (chưa có dữ liệu về kỹ năng này).',
      path: [
        GRA,
        n('BD_W_GRA_7', 'Band 7', 'Band 7'),
        n('SUB_GRAMMAR_RANGE', 'Đa dạng cấu trúc ngữ pháp', 'Range of grammatical structures'),
      ],
      resource: res({
        resourceId: 'RES_STRETCH_W_GRA_01',
        nameVi: 'Nâng band: cấu trúc câu đa dạng',
        kind: 'stretch',
        exerciseId: 'f72b7c3a-be22-5716-9924-444fe6b0123e',
        bands: [6, 7, 8],
      }),
      nextBand: 7,
      descriptorVi: 'Dùng nhiều cấu trúc phức; nhiều câu không lỗi.',
    }),
  ],
  topic: [
    rec({
      mode: 'TOPIC',
      trigger: 'TOPIC_LEXIS',
      reasonVi:
        '2 bài về chủ đề Môi trường có Lexical Resource trung bình 5.5, thấp hơn mức chung của bạn (6.0); lỗi từ vựng: Kết hợp từ không tự nhiên.',
      path: [n('TOPIC_ENVIRONMENT', 'Môi trường', 'Environment'), LR],
      resource: res({
        resourceId: 'RES_TOPIC_ENVIRONMENT_LESSON_01',
        nameVi: 'Từ vựng chủ đề Môi trường',
        kind: 'lesson',
        exerciseId: '450f6310-7704-5c59-baf6-7bc4a0e15232',
        bands: [5, 6, 7],
      }),
    }),
  ],
}

const PAUSE_STRATEGY = res({
  resourceId: 'RES_S_PAUSE_STRAT_01',
  nameVi: 'Mẹo tránh ngập ngừng lâu',
  kind: 'strategy',
  exerciseId: 'e9b85088-1982-5aae-b083-3d734d81186c',
  fixesError: true,
  bands: [4, 5, 6, 7],
})

const SPEAKING_RECS = {
  repair: [
    rec({
      mode: 'REPAIR',
      trigger: 'NOT_REMEDIABLE',
      reasonVi:
        'Lỗi "Ngập ngừng kéo dài" thường là thói quen hoặc sơ suất, một bài luyện ngắn khó sửa được. Hãy xem mẹo để thay đổi cách làm bài.',
      path: [
        n('ERR_LONG_PAUSE', 'Ngập ngừng kéo dài', 'Long pause'),
        n('SUB_FLUENCY', 'Độ trôi chảy', 'Fluency'),
        S_FC,
      ],
      resource: PAUSE_STRATEGY,
    }),
  ],
  bandUp: [
    rec({
      mode: 'BAND_UP',
      trigger: 'BAND_REQUIREMENT',
      reasonVi:
        'Fluency & Coherence của bạn hiện ở band 6.0. Band 7 cần: nói dài không gắng sức và không mất mạch. Kỹ năng nên luyện: Độ trôi chảy (mức nắm vững hiện tại 13%).',
      path: [S_FC, n('BD_S_FC_7', 'Band 7', 'Band 7'), n('SUB_FLUENCY', 'Độ trôi chảy', 'Fluency')],
      resource: res({
        resourceId: 'RES_STRETCH_S_FC_01',
        nameVi: 'Nâng band: trả lời Part 3 dài và mạch lạc',
        kind: 'stretch',
        exerciseId: '339657ca-85f8-5cbb-acc3-0dbbb0d5d107',
        bands: [6, 7, 8],
      }),
      nextBand: 7,
      descriptorVi: 'Nói dài không gắng sức và không mất mạch.',
    }),
  ],
  topic: [],
}

function criterion(
  c: KgNodeRef,
  band: number | null,
  subs: [string, string, number | null][],
): CriterionProfile {
  return {
    criterion: c,
    currentBand: band,
    gap: null,
    history: [],
    subSkills: subs.map(([id, name, mastery]) => ({
      subSkill: n(id, name, name),
      mastery,
      evidence: mastery === null ? null : 6,
    })),
  }
}

function writing(): SkillProfile {
  return {
    skill: 'WRITING',
    kgSkill: 'SKILL_W',
    targetBand: null,
    currentBand: 6.67,
    attemptCount: 8,
    bandHistory: DATES.map((d, i) => ({
      submissionId: `91000000-0000-0000-0000-00000000000${i + 1}`,
      gradedAt: `${d}T20:00:00`,
      band: W_BANDS[i],
    })),
    criteria: [
      criterion(TR, 6.67, [
        ['SUB_TASK_ADDRESS', 'Trả lời đủ đề', 0.81],
        ['SUB_POSITION', 'Nêu quan điểm', 0.81],
        ['SUB_IDEA_DEV', 'Phát triển ý', 0.36],
      ]),
      criterion(CC, 6.67, [
        ['SUB_LINKING', 'Từ nối', 0.55],
        ['SUB_PARAGRAPHING', 'Chia đoạn', 0.81],
        ['SUB_REFERENCING', 'Tham chiếu', 0.81],
      ]),
      criterion(LR, 6, [
        ['SUB_WORD_CHOICE', 'Chọn từ', 0.68],
        ['SUB_COLLOCATION', 'Kết hợp từ (collocation)', 0.41],
        ['SUB_PARAPHRASE', 'Diễn đạt lại (paraphrase)', 0.77],
      ]),
      criterion(GRA, 6.67, [
        ['SUB_ARTICLE', 'Mạo từ', 0.53],
        ['SUB_VERB_TENSE', 'Thì động từ', 0.26],
        ['SUB_AGREEMENT', 'Hòa hợp chủ - vị, số ít/số nhiều', 0.42],
        ['SUB_COMPLEX_SENTENCE', 'Câu phức', 0.68],
      ]),
    ],
    weaknesses: [
      weakness({
        errorType: n('ERR_COLLOCATION', 'Kết hợp từ không tự nhiên', 'Unnatural collocation'),
        subSkill: n('SUB_COLLOCATION', 'Kết hợp từ (collocation)', 'Collocation'),
        criterion: LR,
        status: 'WEAK',
        occurrences: 6,
        recentOccurrences: 2,
        mastery: 0.405,
        criterionBand: 6,
        priority: 0.497,
        resources: [
          {
            resourceId: 'RES_L_COLLOCATION_01',
            nameVi: 'Bài tập kết hợp từ (collocation)',
            nameEn: 'Collocation exercise',
            exerciseId: '60000000-0000-0000-0000-000000000008',
            kind: 'drill',
            fixesError: true,
            bands: [6],
            practicedCount: 0,
          },
        ],
      }),
      weakness({
        errorType: n('ERR_UNDERDEVELOPED', 'Ý chưa được phát triển', 'Underdeveloped ideas'),
        subSkill: n('SUB_IDEA_DEV', 'Phát triển ý', 'Idea development'),
        criterion: TR,
        status: 'WEAK',
        occurrences: 4,
        recentOccurrences: 2,
        mastery: 0.36,
        criterionBand: 6.67,
        priority: 0.52,
        resources: [
          {
            resourceId: 'RES_W2_IDEA_DEV_01',
            nameVi: 'Luyện phát triển ý và dẫn chứng',
            nameEn: 'Idea development',
            exerciseId: '60000000-0000-0000-0000-000000000017',
            kind: 'drill',
            fixesError: true,
            bands: [6],
            practicedCount: 0,
          },
        ],
      }),
      weakness({
        errorType: n('ERR_SENT_STRUCTURE', 'Lỗi cấu trúc câu phức', 'Sentence structure error'),
        subSkill: n('SUB_COMPLEX_SENTENCE', 'Câu phức', 'Complex sentences'),
        criterion: GRA,
        status: 'WEAK',
        occurrences: 2,
        recentOccurrences: 1,
        mastery: 0.682,
        criterionBand: 6.67,
        priority: 0.26,
        prerequisite: n('SUB_VERB_TENSE', 'Thì động từ', 'Verb tense'),
        prerequisiteMastery: 0.256,
        resources: [
          {
            resourceId: 'RES_G_COMPLEX_01',
            nameVi: 'Bài tập câu phức',
            nameEn: 'Complex sentences',
            exerciseId: '60000000-0000-0000-0000-000000000005',
            kind: 'drill',
            fixesError: true,
            bands: [6],
            practicedCount: 1,
          },
        ],
      }),
      weakness({
        errorType: n('ERR_VERB_TENSE', 'Lỗi thì động từ', 'Verb tense error'),
        subSkill: n('SUB_VERB_TENSE', 'Thì động từ', 'Verb tense'),
        criterion: GRA,
        status: 'IMPROVING',
        occurrences: 5,
        recentOccurrences: 1,
        cleanStreak: 1,
        lastSeenAt: '2026-10-26T20:00:00',
        mastery: 0.256,
        criterionBand: 6.67,
        priority: 0.47,
        resources: [
          {
            resourceId: 'RES_G_VERB_TENSE_01',
            nameVi: 'Bài tập thì động từ',
            nameEn: 'Verb tense exercise',
            exerciseId: '60000000-0000-0000-0000-000000000002',
            kind: 'drill',
            fixesError: true,
            bands: [5],
            practicedCount: 0,
          },
        ],
      }),
      weakness({
        errorType: n('ERR_ARTICLE', 'Lỗi mạo từ', 'Article error'),
        subSkill: n('SUB_ARTICLE', 'Mạo từ', 'Articles'),
        criterion: GRA,
        status: 'RESOLVED',
        occurrences: 4,
        cleanStreak: 4,
        lastSeenAt: '2026-10-05T20:00:00',
        mastery: 0.534,
        criterionBand: 6.67,
        priority: 0.27,
      }),
    ],
    gaps: [],
    recommendations: WRITING_RECS,
  }
}

function speaking(): SkillProfile {
  return {
    skill: 'SPEAKING',
    kgSkill: 'SKILL_S',
    targetBand: null,
    currentBand: 6.17,
    attemptCount: 6,
    bandHistory: [5.5, 5.5, 6, 6, 6, 6.5].map((band, i) => ({
      submissionId: `92000000-0000-0000-0000-00000000000${i + 1}`,
      gradedAt: `2026-10-0${i + 1}T21:00:00`,
      band,
    })),
    criteria: [
      criterion(S_FC, 6, [
        ['SUB_FLUENCY', 'Độ trôi chảy', 0.13],
        ['SUB_DISCOURSE_MARKER', 'Từ nối khi nói', 0.77],
        ['SUB_ANSWER_EXTEND', 'Mở rộng câu trả lời', 0.37],
      ]),
      criterion(S_GRA, 6, [
        ['SUB_VERB_TENSE', 'Thì động từ', 0.26],
        ['SUB_AGREEMENT', 'Hòa hợp chủ - vị, số ít/số nhiều', 0.42],
      ]),
    ],
    weaknesses: [
      weakness({
        errorType: n('ERR_LONG_PAUSE', 'Ngập ngừng kéo dài', 'Long pause'),
        subSkill: n('SUB_FLUENCY', 'Độ trôi chảy', 'Fluency'),
        criterion: S_FC,
        status: 'WEAK',
        occurrences: 6,
        recentOccurrences: 3,
        lastSeenAt: '2026-11-09T21:00:00',
        mastery: 0.125,
        criterionBand: 6,
        priority: 0.74,
        resources: [PAUSE_STRATEGY],
      }),
      weakness({
        errorType: n('ERR_SHORT_ANSWER', 'Câu trả lời quá ngắn', 'Answer too short'),
        subSkill: n('SUB_ANSWER_EXTEND', 'Mở rộng câu trả lời', 'Extending answers'),
        criterion: S_FC,
        status: 'RESOLVED',
        occurrences: 3,
        cleanStreak: 3,
        lastSeenAt: '2026-10-08T21:00:00',
        mastery: 0.371,
      }),
    ],
    gaps: [],
    recommendations: SPEAKING_RECS,
  }
}

/** Structured feedback of the latest attempt of each skill, for its diagnosis. */
const LATEST_FEEDBACK: Record<ProfileSkill, { id: string; feedback: Record<string, unknown> }> = {
  WRITING: {
    id: '91000000-0000-0000-0000-000000000008',
    feedback: {
      criteria: {
        CRIT_W_TR: { band: 7, evidence: [] },
        CRIT_W_CC: { band: 7, evidence: [] },
        CRIT_W_LR: {
          band: 6,
          evidence: [
            {
              error_type: 'ERR_COLLOCATION',
              quote: 'young people have to do a decision about their future',
              suggestion: 'Collocation đúng là "make a decision".',
            },
          ],
        },
        CRIT_W_GRA: {
          band: 6,
          evidence: [
            {
              error_type: 'ERR_SVA',
              quote: 'People is more interested in convenience',
              suggestion:
                'Chủ ngữ "people" là số nhiều: "People are more interested in convenience."',
            },
            {
              error_type: 'ERR_VERB_TENSE',
              quote: 'In the past, most families live in small villages',
              suggestion: 'Dùng quá khứ đơn: "most families lived".',
            },
          ],
        },
      },
    },
  },
  SPEAKING: {
    id: '92000000-0000-0000-0000-000000000006',
    feedback: {
      criteria: {
        CRIT_S_FC: {
          band: 6,
          evidence: [
            {
              error_type: 'ERR_LONG_PAUSE',
              quote: 'I think... um... the city',
              suggestion: 'Dùng cụm câu đệm thay vì im lặng.',
            },
          ],
        },
        CRIT_S_LR: { band: 7, evidence: [] },
        CRIT_S_GRA: { band: 6, evidence: [] },
        CRIT_S_P: { band: 7, evidence: [] },
      },
    },
  },
}

/** Fills the gaps from the target the same way the backend does. */
function withTarget(profile: SkillProfile, target: number | null): SkillProfile {
  const criteria = profile.criteria.map((c) => ({
    ...c,
    gap:
      target !== null && c.currentBand !== null
        ? Math.round((target - c.currentBand) * 100) / 100
        : null,
  }))
  const gaps = criteria
    .filter((c) => c.gap !== null && c.gap > 0)
    .map((c) => ({
      criterion: c.criterion,
      currentBand: c.currentBand,
      targetBand: target,
      gap: c.gap as number,
      activeErrorCount: profile.weaknesses.filter(
        (w) => w.status !== 'RESOLVED' && w.criterion.id === c.criterion.id,
      ).length,
    }))
    .sort((a, b) => b.gap - a.gap)
  return {
    ...profile,
    targetBand: target,
    criteria,
    gaps,
    weaknesses: profile.weaknesses.map((w) => ({ ...w, targetBand: target })),
    latestDiagnosis: diagnoseMock(
      LATEST_FEEDBACK[profile.skill].id,
      profile.skill,
      LATEST_FEEDBACK[profile.skill].feedback,
      target,
      new Set(profile.weaknesses.filter((w) => w.occurrences > 1).map((w) => w.errorType.id)),
    ),
  }
}

/** Same split as the backend (TargetPlanner): lowest skill up by 0.5 until the overall band is reached. */
const MOCK_CURRENT: Record<SkillTarget['skill'], number | null> = {
  READING: 7.0,
  LISTENING: 7.5,
  WRITING: 6.67,
  SPEAKING: 6.17,
}
const ieltsOverall = (bands: number[]) =>
  Math.round((bands.reduce((s, b) => s + b, 0) / bands.length) * 2) / 2

function targetsOf(targets: Partial<Record<TargetSkill, number>>): Targets {
  const order = ['READING', 'LISTENING', 'WRITING', 'SPEAKING'] as const
  const overall = targets.OVERALL ?? null
  const working = order.map((s) =>
    MOCK_CURRENT[s] !== null ? Math.floor(MOCK_CURRENT[s]! * 2) / 2 : (overall ?? 6),
  )
  const raises = order.map(() => 0)
  for (let i = 0; overall !== null && i < 64 && ieltsOverall(working) < overall; i++) {
    let lowest = -1
    working.forEach((b, j) => {
      if (b >= 9) return
      if (
        lowest < 0 ||
        b < working[lowest] ||
        (b === working[lowest] && raises[j] < raises[lowest])
      )
        lowest = j
    })
    if (lowest < 0) break
    working[lowest] += 0.5
    raises[lowest] += 1
  }
  return {
    overallTarget: overall,
    currentOverall: ieltsOverall(order.map((s) => MOCK_CURRENT[s]!)),
    skills: order.map((skill, j) => ({
      skill,
      currentBand: MOCK_CURRENT[skill],
      targetBand: targets[skill] ?? null,
      suggestedBand: overall !== null ? working[j] : null,
    })),
  }
}

export function personalizationFixture(
  targets: Partial<Record<TargetSkill, number>>,
): Personalization {
  return {
    skills: [
      withTarget(writing(), targets.WRITING ?? null),
      withTarget(speaking(), targets.SPEAKING ?? null),
    ],
    targets: targetsOf(targets),
  }
}
