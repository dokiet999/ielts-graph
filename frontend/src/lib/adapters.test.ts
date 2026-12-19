import { describe, expect, it } from 'vitest'
import {
  toBackendAnswers,
  toCourseDetail,
  toCourseSummary,
  toDashboardStats,
  toExercise,
  toExerciseSummaries,
  toLesson,
  toSpeakingResult,
  toSubmission,
  toSubmissionDetail,
  toWritingResult,
} from './adapters'
import type {
  BeCourseDetail,
  BeExercise,
  BeExerciseSummary,
  BeLessonDetail,
  BeMyCourse,
  BeSpeakingResult,
  BeSubmissionDetail,
  BeWritingResult,
} from './backend-types'

const myCourse: BeMyCourse = {
  id: 'c1',
  title: 'IELTS Reading Foundations',
  description: 'Core strategies',
  thumbnail: null,
  difficultyLevel: 'INTERMEDIATE',
  skillFocus: 'READING',
  categoryName: 'Academic',
  teacherId: 't1',
  teacherName: 'Demo Teacher',
  estimatedDuration: 600,
  enrolledAt: '2026-10-10T09:00:00',
  completedAt: null,
  sectionCount: 2,
  exerciseCount: 1,
  completedExerciseCount: 0,
}

describe('course adapters', () => {
  it('maps /courses/my to the course card model', () => {
    const c = toCourseSummary(myCourse)
    expect(c.level).toBe('INTERMEDIATE')
    expect(c.teacher).toEqual({ id: 't1', fullName: 'Demo Teacher', avatarUrl: null })
    expect(c.enrollmentStatus).toBe('IN_PROGRESS')
    expect(
      toCourseSummary({ ...myCourse, completedAt: '2026-10-11T09:00:00' }).enrollmentStatus,
    ).toBe('COMPLETED')
  })

  it('flattens GET /courses/{id} and tolerates anonymous viewers', () => {
    const raw: BeCourseDetail = {
      course: {
        id: 'c1',
        teacherId: 't1',
        teacherName: 'Demo Teacher',
        categoryName: 'Academic',
        title: 'Reading',
        description: null,
        thumbnail: null,
        skillFocus: 'READING',
        difficultyLevel: 'ELEMENTARY',
        estimatedDuration: 480,
      },
      totalLessons: 3,
      exerciseCount: 2,
      completedExerciseCount: null,
      enrollment: null,
      sections: [
        {
          id: 's1',
          title: 'Getting started',
          description: null,
          ordering: 1,
          exerciseCount: 2,
          completedExerciseCount: null,
          lessons: [
            {
              id: 'l1',
              sectionId: 's1',
              title: 'Intro',
              lessonType: 'VIDEO',
              videoDuration: 540,
              ordering: 1,
              exerciseCount: 1,
            },
            {
              id: 'l2',
              sectionId: 's1',
              title: 'Odd',
              lessonType: 'WEIRD',
              videoDuration: null,
              ordering: 2,
            },
          ],
        },
      ],
    }
    const c = toCourseDetail(raw)
    expect(c.enrolledAt).toBeNull()
    expect(c.completedExerciseCount).toBe(0)
    expect(c.sectionCount).toBe(1)
    expect(c.sections[0].courseId).toBe('c1')
    expect(c.sections[0].lessons.map((l) => [l.lessonType, l.exerciseCount])).toEqual([
      ['VIDEO', 1],
      ['TEXT', 0], // unknown lesson types fall back to TEXT so the icon lookup never fails
    ])
  })
})

describe('exercise summaries', () => {
  const summary = (over: Partial<BeExerciseSummary>): BeExerciseSummary => ({
    id: 'e1',
    title: 'Farming in the Sky',
    exerciseType: 'PRACTICE',
    skillType: 'READING',
    timeLimit: 1200,
    ordering: 1,
    questionCount: 13,
    maxScore: '13.00',
    attemptCount: 1,
    bestScore: '9.00',
    lastSubmissionId: 's1',
    ...over,
  })

  it('hides placeholder exercises without questions and coerces numbers', () => {
    const list = toExerciseSummaries([summary({}), summary({ id: 'e2', questionCount: 0 })])
    expect(list.map((e) => e.id)).toEqual(['e1'])
    expect(list[0].bestScore).toBe(9)
    expect(list[0].maxScore).toBe(13)
  })

  it('treats a missing score as "not attempted"', () => {
    const [e] = toExerciseSummaries([
      summary({ bestScore: null, attemptCount: 0, lastSubmissionId: null }),
    ])
    expect(e.bestScore).toBeNull()
    expect(e.attemptCount).toBe(0)
  })

  it('counts only exercises with questions on the lesson', () => {
    const raw: BeLessonDetail = {
      lesson: {
        id: 'l1',
        sectionId: 's1',
        title: 'Skimming',
        lessonType: 'VIDEO',
        videoUrl: 'https://x/v.mp4',
        videoDuration: 720,
        documentUrl: null,
        ordering: 2,
      },
      courseId: 'c1',
      courseTitle: 'Reading',
      sectionId: 's1',
      sectionTitle: 'Getting started',
      exercises: [summary({}), summary({ id: 'e2', questionCount: 0 })],
    }
    const lesson = toLesson(raw)
    expect(lesson.exerciseCount).toBe(1)
    expect(lesson.videoUrl).toBe('https://x/v.mp4')
  })
})

const beExercise: BeExercise = {
  id: 'e1',
  lessonId: 'l1',
  sectionId: 's1',
  courseId: 'c1',
  title: 'Farming in the Sky',
  instruction: null,
  audioUrl: null,
  content: { passageTitle: 'Farming', paragraphs: [{ label: 'A', text: 'Cities...' }] },
  exerciseType: 'PRACTICE',
  skillType: 'READING',
  timeLimit: 1200,
  maxAttempts: 99,
  questionGroups: [
    {
      id: 'g1',
      groupTitle: 'Questions 1-2',
      groupInstruction: 'Choose',
      questionType: 'TRUE_FALSE',
      questionRange: '1-2',
      questions: [
        {
          id: 'q1',
          ordering: 1,
          questionText: 'A',
          questionType: 'TRUE_FALSE',
          points: '1.00',
          options: [
            { id: 'o1', optionText: 'TRUE', ordering: 1 },
            { id: 'o2', optionText: 'FALSE', ordering: 2 },
          ],
        },
        {
          id: 'q2',
          ordering: 2,
          questionText: 'Surname: ______',
          questionType: 'FILL_BLANK',
          points: 1,
          options: [],
        },
      ],
    },
  ],
}

describe('toExercise', () => {
  it('numbers questions by ordering and never invents answers for the practice payload', () => {
    const ex = toExercise(beExercise)
    const [q1, q2] = ex.questionGroups[0].questions
    expect([q1.number, q2.number]).toEqual([1, 2])
    expect(q1.points).toBe(1)
    expect(q1.options[0]).not.toHaveProperty('isCorrect')
    expect(q1).not.toHaveProperty('explanation')
    expect(ex.courseId).toBe('c1')
    expect(ex.sectionId).toBe('s1')
  })

  it('keeps correct options and explanations from the review payload', () => {
    const review: BeExercise = {
      ...beExercise,
      questionGroups: [
        {
          ...beExercise.questionGroups[0],
          questions: [
            {
              ...beExercise.questionGroups[0].questions[0],
              explanation: 'Paragraph B says so.',
              options: [{ id: 'o1', optionText: 'TRUE', ordering: 1, isCorrect: true }],
            },
          ],
        },
      ],
    }
    const q = toExercise(review).questionGroups[0].questions[0]
    expect(q.explanation).toBe('Paragraph B says so.')
    expect(q.options[0].isCorrect).toBe(true)
  })
})

describe('submissions', () => {
  const detail: BeSubmissionDetail = {
    id: 's1',
    exerciseId: 'e1',
    exerciseTitle: 'Farming in the Sky',
    skillType: 'READING',
    exerciseType: 'PRACTICE',
    courseId: 'c1',
    sectionId: 's1',
    attemptNumber: 1,
    status: 'GRADED',
    score: '9.00',
    maxScore: '13.00',
    correctCount: 9,
    questionCount: 13,
    timeSpent: null,
    submittedAt: '2026-10-10T10:15:00',
    answers: { q1: 'o2', q2: 'Thornley' },
    results: [{ questionId: 'q1', correct: true, earned: '1.00' }],
    exercise: beExercise,
  }

  it('coerces numbers and defaults a missing time to 0', () => {
    const s = toSubmission(detail)
    expect([s.score, s.maxScore, s.timeSpent]).toEqual([9, 13, 0])
  })

  it('wraps single option ids into arrays but keeps typed text', () => {
    const d = toSubmissionDetail(detail)
    expect(d.answers).toEqual({ q1: ['o2'], q2: 'Thornley' })
    expect(d.results).toEqual([{ questionId: 'q1', correct: true, earned: 1 }])
  })
})

describe('toBackendAnswers', () => {
  it('sends a single string per question and drops blank answers', () => {
    expect(
      toBackendAnswers({
        q1: ['o2'],
        q2: ['o1', 'o3'],
        q3: 'sponge',
        q4: [],
        q5: '   ',
      }),
    ).toEqual({ q1: 'o2', q2: 'o1', q3: 'sponge' })
  })
})

describe('toDashboardStats', () => {
  it('derives the home statistics and never reports a band for practice', () => {
    const courses = [
      toCourseSummary(myCourse),
      toCourseSummary({ ...myCourse, id: 'c2', completedAt: '2026-10-11T09:00:00' }),
    ]
    const base = toSubmission({
      id: 's0',
      exerciseId: 'e1',
      exerciseTitle: 'x',
      skillType: 'READING',
      exerciseType: 'PRACTICE',
      courseId: null,
      attemptNumber: 1,
      status: 'GRADED',
      score: 1,
      maxScore: 1,
      correctCount: 1,
      questionCount: 1,
      timeSpent: 1,
      submittedAt: '2026-10-10T10:00:00',
    })
    const submissions = ['e1', 'e1', 'e2'].map((exerciseId, i) => ({
      ...base,
      id: `s${i}`,
      exerciseId,
    }))
    const stats = toDashboardStats(courses, submissions)
    expect(stats).toMatchObject({
      courseCount: 2,
      completedCourseCount: 1,
      submissionCount: 3,
      exercisesDone: 2,
      readingBand: null,
      listeningBand: null,
    })

    const mockReading = toSubmission({
      id: 'sm1',
      exerciseId: 'em1',
      exerciseTitle: 'Reading Mock Test 1',
      skillType: 'READING',
      exerciseType: 'MOCK_TEST',
      courseId: 'c1',
      attemptNumber: 1,
      status: 'GRADED',
      score: 10,
      maxScore: 13,
      correctCount: 10,
      questionCount: 13,
      timeSpent: 900,
      submittedAt: '2026-10-12T10:00:00',
    })
    expect(mockReading.bandScore).toBe(7)
    expect(toDashboardStats(courses, [...submissions, mockReading]).readingBand).toBe(7)
  })
})

const rawFeedback = {
  task: 'QT_W2_DISCUSSION',
  overall_band: 6.5,
  criteria: {
    // Deliberately not in display order: the adapter fixes the order.
    CRIT_W_GRA: { band: 6, comment: 'Gra', evidence: [] },
    CRIT_W_TR: {
      band: 7,
      comment: 'Tr',
      evidence: [{ quote: 'a technology', error_type: 'ERR_ARTICLE', suggestion: 'Remove a' }],
    },
    CRIT_W_LR: {
      band: 7,
      feedback: 'Lr via feedback',
      evidence: [{ quote: 'do a decision', error_type: 'ERR_COLLOCATION', comment: 'make' }],
    },
  },
  summary: 'Summary from raw',
  improvements: ['One'],
}

const writingResult: BeWritingResult = {
  submissionId: 'sub-w1',
  exerciseId: 'ex-w1',
  exerciseTitle: 'Writing Task 2',
  attemptNumber: 2,
  overallBand: '6.5',
  outOfCalibrationRange: false,
  status: 'GRADED',
  timeSpent: 900,
  submittedAt: '2026-10-16T10:00:00',
  taskType: 'QT_W2_DISCUSSION',
  summary: 'Summary of the response',
  improvements: ['Of the response'],
  rawFeedback,
}

describe('toWritingResult', () => {
  it('keeps the backend overall band and orders the criteria', () => {
    const { submissionId, attemptNumber, status, feedback } = toWritingResult(writingResult)
    expect(submissionId).toBe('sub-w1')
    expect(attemptNumber).toBe(2)
    expect(status).toBe('GRADED')
    expect(feedback).not.toBeNull()
    expect(feedback!.overallBand).toBe(6.5)
    expect(feedback!.taskType).toBe('QT_W2_DISCUSSION')
    expect(feedback!.criteria.map((c) => c.id)).toEqual(['CRIT_W_TR', 'CRIT_W_LR', 'CRIT_W_GRA'])
    expect(feedback!.summary).toBe('Summary from raw')
    expect(feedback!.improvements).toEqual(['One'])
  })

  it('maps evidence and accepts the older field names', () => {
    const { feedback } = toWritingResult(writingResult)
    const [tr, lr] = feedback!.criteria
    expect(tr.evidence).toEqual([
      { quote: 'a technology', errorType: 'ERR_ARTICLE', suggestion: 'Remove a' },
    ])
    expect(lr.comment).toBe('Lr via feedback')
    expect(lr.evidence[0].suggestion).toBe('make')
  })

  it('falls back to the response fields when there is no raw feedback', () => {
    const { feedback } = toWritingResult({ ...writingResult, rawFeedback: null })
    expect(feedback!.criteria).toEqual([])
    expect(feedback!.summary).toBe('Summary of the response')
    expect(feedback!.improvements).toEqual(['Of the response'])
  })

  it('returns null feedback when the writing submission is still PENDING', () => {
    const res = toWritingResult({
      ...writingResult,
      status: 'PENDING',
      overallBand: null,
      summary: null,
      improvements: null,
      rawFeedback: null,
    })
    expect(res.status).toBe('PENDING')
    expect(res.feedback).toBeNull()
  })
})

describe('toSubmissionDetail for Writing', () => {
  const exercise: BeExercise = {
    id: 'ex-w1',
    lessonId: null,
    title: 'Writing Task 2',
    instruction: 'Discuss both views.',
    audioUrl: null,
    content: null,
    exerciseType: 'PRACTICE',
    skillType: 'WRITING',
    timeLimit: 2400,
    maxAttempts: 5,
    questionGroups: [],
  }
  const detail: BeSubmissionDetail = {
    id: 'sub-w1',
    exerciseId: 'ex-w1',
    exerciseTitle: 'Writing Task 2',
    skillType: 'WRITING',
    exerciseType: 'PRACTICE',
    courseId: null,
    attemptNumber: 1,
    status: 'GRADED',
    score: '6.5',
    maxScore: '9.0',
    correctCount: 0,
    questionCount: 1,
    timeSpent: 600,
    submittedAt: '2026-10-16T10:00:00',
    answers: { essayText: 'My essay.' },
    results: [],
    exercise,
  }

  it('returns the essay and the band, and no feedback the backend did not send', () => {
    const sub = toSubmissionDetail(detail)
    expect(sub.essayText).toBe('My essay.')
    expect(sub.score).toBe(6.5)
    expect(sub.maxScore).toBe(9)
    expect(sub.answers).toEqual({})
    expect(sub.writingFeedback).toBeNull()
  })

  it('reads the structured feedback as soon as the backend returns it', () => {
    const sub = toSubmissionDetail({
      ...detail,
      aiStructuredFeedback: rawFeedback,
      aiFeedback: 'Short summary',
    })
    expect(sub.writingFeedback?.overallBand).toBe(6.5)
    expect(sub.writingFeedback?.criteria).toHaveLength(3)
  })
})

const rawSpeakingFeedback = {
  part: 'QT_S_PART2',
  overall_band: 6.0,
  criteria: {
    CRIT_S_P: { band: 6, comment: 'Pronunciation ok', evidence: [] },
    CRIT_S_FC: {
      band: 6,
      comment: 'Fluency ok',
      evidence: [{ quote: 'Um, I want to talk', error_type: 'ERR_LONG_PAUSE', suggestion: 'Start directly' }],
    },
    CRIT_S_LR: { band: 6, comment: 'Vocab ok', evidence: [] },
    CRIT_S_GRA: { band: 5, comment: 'Grammar ok', evidence: [] },
  },
  summary: 'Speaking summary',
  improvements: ['Practice past tense'],
}

const speakingResult: BeSpeakingResult = {
  submissionId: 'sub-spk-1',
  exerciseId: 'ex-spk-1',
  exerciseTitle: 'Speaking Part 2',
  attemptNumber: 1,
  part: 'QT_S_PART2',
  overallBand: '6.0',
  outOfCalibrationRange: false,
  status: 'GRADED',
  timeSpent: 38,
  submittedAt: '2026-10-20T10:00:00',
  transcript: 'Um, I want to talk about Da Nang.',
  features: {
    duration_sec: 38.4,
    word_count: 79,
    speech_rate_wpm: 123.4,
    pause_count: 3,
    total_pause_sec: 4.2,
    longest_pause_sec: 1.6,
  },
  pronunciation: {
    accuracy: 78.5,
    fluency: 72.0,
    completeness: 96.0,
    prosody: null,
  },
  summary: 'Speaking summary',
  improvements: ['Practice past tense'],
  rawFeedback: rawSpeakingFeedback,
}

describe('toSpeakingResult & toSubmissionDetail for Speaking', () => {
  it('orders speaking criteria and preserves features & nullable prosody', () => {
    const { submissionId, status, feedback } = toSpeakingResult(speakingResult)
    expect(submissionId).toBe('sub-spk-1')
    expect(status).toBe('GRADED')
    expect(feedback).not.toBeNull()
    expect(feedback!.overallBand).toBe(6)
    expect(feedback!.part).toBe('QT_S_PART2')
    expect(feedback!.criteria.map((c) => c.id)).toEqual([
      'CRIT_S_FC',
      'CRIT_S_LR',
      'CRIT_S_GRA',
      'CRIT_S_P',
    ])
    expect(feedback!.features?.speechRateWpm).toBe(123.4)
    expect(feedback!.pronunciation?.accuracy).toBe(78.5)
    expect(feedback!.pronunciation?.prosody).toBeNull()
  })

  it('returns null feedback when speaking submission is queued PENDING', () => {
    const res = toSpeakingResult({
      ...speakingResult,
      status: 'PENDING',
      overallBand: null,
      transcript: null,
      features: null,
      pronunciation: null,
      summary: null,
      improvements: null,
      rawFeedback: null,
    })
    expect(res.status).toBe('PENDING')
    expect(res.feedback).toBeNull()
  })

  it('keeps a missing completeness as null instead of turning it into 0', () => {
    const { feedback } = toSpeakingResult({
      ...speakingResult,
      pronunciation: { accuracy: 78.5, fluency: 72.0, completeness: null, prosody: 68.0 },
    })
    expect(feedback!.pronunciation?.completeness).toBeNull()
    expect(feedback!.pronunciation?.prosody).toBe(68)
  })

  it('keeps a known pronunciation source and drops unknown or missing ones', () => {
    const sourceOf = (source: string | null | undefined) =>
      toSpeakingResult({
        ...speakingResult,
        pronunciation: { accuracy: 78.5, fluency: 72.0, completeness: null, prosody: 68.0, source },
      }).feedback!.pronunciation?.source
    expect(sourceOf('gemini')).toBe('gemini')
    expect(sourceOf('azure')).toBeNull()
    expect(sourceOf('whisper')).toBeNull()
    expect(sourceOf(undefined)).toBeNull()
  })

  it('reconstructs speakingFeedback from stored answers and aiStructuredFeedback', () => {
    const exercise: BeExercise = {
      id: 'ex-spk-1',
      lessonId: null,
      title: 'Speaking Part 2',
      instruction: 'Describe a city.',
      audioUrl: null,
      content: null,
      exerciseType: 'PRACTICE',
      skillType: 'SPEAKING',
      timeLimit: 180,
      maxAttempts: 5,
      questionGroups: [],
    }
    const detail: BeSubmissionDetail = {
      id: 'sub-spk-1',
      exerciseId: 'ex-spk-1',
      exerciseTitle: 'Speaking Part 2',
      skillType: 'SPEAKING',
      exerciseType: 'PRACTICE',
      courseId: null,
      attemptNumber: 1,
      status: 'GRADED',
      score: '6.0',
      maxScore: '9.0',
      correctCount: 0,
      questionCount: 1,
      timeSpent: 38,
      submittedAt: '2026-10-20T10:00:00',
      answers: {
        transcript: 'Um, I want to talk about Da Nang.',
        part: 'QT_S_PART2',
        features: speakingResult.features,
        pronunciation: null,
      },
      results: [],
      exercise,
      aiStructuredFeedback: rawSpeakingFeedback,
      aiFeedback: 'Speaking summary',
    }
    const sub = toSubmissionDetail(detail)
    expect(sub.transcript).toBe('Um, I want to talk about Da Nang.')
    expect(sub.speakingFeedback?.overallBand).toBe(6)
    expect(sub.speakingFeedback?.criteria).toHaveLength(4)
    expect(sub.speakingFeedback?.pronunciation).toBeNull()

    const pendingSub = toSubmissionDetail({
      ...detail,
      status: 'PENDING',
      score: '0',
      aiStructuredFeedback: null,
      aiFeedback: null,
    })
    expect(pendingSub.speakingFeedback).toBeNull()

    const failedSub = toSubmissionDetail({
      ...detail,
      status: 'FAILED',
      score: '0',
      gradingErrorCode: 'LLM_QUOTA_EXHAUSTED',
      aiStructuredFeedback: null,
      aiFeedback: 'LLM_QUOTA_EXHAUSTED',
    })
    expect(failedSub.speakingFeedback).toBeNull()
    expect(failedSub.gradingErrorCode).toBe('LLM_QUOTA_EXHAUSTED')
    expect(failedSub.audioAvailable).toBe(false)

    const archivedSub = toSubmissionDetail({
      ...detail,
      audioAvailable: true,
    })
    expect(archivedSub.audioAvailable).toBe(true)
  })
})
