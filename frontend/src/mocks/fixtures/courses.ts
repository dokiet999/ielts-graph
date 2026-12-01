import reading01 from '@data/exercises/reading/reading-01.json'
import listening01 from '@data/exercises/listening/listening-01.json'
import drills from './drills.json'
import type {
  DifficultyLevel,
  EnrollmentStatus,
  Exercise,
  Lesson,
  Teacher,
  User,
} from '@/lib/types'
import { buildExercise, type RawExercise } from './raw'

/** Same password as the backend demo accounts (migration V4). */
export const DEMO_PASSWORD = 'Demo@123'

export const seedUsers: User[] = [
  {
    id: 'u-demo',
    email: 'demo@ielts.dev',
    fullName: 'Học viên Demo',
    avatarUrl: null,
    bio: null,
    phone: null,
    role: 'STUDENT',
  },
]

const teachers: Record<string, Teacher> = {
  minhAnh: { id: 't-1', fullName: 'Nguyễn Minh Anh', avatarUrl: null },
  hoangLong: { id: 't-2', fullName: 'Trần Hoàng Long', avatarUrl: null },
}

// Public-domain sample clip used as a placeholder lesson video.
const SAMPLE_VIDEO = 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4'

export interface CourseRecord {
  id: string
  title: string
  description: string
  level: DifficultyLevel
  categoryName: string
  teacher: Teacher
  estimatedDuration: number
  enrollmentStatus: EnrollmentStatus
  enrolledAt: string
  completedAt: string | null
  sections: { id: string; title: string; description: string; lessons: Lesson[] }[]
}

const lesson = (
  id: string,
  sectionId: string,
  ordering: number,
  title: string,
  lessonType: Lesson['lessonType'] = 'VIDEO',
): Lesson => ({
  id,
  sectionId,
  title,
  lessonType,
  ordering,
  videoUrl: lessonType === 'VIDEO' ? SAMPLE_VIDEO : null,
  videoDuration: lessonType === 'VIDEO' ? 600 : null,
  documentUrl: null,
  exerciseCount: 0,
})

export const courses: CourseRecord[] = [
  {
    id: 'c-foundation',
    title: 'IELTS Foundation 5.0 - Reading & Listening',
    description:
      'Khóa nền tảng giúp học viên làm quen với cấu trúc đề Reading và Listening, nắm các dạng câu hỏi phổ biến và chiến thuật làm bài cơ bản.',
    level: 'INTERMEDIATE',
    categoryName: 'IELTS Academic',
    teacher: teachers.minhAnh,
    estimatedDuration: 1440,
    enrollmentStatus: 'IN_PROGRESS',
    enrolledAt: '2026-09-01T08:00:00Z',
    completedAt: null,
    sections: [
      {
        id: 's-f1',
        title: 'Reading nền tảng',
        description: 'Skimming, scanning và các dạng câu hỏi Reading cơ bản.',
        lessons: [
          lesson('l-f1-1', 's-f1', 1, 'Kỹ năng skimming & scanning'),
          lesson('l-f1-2', 's-f1', 2, 'Dạng True / False / Not Given'),
        ],
      },
      {
        id: 's-f2',
        title: 'Listening nền tảng',
        description: 'Nghe điền form, nghe mô tả địa điểm và các bẫy thường gặp.',
        lessons: [
          lesson('l-f2-1', 's-f2', 1, 'Nghe điền form & ghi chú'),
          lesson('l-f2-2', 's-f2', 2, 'Nghe mô tả địa điểm'),
        ],
      },
    ],
  },
  {
    id: 'c-intensive',
    title: 'IELTS Intensive 6.5',
    description:
      'Khóa luyện chuyên sâu với đề dài, thời gian thực và các dạng câu hỏi khó như Matching Headings.',
    level: 'UPPER_INTERMEDIATE',
    categoryName: 'IELTS Academic',
    teacher: teachers.hoangLong,
    estimatedDuration: 1800,
    enrollmentStatus: 'IN_PROGRESS',
    enrolledAt: '2026-09-15T08:00:00Z',
    completedAt: null,
    sections: [
      {
        id: 's-i1',
        title: 'Reading chuyên sâu',
        description: 'Matching headings và câu hỏi chọn nhiều đáp án.',
        lessons: [lesson('l-i1-1', 's-i1', 1, 'Matching headings')],
      },
      {
        id: 's-i2',
        title: 'Listening chuyên sâu',
        description: 'Section 2 – độc thoại về địa điểm và dịch vụ.',
        lessons: [lesson('l-i2-1', 's-i2', 1, 'Section 2: mô tả địa điểm')],
      },
      {
        id: 's-i3',
        title: 'Writing Task 2',
        description: 'Viết bài luận nghị luận và đọc nhận xét của AI theo 4 tiêu chí.',
        lessons: [lesson('l-i3-1', 's-i3', 1, 'Discuss both views', 'TEXT')],
      },
      {
        id: 's-i4',
        title: 'Speaking Part 2',
        description: 'Luyện nói theo cue card và nhận phản hồi AI theo 4 tiêu chí IELTS Speaking.',
        lessons: [lesson('l-i4-1', 's-i4', 1, 'Cue Card: Describe a city', 'TEXT')],
      },
    ],
  },
  {
    id: 'c-starter',
    title: 'IELTS Starter 4.0',
    description: 'Khóa khởi động cho người mới bắt đầu làm quen với IELTS.',
    level: 'ELEMENTARY',
    categoryName: 'IELTS Academic',
    teacher: teachers.minhAnh,
    estimatedDuration: 720,
    enrollmentStatus: 'COMPLETED',
    enrolledAt: '2026-06-01T08:00:00Z',
    completedAt: '2026-08-20T08:00:00Z',
    sections: [
      {
        id: 's-st1',
        title: 'Làm quen Reading & Listening',
        description: 'Làm quen với dạng bài Reading qua quiz ngắn.',
        lessons: [
          lesson('l-st1-1', 's-st1', 1, 'Từ nối và paraphrase', 'TEXT'),
          lesson('l-st1-2', 's-st1', 2, 'Bẫy trong Listening', 'TEXT'),
        ],
      },
    ],
  },
]

const place = (
  id: string,
  courseId: string,
  sectionId: string,
  lessonId: string,
  title?: string,
) => ({
  id,
  courseId,
  sectionId,
  lessonId,
  title,
})

const r = (x: unknown) => x as RawExercise

// Every exercise comes from the two sample files in data/exercises (the same content the backend
// seeds in migration V5). The starter course reuses the Reading file as a short LESSON-type quiz so
// quiz mode still has sample data.
const readingQuiz: RawExercise = { ...r(reading01), exerciseType: 'LESSON' }
const readingMock: RawExercise = { ...r(reading01), exerciseType: 'MOCK_TEST' }
const listeningMock: RawExercise = { ...r(listening01), exerciseType: 'MOCK_TEST' }
const readingFinal: RawExercise = { ...r(reading01), exerciseType: 'FINAL_TEST' }
const listeningFinal: RawExercise = { ...r(listening01), exerciseType: 'FINAL_TEST' }

export const exercises: Exercise[] = [
  buildExercise(r(reading01), place('ex-reading-01', 'c-foundation', 's-f1', 'l-f1-1')),
  buildExercise(r(listening01), place('ex-listening-01', 'c-foundation', 's-f2', 'l-f2-1')),

  buildExercise(r(reading01), place('ex-i-reading-01', 'c-intensive', 's-i1', 'l-i1-1')),
  buildExercise(r(listening01), place('ex-i-listening-01', 'c-intensive', 's-i2', 'l-i2-1')),

  // Same essay prompt as the sample Writing exercise the backend seeds in migration V8.
  {
    id: 'ex-i-writing-01',
    lessonId: 'l-i3-1',
    sectionId: 's-i3',
    courseId: 'c-intensive',
    title: 'IELTS Writing Task 2 - Technology and Education',
    instruction:
      'You should spend about 40 minutes on this task. Write about the following topic: Some people believe that online learning is more effective than traditional classroom learning, while others disagree. Discuss both views and give your own opinion. Write at least 250 words.',
    audioUrl: null,
    content: null,
    exerciseType: 'PRACTICE',
    skillType: 'WRITING',
    timeLimit: 2400,
    maxAttempts: 5,
    questionGroups: [],
  },

  {
    id: 'ex-i-speaking-01',
    lessonId: 'l-i4-1',
    sectionId: 's-i4',
    courseId: 'c-intensive',
    title: 'Speaking Part 2 - Describe a city you visited',
    instruction:
      'Describe a city you visited recently that left a strong impression on you. You should say: where it is, when and why you went there, what you did there, and explain why you liked it.',
    audioUrl: null,
    content: null,
    exerciseType: 'PRACTICE',
    skillType: 'SPEAKING',
    timeLimit: 180,
    maxAttempts: 5,
    questionGroups: [],
  },

  // Mock tests for all 4 skills across Foundation and Intensive courses
  buildExercise(
    readingMock,
    place(
      'ex-mock-reading-01',
      'c-foundation',
      's-f1',
      'l-f1-2',
      'Reading Mock Test 1 - Farming in the Sky (Timed)',
    ),
  ),
  buildExercise(
    listeningMock,
    place(
      'ex-mock-listening-01',
      'c-foundation',
      's-f2',
      'l-f2-2',
      'Listening Mock Test 1 - Hotel Reservation (Timed)',
    ),
  ),
  buildExercise(
    readingMock,
    place(
      'ex-i-mock-reading-01',
      'c-intensive',
      's-i1',
      'l-i1-1',
      'Reading Mock Test 1 - The Science of Sleep & Memory',
    ),
  ),
  buildExercise(
    listeningMock,
    place(
      'ex-i-mock-listening-01',
      'c-intensive',
      's-i2',
      'l-i2-1',
      'Listening Mock Test 1 - Oakwood Library Registration',
    ),
  ),
  {
    id: 'ex-i-mock-writing-01',
    lessonId: 'l-i3-1',
    sectionId: 's-i3',
    courseId: 'c-intensive',
    title: 'Writing Mock Test 1 - Remote Work & Urban Life (Task 2)',
    instruction:
      'You should spend about 40 minutes on this task. Write about the following topic: Many companies now allow employees to work from home instead of commuting to offices in big cities. Some people think this trend improves quality of life, while others believe it harms teamwork and urban economies. Discuss both views and give your own opinion. Write at least 250 words.',
    audioUrl: null,
    content: null,
    exerciseType: 'MOCK_TEST',
    skillType: 'WRITING',
    timeLimit: 2400,
    maxAttempts: 10,
    questionGroups: [],
  },
  {
    id: 'ex-i-mock-speaking-01',
    lessonId: 'l-i4-1',
    sectionId: 's-i4',
    courseId: 'c-intensive',
    title: 'Speaking Mock Test 1 - Part 2: An Important Decision',
    instruction:
      'Describe an important decision you made that had a positive result. You should say: what the decision was, when you had to make it, who helped you make it, and explain why it turned out to be a good decision.',
    audioUrl: null,
    content: null,
    exerciseType: 'MOCK_TEST',
    skillType: 'SPEAKING',
    timeLimit: 120,
    maxAttempts: 10,
    questionGroups: [],
  },

  // Final tests (Kiểm tra cuối khóa) — 1 per skill section
  buildExercise(
    readingFinal,
    place(
      'ex-final-reading-01',
      'c-foundation',
      's-f1',
      'l-f1-2',
      'Reading Final Test - Kiểm tra cuối khóa Reading',
    ),
  ),
  buildExercise(
    listeningFinal,
    place(
      'ex-final-listening-01',
      'c-foundation',
      's-f2',
      'l-f2-2',
      'Listening Final Test - Kiểm tra cuối khóa Listening',
    ),
  ),
  buildExercise(
    readingFinal,
    place(
      'ex-i-final-reading-01',
      'c-intensive',
      's-i1',
      'l-i1-1',
      'Reading Final Test - Kiểm tra cuối khóa Reading (Intensive)',
    ),
  ),
  buildExercise(
    listeningFinal,
    place(
      'ex-i-final-listening-01',
      'c-intensive',
      's-i2',
      'l-i2-1',
      'Listening Final Test - Kiểm tra cuối khóa Listening (Intensive)',
    ),
  ),
  {
    id: 'ex-i-final-writing-01',
    lessonId: 'l-i3-1',
    sectionId: 's-i3',
    courseId: 'c-intensive',
    title: 'Writing Final Test - Kiểm tra cuối khóa Writing (Task 2)',
    instruction:
      'You should spend about 40 minutes on this task. Write about the following topic: Artificial intelligence is increasingly used in schools and universities to personalize learning and grade assignments. Do the advantages of this development outweigh the disadvantages? Give reasons for your answer and include any relevant examples from your own knowledge or experience. Write at least 250 words.',
    audioUrl: null,
    content: null,
    exerciseType: 'FINAL_TEST',
    skillType: 'WRITING',
    timeLimit: 2400,
    maxAttempts: 3,
    questionGroups: [],
  },
  {
    id: 'ex-i-final-speaking-01',
    lessonId: 'l-i4-1',
    sectionId: 's-i4',
    courseId: 'c-intensive',
    title: 'Speaking Final Test - Kiểm tra cuối khóa Speaking (Part 2)',
    instruction:
      'Describe a skill you learned during this course that has helped you communicate more effectively in English. You should say: what the skill is, how you practiced it, what challenges you faced, and explain how you will use it in the future.',
    audioUrl: null,
    content: null,
    exerciseType: 'FINAL_TEST',
    skillType: 'SPEAKING',
    timeLimit: 120,
    maxAttempts: 3,
    questionGroups: [],
  },

  buildExercise(
    readingQuiz,
    place('ex-st-quiz-reading-01', 'c-starter', 's-st1', 'l-st1-1', 'Quiz - Farming in the Sky'),
  ),

  // The 21 practice drills the KG recommends (Resource.sql_ref), with the ids and content of
  // migration V13. Like on the backend they belong to no course, so only /run/<id> opens them.
  ...drills.map(({ id, ...raw }) => ({
    ...buildExercise(r(raw), place(id, '', '', '')),
    courseId: null,
    sectionId: null,
    lessonId: null,
  })),
]

/** Submissions created when the mock DB is first initialised: [exerciseId, correct answers, minutes ago]. */
export const seedAttempts: [string, number, number][] = [
  ['ex-st-quiz-reading-01', 11, 60 * 24 * 60],
  ['ex-reading-01', 8, 60 * 24 * 2],
  ['ex-reading-01', 10, 60 * 24],
  ['ex-i-listening-01', 6, 60 * 5],
]
