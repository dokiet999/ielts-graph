// Types mirror the backend schema (db/migration/V1__init_schema.sql) and enums in
// com.ielts.backend.enums. Replace with types generated from /v3/api-docs once the API exists.

export type Role = 'STUDENT' | 'TEACHER' | 'ADMIN'
export type UserStatus = 'PENDING' | 'ACTIVE' | 'LOCKED'
export type ContentStatus = 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED'
export type SkillType = 'LISTENING' | 'READING' | 'WRITING' | 'SPEAKING'
export type ExerciseType = 'LESSON' | 'MOCK_TEST' | 'PRACTICE' | 'FINAL_TEST'
export type DifficultyLevel =
  'BEGINNER' | 'ELEMENTARY' | 'INTERMEDIATE' | 'UPPER_INTERMEDIATE' | 'ADVANCED'
export type QuestionType =
  'MULTIPLE_CHOICE' | 'DROPLIST' | 'FILL_BLANK' | 'TRUE_FALSE' | 'MATCHING' | 'ESSAY' | 'SPEAKING'
export type SubmissionStatus = 'PENDING' | 'GRADING' | 'GRADED' | 'FAILED'
export type GradingMethod = 'AI' | 'TEACHER'
export type ScheduleStatus = 'COMPLETED' | 'PRE_ENROLLED' | 'BEHIND' | 'INACTIVE' | 'ON_TRACK'

export interface User {
  id: string
  username?: string
  email: string | null
  fullName: string
  avatarUrl?: string | null
  bio?: string | null
  phone?: string | null
  role: Role
  status?: UserStatus
}

export interface PagedResult<T> {
  items: T[]
  page: number
  size: number
  total: number
  totalPages: number
}

export interface TeacherAccount {
  id: string
  username: string
  email: string | null
  fullName: string
  phone?: string | null
  bio?: string | null
  role: Role
  status: UserStatus
  isActive: boolean
  emailVerified: boolean
  lockReason?: string | null
  courseCount?: number
  createdAt: string
  updatedAt: string
  temporaryPassword?: string | null
}

export interface CreateTeacherInput {
  username: string
  email: string
  fullName: string
  phone?: string
  bio?: string
  password?: string
}

export interface UpdateTeacherInput {
  email: string
  fullName: string
  phone?: string
  bio?: string
}

export interface Category {
  id: string
  name: string
  slug: string
  description?: string | null
  iconUrl?: string | null
  isActive: boolean
  ordering: number
  courseCount: number
  createdAt: string
  updatedAt: string
}

export interface CategoryInput {
  name: string
  slug?: string
  description?: string
  iconUrl?: string
  isActive: boolean
  ordering: number
}

export interface StudentAccount {
  id: string
  username: string
  email: string | null
  fullName: string
  phone?: string | null
  role: Role
  status: UserStatus
  isActive: boolean
  emailVerified: boolean
  lockReason?: string | null
  enrollmentCount: number
  createdAt: string
  updatedAt: string
}

export interface AdminCourseSummary {
  id: string
  title: string
  description?: string | null
  thumbnail?: string | null
  teacherId: string
  teacherName: string
  categoryId?: string | null
  categoryName?: string | null
  skillFocus?: SkillType | null
  difficultyLevel?: DifficultyLevel | null
  estimatedDuration?: number | null
  maxStudents?: number | null
  startDate?: string | null
  endDate?: string | null
  isFeatured: boolean
  isActive: boolean
  status: ContentStatus
  publishedAt?: string | null
  submittedAt?: string | null
  reviewedAt?: string | null
  reviewNote?: string | null
  deactivationReason?: string | null
  totalLessons: number
  enrollmentCount: number
  createdAt: string
  updatedAt: string
}

export interface ReviewQueueItem {
  id: string
  title: string
  teacherName: string
  skillFocus?: SkillType | null
  status: ContentStatus
  submittedAt: string | null
  waitingDays: number
  reviewedAt?: string | null
  reviewNote?: string | null
  pendingLessonCount?: number | null
  courseId?: string | null
  courseTitle?: string | null
  sectionId?: string | null
  sectionTitle?: string | null
  lessonType?: string | null
}

export interface AdminLessonItem {
  id: string
  sectionId: string
  title: string
  lessonType: string
  videoUrl?: string | null
  videoDuration?: number | null
  documentUrl?: string | null
  ordering: number
  isPreview: boolean
  status: ContentStatus
  exerciseCount?: number
  submittedAt?: string | null
  reviewedAt?: string | null
  reviewNote?: string | null
}

export interface AdminSectionItem {
  id: string
  title: string
  description?: string | null
  ordering: number
  lessons: AdminLessonItem[]
  finalTest?: TeacherExerciseSummary | null
}

export interface AdminCourseDetail {
  id: string
  title: string
  description?: string | null
  thumbnail?: string | null
  teacherId: string
  teacherName: string
  categoryId?: string | null
  categoryName?: string | null
  skillFocus?: SkillType | null
  difficultyLevel?: DifficultyLevel | null
  estimatedDuration?: number | null
  maxStudents?: number | null
  startDate?: string | null
  endDate?: string | null
  enrollmentCount?: number
  isFeatured: boolean
  isActive: boolean
  publishedAt?: string | null
  status: ContentStatus
  submittedAt?: string | null
  reviewedAt?: string | null
  reviewedById?: string | null
  reviewedByName?: string | null
  reviewNote?: string | null
  deactivationReason?: string | null
  createdAt: string
  updatedAt: string
  totalLessons: number
  sections: AdminSectionItem[]
}

export interface TeacherCourseSummary {
  id: string
  title: string
  description?: string | null
  skillFocus?: SkillType | null
  difficultyLevel?: DifficultyLevel | null
  categoryId?: string | null
  categoryName?: string | null
  thumbnail?: string | null
  estimatedDuration?: number | null
  maxStudents?: number | null
  startDate?: string | null
  endDate?: string | null
  enrollmentCount?: number
  status: ContentStatus
  submittedAt?: string | null
  reviewedAt?: string | null
  reviewNote?: string | null
  deactivationReason?: string | null
  publishedAt?: string | null
  isActive: boolean
  totalLessons: number
  pendingLessonCount: number
  createdAt: string
  updatedAt: string
}

export interface TeacherCourseInput {
  categoryId: string
  title: string
  description?: string
  thumbnail?: string
  skillFocus: SkillType
  difficultyLevel: DifficultyLevel
  estimatedDuration?: number
  maxStudents?: number
  startDate?: string
  endDate?: string
}

export interface TeacherSectionInput {
  title: string
  description?: string
  ordering?: number
  dueAt?: string
}

export interface TeacherLessonInput {
  title: string
  lessonType: 'VIDEO' | 'DOCUMENT' | 'TEXT'
  videoUrl?: string
  videoDuration?: number
  documentUrl?: string
  ordering?: number
  isPreview: boolean
}

export interface TeacherExerciseSummary {
  id: string
  lessonId: string
  title: string
  instruction?: string | null
  audioUrl?: string | null
  exerciseType: ExerciseType
  skillType: SkillType
  timeLimit?: number | null
  maxAttempts: number
  passingScore: number
  ordering: number
  dueAt?: string | null
  questionCount: number
  submissionCount: number
  createdAt: string
  updatedAt: string
}

export interface TeacherLessonExercises {
  lessonId: string
  lessonTitle: string
  lessonStatus: ContentStatus
  sectionId: string
  sectionTitle: string
  courseId: string
  courseTitle: string
  courseStatus: ContentStatus
  courseSkillFocus?: SkillType | null
  exercises: TeacherExerciseSummary[]
}

export interface TeacherQuestionOption {
  id?: string
  optionText: string
  isCorrect: boolean
  point?: number
  explanation?: string | null
  ordering?: number
  dueAt?: string
}

export interface TeacherQuestion {
  id?: string
  questionText: string
  questionType: QuestionType
  imageUrl?: string | null
  audioUrl?: string | null
  readingPassage?: string | null
  explanation?: string | null
  points: number
  ordering?: number
  options: TeacherQuestionOption[]
}

export interface TeacherQuestionGroup {
  id?: string | null
  groupTitle?: string | null
  groupInstruction?: string | null
  passageReference?: string | null
  imageUrl?: string | null
  questionType?: QuestionType | null
  questionRange?: string | null
  ordering?: number
  questions: TeacherQuestion[]
}

export interface TeacherExerciseDetail {
  id: string
  lessonId: string
  lessonTitle: string
  lessonStatus: ContentStatus
  sectionId: string
  sectionTitle: string
  courseId: string
  courseTitle: string
  courseStatus: ContentStatus
  title: string
  instruction?: string | null
  audioUrl?: string | null
  content?: Record<string, unknown> | null
  exerciseType: ExerciseType
  skillType: SkillType
  timeLimit?: number | null
  maxAttempts: number
  passingScore: number
  ordering: number
  dueAt?: string | null
  submissionCount: number
  totalQuestions: number
  questionGroups: TeacherQuestionGroup[]
  createdAt: string
  updatedAt: string
}

export interface TeacherExerciseInput {
  title: string
  instruction?: string
  audioUrl?: string
  content?: Record<string, unknown>
  exerciseType: ExerciseType
  skillType: SkillType
  timeLimit?: number
  maxAttempts: number
  passingScore: number
  ordering?: number
  dueAt?: string
}

export interface ReplaceExerciseQuestionsInput {
  questionGroups: Array<{
    groupTitle?: string
    groupInstruction?: string
    passageReference?: string
    imageUrl?: string
    questionType?: QuestionType
    questionRange?: string
    ordering?: number
    questions: Array<{
      questionText: string
      questionType: QuestionType
      imageUrl?: string
      audioUrl?: string
      readingPassage?: string
      explanation?: string
      points: number
      ordering?: number
      options: Array<{
        optionText: string
        isCorrect: boolean
        point?: number
        explanation?: string
        ordering?: number
      }>
    }>
  }>
}

/** `accessToken` is null right after a teacher registers: the account waits for admin approval. */
export interface AuthResponse {
  accessToken: string | null
  user: User
}

/** Login is by username only (no email login). */
export interface LoginInput {
  username: string
  password: string
}

export interface RegisterInput {
  username: string
  password: string
  fullName: string
  email: string
  role: 'STUDENT' | 'TEACHER'
}

export interface ChangePasswordInput {
  currentPassword: string
  newPassword: string
}

export interface Teacher {
  id: string
  fullName: string
  avatarUrl?: string | null
}

export type EnrollmentStatus = 'IN_PROGRESS' | 'COMPLETED'

export interface CourseSummary {
  id: string
  title: string
  description?: string | null
  thumbnail?: string | null
  level: DifficultyLevel
  categoryName?: string | null
  teacher: Teacher
  estimatedDuration?: number | null
  maxStudents?: number | null
  startDate?: string | null
  endDate?: string | null
  enrollmentCount?: number
  enrollmentStatus: EnrollmentStatus
  /** null when the viewer has not joined the course. */
  enrolledAt: string | null
  completedAt?: string | null
  sectionCount: number
  exerciseCount: number
  completedExerciseCount: number
  flashcardDeckCount?: number
  completedFlashcardDeckCount?: number
}

export interface CatalogCourse {
  id: string
  title: string
  description?: string | null
  thumbnail?: string | null
  skillFocus: SkillType
  level: DifficultyLevel
  categoryName?: string | null
  teacher: Teacher
  estimatedDuration?: number | null
  maxStudents?: number | null
  startDate?: string | null
  endDate?: string | null
  enrollmentCount: number
  publishedAt?: string | null
}

export interface LessonSummary {
  id: string
  sectionId: string
  title: string
  lessonType: 'VIDEO' | 'DOCUMENT' | 'TEXT'
  videoDuration?: number | null
  ordering: number
  exerciseCount: number
  flashcardDeckCount?: number
  completed?: boolean
  exercises?: ExerciseSummary[]
}

export interface Section {
  id: string
  courseId: string
  title: string
  description?: string | null
  ordering: number
  /** Band range of the section's prompts; null for introduction and mock-test sections. */
  bandMin: number | null
  bandMax: number | null
  lessons: LessonSummary[]
  exerciseCount: number
  completedExerciseCount: number
  /** Mock tests of the section (in the mock-test tab), not counted in exerciseCount. */
  mockTestCount: number
  flashcardDeckCount?: number
  completedFlashcardDeckCount?: number
}

export interface CourseDetail extends CourseSummary {
  sections: Section[]
  /** Current band of the learner in the course's skill; null without graded attempts. */
  learnerBand: number | null
  /** The band section that fits learnerBand. */
  recommendedSectionId: string | null
}

export interface Lesson extends LessonSummary {
  description?: string | null
  videoUrl?: string | null
  documentUrl?: string | null
}

/** Per-user stats attached to an exercise in list views. */
export interface ExerciseSummary {
  id: string
  lessonId: string | null
  lessonTitle?: string | null
  sectionId: string | null
  title: string
  exerciseType: ExerciseType
  skillType: SkillType
  timeLimit: number | null
  dueAt?: string | null
  questionCount: number
  attemptCount: number
  bestScore: number | null
  maxScore: number
  lastSubmissionId: string | null
}

export interface QuestionOption {
  id: string
  optionText: string
  ordering: number
  /** Only present when reviewing a graded submission. */
  isCorrect?: boolean
}

export interface Question {
  id: string
  /** Question number shown to the learner (1..N across the exercise). */
  number: number
  questionText: string
  questionType: QuestionType
  points: number
  options: QuestionOption[]
  /** Only present when reviewing a graded submission. */
  explanation?: string | null
}

export interface QuestionGroup {
  id: string
  groupTitle: string | null
  groupInstruction: string | null
  questionType: QuestionType
  questionRange: string | null
  imageUrl?: string | null
  questions: Question[]
}

export interface ReadingContent {
  passageTitle: string
  subtitle?: string
  paragraphs: { label?: string; text: string }[]
  /** KG v1 pronunciation drills: sentences to read aloud and record (POST /exercises/{id}/read-aloud). */
  readAloud?: ReadAloudItem[]
}

export interface ReadAloudItem {
  id: string
  text: string
}

/** Feedback on one read-aloud sentence; practice only, nothing is stored. Scores are an AI estimate. */
export interface ReadAloudResult {
  item: string
  referenceText: string
  transcript: string
  /** Share (0-100) of the sentence's words that speech recognition heard, in order. */
  completeness: number | null
  missedWords: string[]
  mispronouncedWords: string[]
  accuracy: number | null
  fluency: number | null
  prosody: number | null
  /** "gemini" when scored; null when pronunciation scoring is off. */
  source: string | null
}

export interface ListeningContent {
  sectionTitle: string
  transcript: { speaker: string; text: string }[]
}

export interface Exercise {
  id: string
  lessonId: string | null
  sectionId: string | null
  courseId: string | null
  title: string
  instruction: string | null
  audioUrl: string | null
  content: ReadingContent | ListeningContent | null
  exerciseType: ExerciseType
  skillType: SkillType
  timeLimit: number | null
  maxAttempts: number
  questionGroups: QuestionGroup[]
}

/** Option ids for choice questions, free text for FILL_BLANK. */
export type AnswerValue = string[] | string
export type Answers = Record<string, AnswerValue>

export interface SubmissionRequest {
  exerciseId: string
  answers: Answers
  timeSpent: number
}

export interface QuestionResult {
  questionId: string
  correct: boolean
  earned: number
}

export interface Submission {
  id: string
  exerciseId: string
  exerciseTitle: string
  skillType: SkillType
  exerciseType: ExerciseType
  courseId: string | null
  sectionId?: string | null
  attemptNumber: number
  status: SubmissionStatus
  score: number
  maxScore: number
  aiScore?: number | null
  teacherScore?: number | null
  teacherFeedback?: string | null
  gradingMethod?: GradingMethod | null
  gradedByName?: string | null
  gradedAt?: string | null
  correctCount: number
  questionCount: number
  bandScore?: number | null
  timeSpent: number
  submittedAt: string
}

export interface SubmissionDetail extends Submission {
  studentId?: string | null
  studentName?: string | null
  studentEmail?: string | null
  answers: Answers
  results: QuestionResult[]
  /** Exercise including correct options and explanations, for review. */
  exercise: Exercise
  /** Writing only: the submitted essay, taken from the stored answers. */
  essayText?: string
  /** Writing only: null when the backend does not return the structured feedback of an old submission. */
  writingFeedback?: WritingFeedback | null
  /** Speaking only: transcript of the learner's spoken answer, taken from the stored answers. */
  transcript?: string
  /** Speaking only: structured feedback and ASR features/pronunciation. */
  speakingFeedback?: SpeakingFeedback | null
  /** Raw AI summary or failure code when async grading failed. */
  aiFeedback?: string | null
  gradingAttempts?: number
  gradingErrorCode?: string | null
  audioAvailable?: boolean
}

export interface SubmissionAudio {
  url: string
  expiresAt: string
}

/** Writing criteria, in the order the result page shows them (ontology v0, Task 2). */
/** CRIT_W_TA for Task 1, CRIT_W_TR for Task 2. */
export type WritingCriterionId =
  'CRIT_W_TA' | 'CRIT_W_TR' | 'CRIT_W_CC' | 'CRIT_W_LR' | 'CRIT_W_GRA'

/** One mistake with the exact quote from the essay, its ErrorType code and how to fix it (FR-8.04). */
export interface WritingEvidence {
  quote: string
  errorType: string
  suggestion: string
}

export interface WritingCriterion {
  id: WritingCriterionId
  /** Integer 0-9. */
  band: number
  comment: string
  evidence: WritingEvidence[]
}

/** Text that is correct but could be better for a higher band; not an error, changes no band. */
export interface WritingUpgrade {
  quote: string
  better: string
  suggestion: string
}

export interface WritingFeedback {
  /** QuestionType id of the essay, e.g. QT_W2_DISCUSSION. */
  taskType: string
  /** Mean of the criterion bands rounded to 0.5, computed by the backend. */
  overallBand: number
  outOfCalibrationRange: boolean
  /** Empty when only the overall band and summary are known. */
  criteria: WritingCriterion[]
  summary: string
  improvements: string[]
  /** Absent in feedback graded before the upgrades existed. */
  upgrades?: WritingUpgrade[]
}

export interface WritingSubmissionRequest {
  exerciseId: string
  essayText: string
  timeSpent: number
}

/** What the backend returns right after submitting an essay (202 PENDING or 200 GRADED). */
export interface WritingSubmitResult {
  submissionId: string
  attemptNumber: number
  status: SubmissionStatus
  feedback: WritingFeedback | null
}

/** Speaking parts and criteria (ontology v0). */
export type SpeakingPartId = 'QT_S_PART1' | 'QT_S_PART2' | 'QT_S_PART3'
export type SpeakingCriterionId = 'CRIT_S_FC' | 'CRIT_S_LR' | 'CRIT_S_GRA' | 'CRIT_S_P'

export interface SpeakingEvidence {
  quote: string
  errorType: string
  suggestion: string
}

export interface SpeakingCriterion {
  id: SpeakingCriterionId
  band: number
  comment: string
  evidence: SpeakingEvidence[]
}

export interface SpeakingFeatures {
  durationSec: number
  wordCount: number
  speechRateWpm: number
  pauseCount: number
  totalPauseSec: number
  longestPauseSec: number
}

export interface SpeakingPronunciation {
  accuracy: number
  fluency: number
  /** null in unscripted mode (no reference text), which is the normal case for IELTS answers. */
  completeness: number | null
  prosody: number | null
  /** gemini: AI estimate from listening to the audio, not an acoustic measurement; null for older submissions. */
  source: PronunciationSource | null
}

export type PronunciationSource = 'gemini'

export interface SpeakingFeedback {
  part: SpeakingPartId
  overallBand: number
  outOfCalibrationRange: boolean
  criteria: SpeakingCriterion[]
  summary: string
  improvements: string[]
  transcript: string
  features: SpeakingFeatures | null
  pronunciation: SpeakingPronunciation | null
}

export interface SpeakingSubmissionRequest {
  exerciseId: string
  audio: Blob | File
  filename?: string
  part?: string | null
  durationSec?: number
}

export interface SpeakingSubmitResult {
  submissionId: string
  attemptNumber: number
  status: SubmissionStatus
  feedback: SpeakingFeedback | null
}

/** Skills the KG recommendations endpoint accepts (ontology v0 Skill ids). */
export type KgSkill = 'SKILL_W' | 'SKILL_S'

export interface KgNodeRef {
  id: string
  nameVi: string | null
  nameEn: string | null
}

/** One practice Resource, same shape as GET /api/kg/recommendations (docs/kg-api-contract.md). */
export interface KgRecommendation {
  resourceId: string
  nameVi: string | null
  nameEn: string | null
  type: string | null
  /** `exercises:<uuid>` or `lessons:<uuid>`. */
  sqlRef: string | null
  bandMatch: 'exact' | 'nearest' | 'any'
  /** Why it was recommended: ErrorType → SubSkill → Criterion. */
  path: { errorType: KgNodeRef; subSkill: KgNodeRef; criterion: KgNodeRef }
  /** KG v1: lesson, drill or strategy. */
  kind?: ResourceKind
  /** KG v1: why this order (a lesson comes first once the learner's drill did not help). */
  trigger?: RecommendationTrigger
  /** Graded attempts of the learner on this exercise. */
  practicedCount?: number
}

export interface KgRecommendations {
  skill: KgSkill
  bandRequested: number | null
  bandApplied: number | null
  /** Grouped by error, in the order of the requested errors. */
  recommendations: KgRecommendation[]
  /** Requested errors with no Resource, or not valid for the skill. */
  unmatchedErrors: string[]
}

export interface KgRecommendationsRequest {
  skill: KgSkill
  errors: string[]
  band?: number
}

export interface CheckAnswerResponse {
  correct: boolean
  correctOptionIds: string[]
  acceptedAnswers: string[]
  explanation: string | null
}

export interface FinalTestSession {
  sessionId: string
  exerciseId: string
  startedAt: string
  expiresAt: string
  remainingSeconds: number
}

export interface FinalTestStatus {
  exercise: ExerciseSummary | null
  unlocked: boolean
  grantExpired: boolean
  deadlineDays: number | null
  unlockedAt: string | null
  grantExpiresAt: string | null
  activeSession: FinalTestSession | null
}

export interface DashboardStats {
  courseCount: number
  completedCourseCount: number
  submissionCount: number
  exercisesDone: number
  readingBand: number | null
  listeningBand: number | null
}

export interface CourseStudentProgressItem {
  studentId: string
  fullName: string
  username: string
  email: string | null
  enrolledAt: string
  completedAt: string | null
  completedExercises: number
  totalExercises: number
  completedFlashcardDecks?: number
  totalFlashcardDecks?: number
  progressPercent: number
  averageScore: number | null
  totalSubmissions: number
  pendingReviewCount: number
  lastSubmittedAt: string | null
  scheduleStatus: ScheduleStatus
}

export interface CourseProgressOverview {
  courseId: string
  courseTitle: string
  maxStudents: number | null
  activeStudentCount: number
  startDate: string | null
  endDate: string | null
  totalExercises: number
  totalFlashcardDecks?: number
  averageProgressPercent: number
  completedCount: number
  behindOrInactiveCount: number
  preEnrolledCount: number
  students: CourseStudentProgressItem[]
}

export interface SectionFinalTestProgress {
  exerciseId: string
  exerciseTitle: string
  unlocked: boolean
  grantExpired: boolean
  deadlineDays: number | null
  unlockedAt: string | null
  grantExpiresAt: string | null
  attemptCount: number
  bestScore: number | null
  latestSubmissionId: string | null
}

export interface ExerciseProgressItem {
  exerciseId: string
  title: string
  exerciseType: ExerciseType
  skillType: SkillType
  questionCount: number
  maxScore: number
  attemptCount: number
  bestScore: number | null
  completed: boolean
  latestSubmissionId: string | null
  latestStatus: SubmissionStatus | null
  lastSubmittedAt: string | null
  hasTeacherFeedback: boolean
}

export interface FlashcardDeckProgressItem {
  deckId: string
  title: string
  cardCount: number
  learnedCards: number
  masteredCards: number
  completed: boolean
  completedAt: string | null
  lastStudiedAt: string | null
}

export interface LessonProgressItem {
  lessonId: string
  title: string
  lessonType: string
  ordering: number
  completedExercises: number
  totalExercises: number
  completedFlashcardDecks?: number
  totalFlashcardDecks?: number
  exercises: ExerciseProgressItem[]
  flashcardDecks?: FlashcardDeckProgressItem[]
}

export interface SectionProgressItem {
  sectionId: string
  title: string
  ordering: number
  completedExercises: number
  totalExercises: number
  completedFlashcardDecks?: number
  totalFlashcardDecks?: number
  finalTest: SectionFinalTestProgress | null
  lessons: LessonProgressItem[]
}

export interface StudentSubmissionHistoryItem {
  id: string
  exerciseId: string
  exerciseTitle: string
  skillType: SkillType
  exerciseType: ExerciseType
  attemptNumber: number
  status: SubmissionStatus
  score: number
  maxScore: number
  aiScore: number | null
  teacherScore: number | null
  teacherFeedback: string | null
  gradingMethod: GradingMethod | null
  gradedByName: string | null
  gradedAt: string | null
  submittedAt: string
  timeSpent: number | null
}

export interface StudentCourseProgressDetail {
  courseId: string
  courseTitle: string
  startDate: string | null
  endDate: string | null
  maxStudents: number | null
  studentId: string
  fullName: string
  username: string
  email: string | null
  enrolledAt: string
  completedAt: string | null
  completedExercises: number
  totalExercises: number
  completedFlashcardDecks?: number
  totalFlashcardDecks?: number
  progressPercent: number
  averageScore: number | null
  lastSubmittedAt: string | null
  scheduleStatus: ScheduleStatus
  sections: SectionProgressItem[]
  submissions: StudentSubmissionHistoryItem[]
}

export interface TeacherSubmissionFeedbackInput {
  teacherScore?: number | null
  teacherFeedback: string
}

export function isReadingContent(c: Exercise['content']): c is ReadingContent {
  return !!c && 'paragraphs' in c
}

export function isListeningContent(c: Exercise['content']): c is ListeningContent {
  return !!c && 'transcript' in c
}

/** Writing Task 1 chart (exercises.content.chart, data/courses/build_courses.py). */
export type Task1Chart =
  | {
      type: 'bar' | 'line'
      title: string
      unit?: string
      categories: string[]
      series: { name: string; values: number[] }[]
    }
  | {
      type: 'pie'
      title: string
      unit?: string
      pies: { label: string; slices: { name: string; value: number }[] }[]
    }
  | {
      type: 'table'
      title: string
      unit?: string
      columns: string[]
      rows: { label: string; values: number[] }[]
    }
  | { type: 'process'; title: string; steps: string[] }
  | { type: 'map'; title: string; maps: { label: string; features: string[] }[] }
  | { type: 'mixed'; title: string; parts: Task1Chart[] }

/** Skills of the personalization tab (the AI-graded ones). */
export type ProfileSkill = 'WRITING' | 'SPEAKING'

/** WEAK: in the latest attempt. IMPROVING: gone from it. RESOLVED: gone from the last 3 attempts. */
export type WeaknessStatus = 'WEAK' | 'IMPROVING' | 'RESOLVED'

export interface BandPoint {
  submissionId: string
  gradedAt: string
  band: number
}

export interface SubSkillProfile {
  subSkill: KgNodeRef
  /** Estimated mastery 0-1, null before any graded attempt touched it. */
  mastery: number | null
  evidence: number | null
}

export interface CriterionProfile {
  criterion: KgNodeRef
  /** Mean band of the last 3 attempts. */
  currentBand: number | null
  /** target - current, null without a target. */
  gap: number | null
  history: BandPoint[]
  subSkills: SubSkillProfile[]
}

/** KG v1 Resource kinds. */
export type ResourceKind = 'lesson' | 'drill' | 'strategy' | 'stretch' | 'model'

export interface PracticeResource {
  resourceId: string
  nameVi: string | null
  nameEn: string | null
  /** KG v1; missing for an old v0 graph. */
  kind?: ResourceKind
  exerciseId: string | null
  fixesError: boolean
  bands: number[]
  practicedCount: number
}

export interface Weakness {
  errorType: KgNodeRef
  subSkill: KgNodeRef
  criterion: KgNodeRef
  status: WeaknessStatus
  occurrences: number
  recentOccurrences: number
  recentWindow: number
  cleanStreak: number
  lastSeenAt: string
  mastery: number | null
  criterionBand: number | null
  targetBand: number | null
  priority: number
  /** A weak prerequisite SubSkill to strengthen first. */
  prerequisite: KgNodeRef | null
  prerequisiteMastery: number | null
  resources: PracticeResource[]
}

export interface CriterionGap {
  criterion: KgNodeRef
  currentBand: number | null
  targetBand: number | null
  gap: number
  /** WEAK or IMPROVING errors of the criterion; 0 means range, not errors, holds the band back. */
  activeErrorCount: number
}

export interface SkillProfile {
  skill: ProfileSkill
  kgSkill: KgSkill
  targetBand: number | null
  currentBand: number | null
  attemptCount: number
  bandHistory: BandPoint[]
  criteria: CriterionProfile[]
  /** Most urgent first; resolved ones last. */
  weaknesses: Weakness[]
  gaps: CriterionGap[]
  /** KG v1: suggestions in three modes; missing with an old backend. */
  recommendations?: Recommendations | null
  /** Why the latest graded attempt is not at the band aimed at; missing with an old backend. */
  latestDiagnosis?: Diagnosis | null
}

export type RecommendationMode = 'REPAIR' | 'BAND_UP' | 'TOPIC'

/**
 * FIRST_STEP: a drill for an active error. LOOP_GUARD: the learner did the drill and the error is still there, so
 * a lesson comes first. NOT_REMEDIABLE: a habit or slip, so a strategy. BAND_REQUIREMENT: the next band needs a
 * weak SubSkill. TOPIC_LEXIS: low Lexical Resource on a topic.
 */
export type RecommendationTrigger =
  'FIRST_STEP' | 'LOOP_GUARD' | 'NOT_REMEDIABLE' | 'BAND_REQUIREMENT' | 'TOPIC_LEXIS' | 'TOPIC_BAND'

/** A prompt of the same topic at the learner's band (topic mode). */
export interface PracticePrompt {
  exerciseId: string
  title: string
  bandMin: number | null
  bandMax: number | null
  attempts: number
}

export interface Recommendation {
  mode: RecommendationMode
  trigger: RecommendationTrigger
  /** The reason, built by the backend from the Knowledge Graph path. */
  reasonVi: string
  /** e.g. ErrorType → SubSkill → Criterion, Criterion → Band 7 → SubSkill, Topic → Criterion. */
  path: KgNodeRef[]
  resource: PracticeResource
  nextBand?: number | null
  descriptorVi?: string | null
  /** TOPIC: a prompt of the topic to practise again. */
  prompt?: PracticePrompt | null
}

export interface Recommendations {
  repair: Recommendation[]
  bandUp: Recommendation[]
  topic: Recommendation[]
}

// ---------------------------------------------------------------- "My practice" tab (GET /api/practice/items)

/** SUBMISSION: from the errors of a graded attempt. PERSONALIZATION: saved by the learner. CHAT: from the chatbot. */
export type PracticeItemSource = 'SUBMISSION' | 'PERSONALIZATION' | 'CHAT'

/** DONE once the learner has a graded attempt on the exercise; DISMISSED when hidden by the learner. */
export type PracticeItemStatus = 'SUGGESTED' | 'DONE' | 'DISMISSED'

export interface PracticeItem {
  id: string
  resourceId: string
  exerciseId: string
  skill: KgSkill
  mode: RecommendationMode
  kind: ResourceKind | null
  nameVi: string | null
  nameEn: string | null
  /** REPAIR: the KG path error → SubSkill → criterion; null otherwise. */
  errorType: KgNodeRef | null
  subSkill: KgNodeRef | null
  criterion: KgNodeRef | null
  reasonVi: string | null
  source: PracticeItemSource
  /** The graded attempt (SUBMISSION) or the chat message (CHAT) that suggested it. */
  sourceRef: string | null
  status: PracticeItemStatus
  attemptCount: number
  lastSubmissionId: string | null
  /** Score of the last graded attempt, 0-100. */
  lastPercentage: number | null
  createdAt: string
  updatedAt: string
  completedAt: string | null
}

// ---------------------------------------------------------------- chatbot (/api/chat)

/** SUBMISSION: opened from one graded attempt; PERSONALIZATION: from the personalization page. */
export type ChatContextType = 'GENERAL' | 'SUBMISSION' | 'PERSONALIZATION'

export type ChatIntent =
  'MY_SUBMISSION' | 'KNOWLEDGE' | 'WHAT_TO_PRACTICE' | 'OUT_OF_SCOPE' | 'REFUSED'

export type ChatSourceType =
  'LESSON' | 'TOPIC_LESSON' | 'MODEL_ANSWER' | 'BAND_DESCRIPTOR' | 'RUBRIC'

/** A passage of the knowledge base the answer used. */
export interface ChatCitation {
  id: string
  title: string | null
  sourceType: ChatSourceType | null
  sourceId: string | null
}

/** A practice exercise the answer suggests (already added to "My practice" when practiceItemId is set). */
export interface ChatSuggestedPractice {
  resourceId: string
  nameVi: string | null
  nameEn: string | null
  kind: ResourceKind | null
  exerciseId: string
  practiceItemId: string | null
  errorType: string | null
  errorName: string | null
}

export interface ChatMessage {
  id: string
  role: 'USER' | 'ASSISTANT'
  content: string
  intent: ChatIntent | null
  citations: ChatCitation[]
  resources: ChatSuggestedPractice[]
  createdAt: string
}

export interface ChatConversation {
  id: string
  contextType: ChatContextType
  contextId: string | null
  title: string | null
  messages: ChatMessage[]
  createdAt: string
  updatedAt: string
}

export interface SendChatMessageResult {
  userMessage: ChatMessage
  assistantMessage: ChatMessage
}

/** Skills of the practice library (a few Resources are for Reading). */
export type LibrarySkill = KgSkill | 'SKILL_R' | 'SKILL_L'

export interface CriterionRef extends KgNodeRef {
  skill: LibrarySkill | null
}

/** GET /api/practice/library: every KG Resource the learner can open, with what it trains. */
export interface PracticeLibraryItem {
  resourceId: string
  exerciseId: string
  nameVi: string | null
  nameEn: string | null
  kind: ResourceKind
  /** Writing and Speaking for grammar and vocabulary shared by both skills. */
  skills: LibrarySkill[]
  subSkills: KgNodeRef[]
  criteria: CriterionRef[]
  bands: number[]
  topics: KgNodeRef[]
  /** Errors it FIXES. */
  fixes: KgNodeRef[]
  /** Graded attempts of the learner on the exercise. */
  practicedCount: number
  /** The item of "My practice" when it is suggested to the learner (not hidden). */
  practiceItemId: string | null
}

/** POST /api/practice/items: name, kind and exercise are read from the Knowledge Graph by the backend. */
export interface SavePracticeItemInput {
  resourceId: string
  skill: KgSkill
  mode: RecommendationMode
  errorType?: string
  reasonVi?: string
}

/**
 * BELOW_TARGET: under the learner's target. TARGET_REACHED / NO_TARGET: the aim is the next half band.
 * TOP_BAND: band 9, nothing to diagnose.
 */
export type DiagnosisStatus = 'BELOW_TARGET' | 'TARGET_REACHED' | 'NO_TARGET' | 'TOP_BAND'

/** ERRORS: errors in the criterion pull it down. RANGE: what the next band requires is missing. */
export type BottleneckCause = 'ERRORS' | 'RANGE'

export interface RaiseStep {
  criterion: KgNodeRef
  fromBand: number
  toBand: number
}

export interface DiagnosisError {
  errorType: KgNodeRef
  count: number
  quote: string | null
  suggestion: string | null
  /** Also in one of the previous attempts. */
  recurring: boolean
  remediable: boolean
}

export interface Bottleneck {
  criterion: KgNodeRef
  band: number
  /** The next band of the criterion, whose descriptor is shown. */
  nextBand: number
  descriptorId: string | null
  /** What the next band requires (KG BandDescriptor). */
  descriptorVi: string | null
  cause: BottleneckCause
  causeVi: string
  errors: DiagnosisError[]
  requiredSubSkills: { subSkill: KgNodeRef; mastery: number | null }[]
  /** Pronunciation estimated without pronunciation scores. */
  indirect: boolean
}

export interface DiagnosisAction {
  type: 'FIX_ERROR' | 'BUILD_RANGE'
  criterion: KgNodeRef
  titleVi: string
  detailVi: string
  resource: PracticeResource | null
}

/** GET /api/personalization/diagnosis/{submissionId}: why one attempt is not at the band aimed at. */
export interface Diagnosis {
  submissionId: string
  skill: ProfileSkill
  kgSkill: KgSkill
  overallBand: number
  targetBand: number | null
  aimBand: number | null
  status: DiagnosisStatus
  headlineVi: string
  /** Criterion raises that bring the overall band to the aim, lowest first. */
  plan: RaiseStep[]
  projectedBand: number | null
  bottlenecks: Bottleneck[]
  actions: DiagnosisAction[]
}

/** Skills that take a target band: the four skills and the overall band. */
export type TargetSkill = 'OVERALL' | 'READING' | 'LISTENING' | ProfileSkill

export interface SkillTarget {
  skill: 'READING' | 'LISTENING' | ProfileSkill
  /** Mean band of the last graded attempts; null without data. */
  currentBand: number | null
  targetBand: number | null
  /** Target that reaches the overall target with the least effort; null without an overall target. */
  suggestedBand: number | null
}

export interface Targets {
  overallTarget: number | null
  /** IELTS overall band from the four current bands; null unless all four are known. */
  currentOverall: number | null
  skills: SkillTarget[]
}

/** GET /api/personalization */
export interface Personalization {
  skills: SkillProfile[]
  /** Missing with an old backend. */
  targets?: Targets | null
}

export type FlashcardDeckType = 'COURSE' | 'PERSONAL'
export type FlashcardMasteryStatus = 'NEW' | 'LEARNING' | 'REVIEWING' | 'MASTERED'
export type FlashcardRating = 'AGAIN' | 'HARD' | 'GOOD' | 'EASY'
export type FlashcardStudyMode = 'DUE' | 'ALL' | 'UNLEARNED' | 'WRONG'
export type AiExtractSourceMode = 'LESSON_CONTENT' | 'CUSTOM_TOPIC' | 'HYBRID'

export interface FlashcardItem {
  id: string
  deckId: string
  term: string
  phonetic?: string | null
  partOfSpeech?: string | null
  definitionVi: string
  definitionEn?: string | null
  exampleSentence?: string | null
  collocations: string[]
  synonyms: string[]
  bandLevel?: string | null
  audioUrl?: string | null
  ordering: number
  masteryStatus: FlashcardMasteryStatus
  easeFactor: number
  intervalDays: number
  repetitions: number
  lapses: number
  lastReviewedAt?: string | null
  nextReviewAt?: string | null
}

export interface FlashcardDeckSummary {
  id: string
  lessonId?: string | null
  lessonTitle?: string | null
  sectionId?: string | null
  courseId?: string | null
  courseTitle?: string | null
  deckType: FlashcardDeckType
  title: string
  description?: string | null
  topicTag?: string | null
  targetBand?: string | null
  aiGenerated: boolean
  ordering: number
  isActive: boolean
  cardCount: number
  learnedCards: number
  masteredCards: number
  dueCards: number
  newCards?: number
  wrongCards?: number
  completedLearnerCount?: number
  completed: boolean
  completedAt?: string | null
  lastStudiedAt?: string | null
}

export interface FlashcardStudySession {
  deck: FlashcardDeckSummary | null
  mode: string
  cards: FlashcardItem[]
}

export interface FlashcardReviewResult {
  card: FlashcardItem
  deck: FlashcardDeckSummary
  deckJustCompleted: boolean
  courseId?: string | null
  courseProgressPercent?: number | null
}

export interface FlashcardHub {
  totalDueCards: number
  totalLearnedCards: number
  totalMasteredCards: number
  reviewedToday: number
  courseDecks: FlashcardDeckSummary[]
  personalDecks: FlashcardDeckSummary[]
}

export interface FlashcardInput {
  term: string
  phonetic?: string
  partOfSpeech?: string
  definitionVi: string
  definitionEn?: string
  exampleSentence?: string
  collocations?: string[]
  synonyms?: string[]
  bandLevel?: string
  audioUrl?: string
  ordering?: number
  dueAt?: string
}

export interface FlashcardDeckInput {
  title: string
  description?: string
  topicTag?: string
  targetBand?: string
  aiGenerated?: boolean
  ordering?: number
  isActive?: boolean
  cards?: FlashcardInput[]
}

export interface QuickSaveFlashcardInput {
  deckId?: string
  term: string
  phonetic?: string
  partOfSpeech?: string
  definitionVi?: string
  definitionEn?: string
  exampleSentence?: string
  audioUrl?: string
}

export interface TeacherFlashcardDeck {
  id: string
  lessonId?: string | null
  title: string
  description?: string | null
  topicTag?: string | null
  targetBand?: string | null
  aiGenerated: boolean
  ordering: number
  isActive: boolean
  createdAt: string
  updatedAt: string
  cards: FlashcardItem[]
}

export interface TeacherLessonFlashcards {
  lessonId: string
  lessonTitle: string
  lessonStatus: ContentStatus
  sectionId: string
  sectionTitle: string
  courseId: string
  courseTitle: string
  courseStatus: ContentStatus
  courseSkillFocus?: SkillType | null
  decks: TeacherFlashcardDeck[]
}

export interface AiExtractFlashcardsInput {
  sourceMode?: AiExtractSourceMode
  topic?: string
  sourceText?: string
  targetBand?: string
  cardCount?: number
}

export interface ExtractedFlashcardDraft {
  term: string
  phonetic?: string | null
  partOfSpeech?: string | null
  definitionVi: string
  definitionEn?: string | null
  exampleSentence?: string | null
  collocations: string[]
  synonyms: string[]
  bandLevel?: string | null
}

export interface AiExtractFlashcardsResponse {
  deckTitle: string
  topicTag?: string | null
  cards: ExtractedFlashcardDraft[]
}

// ---------------------------------------------------------------- Realtime Speaking (F2/F3)

export type ConversationMode = 'SCENARIO' | 'FREE_TALK'
export type VoiceAccent = 'US' | 'UK'
export type VoiceGender = 'FEMALE' | 'MALE'

export interface ScenarioTaskItem {
  id: string
  description: string
  hintEn?: string | null
  keywords: string[]
  ordering: number
}

export interface ScenarioSummary {
  id: string
  title: string
  topic: string
  difficultyLevel: string
  targetBand: number
  context: string
  aiPersona: string
  userRole: string
  defaultAccent: VoiceAccent
  defaultGender: VoiceGender
  targetSubskills: string[]
  recommended: boolean
  matchedWeakSubskills: string[]
  taskCount: number
}

export interface ScenarioDetail extends ScenarioSummary {
  aiOpeningLine: string
  systemPrompt: string
  suggestedVocab: {
    term: string
    definitionVi: string
    exampleSentence?: string
  }[]
  tasks: ScenarioTaskItem[]
}

export interface AcousticMispronouncedWord {
  word: string
  confidence: number
  start: number
  end: number
}

export interface AcousticDetails {
  engine: string
  f0_mean_hz: number
  f0_std_semitones: number
  energy_std_db: number
  voiced_ratio: number
  phonation_ratio: number
  mispronounced_words: AcousticMispronouncedWord[]
  detected_errors: string[]
}

export interface TurnPronunciationScores {
  accuracy: number
  fluency: number
  completeness: number | null
  prosody: number | null
  source: 'gemini' | 'acoustic'
}

export interface TurnGrammarCorrection {
  original: string
  corrected: string
  errorType: string
  explanationVi: string
}

export interface TurnVocabularySuggestion {
  term: string
  definitionVi: string
  exampleSentence?: string
}

export interface ConversationTurnItem {
  id: string
  turnIndex: number
  speaker: 'USER' | 'AI'
  transcript: string
  pronunciationScores?: TurnPronunciationScores | null
  acousticDetails?: AcousticDetails | null
  grammarFeedback?: {
    corrections?: TurnGrammarCorrection[]
    vocabularySuggestions?: TurnVocabularySuggestion[]
  } | null
  firstAudioLatencyMs?: number | null
  createdAt?: string
}

export interface InjectedFlashcardItem {
  cardId: string
  term: string
  definitionVi: string
}

export interface ConversationSessionDetail {
  id: string
  mode: ConversationMode
  scenarioId?: string | null
  scenarioTitle?: string | null
  topic?: string | null
  difficultyLevel?: string | null
  voiceAccent: VoiceAccent
  voiceGender: VoiceGender
  status: 'ACTIVE' | 'COMPLETED' | 'ABORTED'
  completedTaskIds: string[]
  injectedFlashcards: InjectedFlashcardItem[]
  matchedFlashcardIds: string[]
  overallBand?: number | null
  acousticSummary?: {
    accuracy?: number
    fluency?: number
    prosody?: number
    f0StdSemitones?: number
    turnCount?: number
    totalWords?: number
    mispronouncedWords?: AcousticMispronouncedWord[]
    detectedErrors?: string[]
  } | null
  structuredFeedback?: {
    turnCount?: number
    totalWords?: number
    criteriaBands?: Record<string, number>
    detectedErrors?: string[]
    updatedSubskills?: string[]
    vocabularySuggestions?: TurnVocabularySuggestion[]
    summaryVi?: string
  } | null
  startedAt: string
  endedAt?: string | null
  tasks: ScenarioTaskItem[]
  turns: ConversationTurnItem[]
}

export interface WsTicketResponse {
  ticket: string
  expiresInSeconds: number
}
