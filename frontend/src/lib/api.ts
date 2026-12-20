import axios from 'axios'
import { useAuthStore } from '@/stores/auth'
import {
  toBackendAnswers,
  toCatalogCourse,
  toCourseDetail,
  toCourseSummary,
  toDashboardStats,
  toExercise,
  toExerciseSummaries,
  toFinalTestSession,
  toFinalTestStatus,
  toFlashcardDeckSummary,
  toFlashcardHub,
  toFlashcardItem,
  toFlashcardReviewResult,
  toFlashcardStudySession,
  toLesson,
  toSpeakingResult,
  toSubmission,
  toSubmissionDetail,
  toWritingResult,
} from './adapters'
import type {
  BeAdminCourseDetail,
  BeAdminCourseSummary,
  BeAdminLesson,
  BeAdminSection,
  BeBaseResponse,
  BeCategory,
  BeCourse,
  BeCourseDetail,
  BeCourseProgressOverview,
  BeExercise,
  BeExerciseSummary,
  BeFinalTestSession,
  BeFinalTestStatus,
  BeFlashcardDeckSummary,
  BeFlashcardHub,
  BeFlashcardItem,
  BeFlashcardReviewResult,
  BeFlashcardStudySession,
  BeLessonDetail,
  BeMyCourse,
  BeReviewQueueItem,
  BeSectionFinalTestProgress,
  BeSpeakingResult,
  BeStudentAccount,
  BeStudentCourseProgressDetail,
  BeSubmissionAudio,
  BeSubmissionDetail,
  BeSubmissionSummary,
  BeSubmitResult,
  BeTeacherAccount,
  BeTeacherCourseSummary,
  BeTeacherExerciseDetail,
  BeTeacherFlashcardDeck,
  BeTeacherLessonExercises,
  BeTeacherLessonFlashcards,
  BeAiExtractFlashcardsResponse,
  BeAuthResponse,
  BeUser,
  BeWritingResult,
} from './backend-types'
import type {
  ChatContextType,
  ChatConversation,
  SendChatMessageResult,
  AdminCourseDetail,
  AdminCourseSummary,
  AdminLessonItem,
  AdminSectionItem,
  AiExtractFlashcardsInput,
  AiExtractFlashcardsResponse,
  AnswerValue,
  AuthResponse,
  ChangePasswordInput,
  CatalogCourse,
  Category,
  CategoryInput,
  CheckAnswerResponse,
  ContentStatus,
  ConversationSessionDetail,
  CourseProgressOverview,
  CreateTeacherInput,
  ExerciseType,
  FlashcardDeckInput,
  FlashcardDeckSummary,
  FlashcardInput,
  FlashcardItem,
  FlashcardRating,
  FlashcardReviewResult,
  FlashcardStudyMode,
  Diagnosis,
  KgRecommendations,
  KgRecommendationsRequest,
  LoginInput,
  PagedResult,
  Personalization,
  PracticeItem,
  PracticeItemStatus,
  PracticeLibraryItem,
  QuickSaveFlashcardInput,
  RegisterInput,
  ReplaceExerciseQuestionsInput,
  SavePracticeItemInput,
  ReviewQueueItem,
  ScenarioDetail,
  ScenarioSummary,
  ScheduleStatus,
  SectionFinalTestProgress,
  SkillType,
  ReadAloudResult,
  SpeakingSubmissionRequest,
  StudentAccount,
  StudentCourseProgressDetail,
  SubmissionAudio,
  SubmissionRequest,
  SubmissionStatus,
  TeacherAccount,
  TeacherCourseInput,
  TeacherCourseSummary,
  TeacherExerciseDetail,
  TeacherExerciseInput,
  TeacherFlashcardDeck,
  TeacherLessonExercises,
  TeacherLessonFlashcards,
  TeacherLessonInput,
  TeacherSectionInput,
  TeacherSubmissionFeedbackInput,
  UpdateTeacherInput,
  TargetSkill,
  User,
  UserStatus,
  WritingSubmissionRequest,
  WsTicketResponse,
} from './types'
import { isRetryableSpeakingError, speakingSubmitMessage } from './speaking'
import { isRetryableWritingError, writingSubmitMessage } from './writing'

export const http = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? '/api',
})

function mapAuthResponse(r: BeAuthResponse): AuthResponse {
  return { accessToken: r.accessToken ?? null, user: mapBeUser(r.user) }
}

function mapBeUser(u: BeUser): User {
  return {
    id: u.id,
    username: u.username ?? undefined,
    email: u.email ?? null,
    fullName: u.fullName,
    avatarUrl: u.avatarUrl ?? null,
    bio: u.bio ?? null,
    phone: u.phone ?? null,
    role: u.role,
    status: u.status,
  }
}

function mapTeacherLessonExercises(raw: BeTeacherLessonExercises): TeacherLessonExercises {
  return {
    ...raw,
    exercises: (raw.exercises ?? []).map((e) => ({
      ...e,
      passingScore: Number(e.passingScore ?? 0),
    })),
  }
}

function mapTeacherExerciseDetail(raw: BeTeacherExerciseDetail): TeacherExerciseDetail {
  return {
    ...raw,
    passingScore: Number(raw.passingScore ?? 0),
    questionGroups: (raw.questionGroups ?? []).map((g) => ({
      ...g,
      questions: (g.questions ?? []).map((q) => ({
        ...q,
        points: Number(q.points ?? 1),
        options: (q.options ?? []).map((o) => ({
          ...o,
          isCorrect: Boolean(o.isCorrect),
          point: o.point !== undefined && o.point !== null ? Number(o.point) : undefined,
        })),
      })),
    })),
  }
}

function mapCourseProgressOverview(raw: BeCourseProgressOverview): CourseProgressOverview {
  return {
    ...raw,
    students: (raw.students ?? []).map((s) => ({
      ...s,
      scheduleStatus: s.scheduleStatus as ScheduleStatus,
    })),
  }
}

function mapSectionFinalTestProgress(
  ft: BeSectionFinalTestProgress | null | undefined,
): SectionFinalTestProgress | null {
  if (!ft) return null
  return {
    ...ft,
    bestScore: ft.bestScore !== null && ft.bestScore !== undefined ? Number(ft.bestScore) : null,
  }
}

function mapStudentCourseProgressDetail(
  raw: BeStudentCourseProgressDetail,
): StudentCourseProgressDetail {
  return {
    ...raw,
    scheduleStatus: raw.scheduleStatus as ScheduleStatus,
    sections: (raw.sections ?? []).map((sec) => ({
      ...sec,
      finalTest: mapSectionFinalTestProgress(sec.finalTest),
      lessons: (sec.lessons ?? []).map((les) => ({
        ...les,
        exercises: (les.exercises ?? []).map((ex) => ({
          ...ex,
          exerciseType: ex.exerciseType as ExerciseType,
          skillType: ex.skillType as SkillType,
          maxScore: Number(ex.maxScore ?? 0),
          bestScore:
            ex.bestScore !== null && ex.bestScore !== undefined ? Number(ex.bestScore) : null,
          latestStatus: (ex.latestStatus as SubmissionStatus | null) ?? null,
        })),
      })),
    })),
    submissions: (raw.submissions ?? []).map((sub) => ({
      ...sub,
      skillType: sub.skillType as SkillType,
      exerciseType: sub.exerciseType as ExerciseType,
      status: sub.status as SubmissionStatus,
      score: Number(sub.score ?? 0),
      maxScore: Number(sub.maxScore ?? 0),
      aiScore: sub.aiScore !== null && sub.aiScore !== undefined ? Number(sub.aiScore) : null,
      teacherScore:
        sub.teacherScore !== null && sub.teacherScore !== undefined
          ? Number(sub.teacherScore)
          : null,
    })),
  }
}

http.interceptors.request.use((config) => {
  const token = useAuthStore.getState().token
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (res) => res,
  (error) => {
    // Expired, revoked (password changed) or locked: drop the session so the guards show the login page.
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      useAuthStore.getState().logout()
    }
    return Promise.reject(error)
  },
)

/** Vietnamese text for the account error codes of /auth/* and /users/me/password. */
const AUTH_ERROR_MESSAGES: Record<string, string> = {
  USERNAME_TAKEN: 'Tên đăng nhập này đã có người dùng.',
  EMAIL_TAKEN: 'Email này đã được đăng ký.',
  INVALID_USERNAME: 'Tên đăng nhập gồm 3–50 ký tự: chữ thường, số, dấu "_" hoặc ".".',
  INVALID_PASSWORD: 'Mật khẩu cần 8–72 ký tự, có ít nhất một chữ cái và một chữ số.',
  INVALID_ROLE: 'Chỉ có thể đăng ký tài khoản học viên hoặc giảng viên.',
  WRONG_CURRENT_PASSWORD: 'Mật khẩu hiện tại không đúng.',
  SAME_PASSWORD: 'Mật khẩu mới phải khác mật khẩu hiện tại.',
  TOO_MANY_LOGIN_ATTEMPTS: 'Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau ít phút.',
}

export function errorMessage(error: unknown, fallback = 'Đã có lỗi xảy ra, vui lòng thử lại.') {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as { code?: string; message?: string } | undefined
    if (data?.code === 'ACCOUNT_PENDING') {
      return 'Tài khoản giảng viên đang chờ quản trị viên phê duyệt.'
    }
    if (data?.code === 'ACCOUNT_LOCKED') {
      return 'Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.'
    }
    const authMessage = data?.code ? AUTH_ERROR_MESSAGES[data.code] : undefined
    if (authMessage) return authMessage
    if (error.response?.status === 429) {
      return 'Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau ít phút.'
    }
    return data?.message ?? fallback
  }
  return fallback
}

/**
 * A failed essay submission as the UI shows it: Vietnamese text for the known backend codes, and
 * whether trying again may work (AI overloaded or slow, not a rule such as the attempt limit).
 */
export function writingSubmitError(error: unknown): { message: string; retryable: boolean } {
  if (axios.isAxiosError(error)) {
    const code = (error.response?.data as { code?: string } | undefined)?.code
    const status = error.response?.status
    // No response at all: the request timed out, or the network is down.
    const timedOut = error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT'
    const message =
      writingSubmitMessage(timedOut ? 'LLM_TIMEOUT' : code, status) ?? errorMessage(error)
    return { message, retryable: timedOut || isRetryableWritingError(code, status) }
  }
  return { message: errorMessage(error), retryable: false }
}

export function speakingSubmitError(error: unknown): { message: string; retryable: boolean } {
  if (axios.isAxiosError(error)) {
    const code = (error.response?.data as { code?: string } | undefined)?.code
    const status = error.response?.status
    const timedOut = error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT'
    const message =
      speakingSubmitMessage(timedOut ? 'LLM_TIMEOUT' : code, status) ?? errorMessage(error)
    return { message, retryable: timedOut || isRetryableSpeakingError(code, status) }
  }
  return { message: errorMessage(error), retryable: false }
}

const unwrap = <T>(body: T | BeBaseResponse<T>): T =>
  body !== null &&
  typeof body === 'object' &&
  'meta' in body &&
  'data' in body &&
  (body as BeBaseResponse<T>).meta !== null &&
  typeof (body as BeBaseResponse<T>).meta === 'object'
    ? (body as BeBaseResponse<T>).data
    : (body as T)

const data = <T>(p: Promise<{ data: T | BeBaseResponse<T> }>) => p.then((r) => unwrap(r.data))

const paged = <T>(p: Promise<{ data: BeBaseResponse<T[]> }>): Promise<PagedResult<T>> =>
  p.then((r) => {
    const items = r.data.data ?? []
    const meta = r.data.meta ?? { code: 200 }
    const size = meta.size ?? (items.length || 10)
    const total = meta.total ?? items.length
    return {
      items,
      page: (meta.page ?? 0) + 1,
      size,
      total,
      totalPages: Math.max(1, Math.ceil(total / size)),
    }
  })

/**
 * Concurrent calls for the same lesson share one request (a lesson page asks for the lesson
 * and for its exercises, which come from the same endpoint).
 */
const lessonRequests = new Map<string, Promise<BeLessonDetail>>()
function lessonDetail(id: string) {
  let request = lessonRequests.get(id)
  if (!request) {
    request = data(http.get<BeLessonDetail>(`/lessons/${id}`)).finally(() =>
      lessonRequests.delete(id),
    )
    lessonRequests.set(id, request)
  }
  return request
}

const myCourses = () =>
  data(http.get<BeMyCourse[]>('/courses/my')).then((list) => list.map(toCourseSummary))
const mySubmissions = () =>
  data(http.get<BeSubmissionSummary[]>('/submissions/me')).then((list) => list.map(toSubmission))

export const api = {
  login: (body: LoginInput): Promise<AuthResponse> =>
    data(http.post<BeAuthResponse>('/auth/login', body)).then(mapAuthResponse),
  /** A teacher gets no token: the account waits for admin approval (FR-1.02). */
  register: (body: RegisterInput): Promise<AuthResponse> =>
    data(http.post<BeAuthResponse>('/auth/register', body)).then(mapAuthResponse),
  /** Older tokens stop working; the response carries the new one for this device. */
  changePassword: (body: ChangePasswordInput): Promise<AuthResponse> =>
    data(http.put<BeAuthResponse>('/users/me/password', body)).then(mapAuthResponse),
  me: () => data(http.get<BeUser>('/users/me')).then(mapBeUser),
  updateMe: (body: Partial<Pick<User, 'fullName' | 'phone' | 'bio' | 'avatarUrl'>>) =>
    data(http.put<BeUser>('/users/me', body)).then(mapBeUser),

  // No dashboard endpoint: the numbers are derived from the learner's courses and submissions.
  dashboard: () =>
    Promise.all([myCourses(), mySubmissions()]).then(([courses, submissions]) =>
      toDashboardStats(courses, submissions),
    ),
  myCourses,
  catalogCourses: (params?: { q?: string; skill?: SkillType | ''; page?: number; size?: number }) =>
    paged<BeCourse>(
      http.get<BeBaseResponse<BeCourse[]>>('/courses', {
        params: {
          ...(params?.q?.trim() ? { q: params.q.trim() } : {}),
          ...(params?.skill ? { skill: params.skill } : {}),
          page: Math.max(0, (params?.page ?? 1) - 1),
          size: params?.size ?? 20,
        },
      }),
    ).then((res): PagedResult<CatalogCourse> => ({ ...res, items: res.items.map(toCatalogCourse) })),
  enrollCourse: (id: string) => data(http.post<unknown>(`/courses/${id}/enroll`)),
  course: (id: string) => data(http.get<BeCourseDetail>(`/courses/${id}`)).then(toCourseDetail),
  lesson: (id: string) => lessonDetail(id).then(toLesson),
  completeLesson: (id: string) =>
    data(http.post<{ lessonId: string; completed: boolean }>(`/lessons/${id}/complete`)),
  uncompleteLesson: (id: string) =>
    data(http.delete<{ lessonId: string; completed: boolean }>(`/lessons/${id}/complete`)),
  sectionExercises: (sectionId: string) =>
    data(http.get<BeExerciseSummary[]>(`/sections/${sectionId}/exercises`)).then(
      toExerciseSummaries,
    ),
  sectionMockTests: (sectionId: string) =>
    data(http.get<BeExerciseSummary[]>(`/sections/${sectionId}/mock-tests`)).then(
      toExerciseSummaries,
    ),
  sectionFinalTest: (sectionId: string) =>
    data(http.get<BeFinalTestStatus>(`/sections/${sectionId}/final-test`)).then(
      toFinalTestStatus,
    ),
  startSectionFinalTest: (sectionId: string) =>
    data(http.post<BeFinalTestSession>(`/sections/${sectionId}/final-test/start`)).then(
      toFinalTestSession,
    ),
  lessonExercises: (lessonId: string) =>
    lessonDetail(lessonId).then((r) => toExerciseSummaries(r.exercises)),

  exercise: (id: string) => data(http.get<BeExercise>(`/exercises/${id}`)).then(toExercise),
  checkAnswer: (exerciseId: string, questionId: string, answer: AnswerValue) =>
    data(http.post<CheckAnswerResponse>(`/exercises/${exerciseId}/check`, { questionId, answer })),

  submit: (body: SubmissionRequest) =>
    data(
      http.post<BeSubmitResult>(`/exercises/${body.exerciseId}/submit`, {
        answers: toBackendAnswers(body.answers),
        timeSpent: Math.round(body.timeSpent),
      }),
    ).then((r) => ({ id: r.result.submissionId })),
  /**
   * Graded while the request is open: up to 2 Gemini calls of at most 60 s each (one retry on a malformed answer),
   * so wait longer than 120 s; otherwise the page reports an error while the backend still saves the grade.
   */
  submitWriting: (body: WritingSubmissionRequest) =>
    data(
      http.post<BeWritingResult>(
        `/exercises/${body.exerciseId}/submit/writing`,
        { essayText: body.essayText, timeSpent: Math.round(body.timeSpent) },
        { timeout: 150_000 },
      ),
    ).then(toWritingResult),
  submitSpeaking: (body: SpeakingSubmissionRequest) => {
    const form = new FormData()
    const filename =
      body.filename ?? (body.audio instanceof File ? body.audio.name : 'recording.webm')
    form.append('audio', body.audio, filename)
    if (body.part) form.append('part', body.part)
    if (body.durationSec !== undefined)
      form.append('timeSpent', String(Math.round(body.durationSec)))
    return data(
      // Longer than the backend's worst case: ASR 180 s (app.speaking.asr.timeout-seconds) + 2 Gemini calls of 60 s
      http.post<BeSpeakingResult>(`/exercises/${body.exerciseId}/submit/speaking`, form, {
        timeout: 330_000,
      }),
    ).then(toSpeakingResult)
  },
  submission: (id: string) =>
    data(http.get<BeSubmissionDetail>(`/submissions/${id}/detail`)).then(toSubmissionDetail),
  submissionAudio: (id: string) =>
    data(http.get<BeSubmissionAudio>(`/submissions/${id}/audio`)) as Promise<SubmissionAudio>,
  retrySubmissionGrading: (id: string) =>
    data(http.post<BeSubmissionDetail>(`/submissions/${id}/retry-grading`)).then(toSubmissionDetail),
  mySubmissions,

  /** Practice Resources for the grader's errors, from the Knowledge Graph (docs/kg-api-contract.md). */
  kgRecommendations: ({ skill, errors, band }: KgRecommendationsRequest) =>
    data(
      http.get<KgRecommendations>('/kg/recommendations', {
        params: { skill, errors: errors.join(','), band },
      }),
    ),

  // ---------------------------------------------------------------- categories
  categories: () => data(http.get<BeCategory[]>('/categories')) as Promise<Category[]>,

  // ---------------------------------------------------------------- admin
  adminCategories: (params: { isActive?: boolean; q?: string; page?: number; size?: number }) =>
    paged<Category>(
      http.get<BeBaseResponse<BeCategory[]>>('/admin/categories', {
        params: {
          ...(params.isActive !== undefined ? { isActive: params.isActive } : {}),
          ...(params.q?.trim() ? { q: params.q.trim() } : {}),
          page: Math.max(0, (params.page ?? 1) - 1),
          size: params.size ?? 10,
        },
      }),
    ),
  adminCreateCategory: (body: CategoryInput) =>
    data(http.post<BeCategory>('/admin/categories', body)) as Promise<Category>,
  adminUpdateCategory: (id: string, body: CategoryInput) =>
    data(http.put<BeCategory>(`/admin/categories/${id}`, body)) as Promise<Category>,
  adminDeleteCategory: (id: string) =>
    data(http.delete<null>(`/admin/categories/${id}`)) as Promise<null>,

  adminTeachers: (params: { status?: UserStatus | ''; q?: string; page?: number; size?: number }) =>
    paged<TeacherAccount>(
      http.get<BeBaseResponse<BeTeacherAccount[]>>('/admin/teachers', {
        params: {
          ...(params.status ? { status: params.status } : {}),
          ...(params.q?.trim() ? { q: params.q.trim() } : {}),
          page: Math.max(0, (params.page ?? 1) - 1),
          size: params.size ?? 10,
        },
      }),
    ),
  adminTeacherDetail: (id: string) =>
    data(http.get<BeTeacherAccount>(`/admin/teachers/${id}`)) as Promise<TeacherAccount>,
  adminCreateTeacher: (body: CreateTeacherInput) =>
    data(http.post<BeTeacherAccount>('/admin/teachers', body)) as Promise<TeacherAccount>,
  adminUpdateTeacher: (id: string, body: UpdateTeacherInput) =>
    data(http.put<BeTeacherAccount>(`/admin/teachers/${id}`, body)) as Promise<TeacherAccount>,
  adminResetTeacherPassword: (id: string) =>
    data(
      http.post<BeTeacherAccount>(`/admin/teachers/${id}/reset-password`),
    ) as Promise<TeacherAccount>,
  adminApproveTeacher: (id: string) =>
    data(http.post<BeTeacherAccount>(`/admin/teachers/${id}/approve`)) as Promise<TeacherAccount>,
  adminLockTeacher: (id: string, reason: string) =>
    data(
      http.post<BeTeacherAccount>(`/admin/teachers/${id}/lock`, { reason }),
    ) as Promise<TeacherAccount>,
  adminUnlockTeacher: (id: string) =>
    data(http.post<BeTeacherAccount>(`/admin/teachers/${id}/unlock`)) as Promise<TeacherAccount>,

  adminStudents: (params: { status?: UserStatus | ''; q?: string; page?: number; size?: number }) =>
    paged<StudentAccount>(
      http.get<BeBaseResponse<BeStudentAccount[]>>('/admin/students', {
        params: {
          ...(params.status ? { status: params.status } : {}),
          ...(params.q?.trim() ? { q: params.q.trim() } : {}),
          page: Math.max(0, (params.page ?? 1) - 1),
          size: params.size ?? 10,
        },
      }),
    ),
  adminLockStudent: (id: string, reason: string) =>
    data(
      http.post<BeStudentAccount>(`/admin/students/${id}/lock`, { reason }),
    ) as Promise<StudentAccount>,
  adminUnlockStudent: (id: string) =>
    data(http.post<BeStudentAccount>(`/admin/students/${id}/unlock`)) as Promise<StudentAccount>,

  adminCourses: (params: {
    status?: ContentStatus | ''
    isActive?: boolean
    skill?: SkillType | ''
    categoryId?: string
    q?: string
    page?: number
    size?: number
  }) =>
    paged<AdminCourseSummary>(
      http.get<BeBaseResponse<BeAdminCourseSummary[]>>('/admin/courses', {
        params: {
          ...(params.status ? { status: params.status } : {}),
          ...(params.isActive !== undefined ? { isActive: params.isActive } : {}),
          ...(params.skill ? { skill: params.skill } : {}),
          ...(params.categoryId ? { categoryId: params.categoryId } : {}),
          ...(params.q?.trim() ? { q: params.q.trim() } : {}),
          page: Math.max(0, (params.page ?? 1) - 1),
          size: params.size ?? 10,
        },
      }),
    ),
  adminSetCourseFeatured: (id: string, featured: boolean) =>
    data(
      http.patch<BeAdminCourseSummary>(`/admin/courses/${id}/featured`, { featured }),
    ) as Promise<AdminCourseSummary>,
  adminDeactivateCourse: (id: string, reason: string) =>
    data(
      http.post<BeAdminCourseSummary>(`/admin/courses/${id}/deactivate`, { reason }),
    ) as Promise<AdminCourseSummary>,
  adminActivateCourse: (id: string) =>
    data(http.post<BeAdminCourseSummary>(`/admin/courses/${id}/activate`)) as Promise<AdminCourseSummary>,
  adminCourseStudents: (courseId: string, params?: { q?: string; scheduleStatus?: string }) =>
    data(
      http.get<BeCourseProgressOverview>(`/admin/courses/${courseId}/students`, {
        params: {
          ...(params?.q?.trim() ? { q: params.q.trim() } : {}),
          ...(params?.scheduleStatus ? { scheduleStatus: params.scheduleStatus } : {}),
        },
      }),
    ).then(mapCourseProgressOverview),
  adminStudentProgress: (courseId: string, studentId: string) =>
    data(
      http.get<BeStudentCourseProgressDetail>(`/admin/courses/${courseId}/students/${studentId}`),
    ).then(mapStudentCourseProgressDetail),
  adminUnlockStudentFinalTest: (
    courseId: string,
    sectionId: string,
    studentId: string,
    deadlineDays: number,
  ) =>
    data(
      http.post<BeSectionFinalTestProgress>(
        `/admin/courses/${courseId}/sections/${sectionId}/students/${studentId}/final-test/unlock`,
        { deadlineDays },
      ),
    ).then((res) => mapSectionFinalTestProgress(res)!),
  adminLockStudentFinalTest: (courseId: string, sectionId: string, studentId: string) =>
    data(
      http.post<BeSectionFinalTestProgress>(
        `/admin/courses/${courseId}/sections/${sectionId}/students/${studentId}/final-test/lock`,
      ),
    ).then((res) => mapSectionFinalTestProgress(res)!),

  adminCourseReviews: (params: { status?: ContentStatus; page?: number; size?: number }) =>
    paged<ReviewQueueItem>(
      http.get<BeBaseResponse<BeReviewQueueItem[]>>('/admin/reviews/courses', {
        params: {
          status: params.status ?? 'PENDING_REVIEW',
          page: Math.max(0, (params.page ?? 1) - 1),
          size: params.size ?? 10,
        },
      }),
    ),
  adminLessonReviews: (params: { status?: ContentStatus; page?: number; size?: number }) =>
    paged<ReviewQueueItem>(
      http.get<BeBaseResponse<BeReviewQueueItem[]>>('/admin/reviews/lessons', {
        params: {
          status: params.status ?? 'PENDING_REVIEW',
          page: Math.max(0, (params.page ?? 1) - 1),
          size: params.size ?? 10,
        },
      }),
    ),
  adminCourseDetail: (id: string) =>
    data(http.get<BeAdminCourseDetail>(`/admin/courses/${id}`)) as Promise<AdminCourseDetail>,
  adminApproveCourse: (id: string, note?: string) =>
    data(
      http.post<BeAdminCourseDetail>(`/admin/courses/${id}/approve`, note ? { note } : {}),
    ) as Promise<AdminCourseDetail>,
  adminRejectCourse: (id: string, reason: string) =>
    data(
      http.post<BeAdminCourseDetail>(`/admin/courses/${id}/reject`, { reason }),
    ) as Promise<AdminCourseDetail>,
  adminApproveLesson: (id: string, note?: string) =>
    data(
      http.post<BeReviewQueueItem>(`/admin/lessons/${id}/approve`, note ? { note } : {}),
    ) as Promise<ReviewQueueItem>,
  adminRejectLesson: (id: string, reason: string) =>
    data(
      http.post<BeReviewQueueItem>(`/admin/lessons/${id}/reject`, { reason }),
    ) as Promise<ReviewQueueItem>,

  // ---------------------------------------------------------------- teacher
  teacherCourses: (params: { status?: ContentStatus | ''; page?: number; size?: number }) =>
    paged<TeacherCourseSummary>(
      http.get<BeBaseResponse<BeTeacherCourseSummary[]>>('/teacher/courses', {
        params: {
          ...(params.status ? { status: params.status } : {}),
          page: Math.max(0, (params.page ?? 1) - 1),
          size: params.size ?? 10,
        },
      }),
    ),
  teacherCourseDetail: (id: string) =>
    data(http.get<BeAdminCourseDetail>(`/teacher/courses/${id}`)) as Promise<AdminCourseDetail>,
  teacherCreateCourse: (body: TeacherCourseInput) =>
    data(http.post<BeAdminCourseDetail>('/teacher/courses', body)) as Promise<AdminCourseDetail>,
  teacherUpdateCourse: (id: string, body: TeacherCourseInput) =>
    data(
      http.put<BeAdminCourseDetail>(`/teacher/courses/${id}`, body),
    ) as Promise<AdminCourseDetail>,
  teacherDeleteCourse: (id: string) =>
    data(http.delete<null>(`/teacher/courses/${id}`)) as Promise<null>,
  teacherSubmitCourse: (id: string) =>
    data(
      http.post<BeAdminCourseDetail>(`/teacher/courses/${id}/submit`),
    ) as Promise<AdminCourseDetail>,
  teacherWithdrawCourse: (id: string) =>
    data(
      http.post<BeAdminCourseDetail>(`/teacher/courses/${id}/withdraw`),
    ) as Promise<AdminCourseDetail>,
  teacherArchiveCourse: (id: string) =>
    data(
      http.post<BeAdminCourseDetail>(`/teacher/courses/${id}/archive`),
    ) as Promise<AdminCourseDetail>,
  teacherCreateSection: (courseId: string, body: TeacherSectionInput) =>
    data(
      http.post<BeAdminSection>(`/teacher/courses/${courseId}/sections`, body),
    ) as Promise<AdminSectionItem>,
  teacherUpdateSection: (id: string, body: TeacherSectionInput) =>
    data(http.put<BeAdminSection>(`/teacher/sections/${id}`, body)) as Promise<AdminSectionItem>,
  teacherDeleteSection: (id: string) =>
    data(http.delete<null>(`/teacher/sections/${id}`)) as Promise<null>,
  teacherCreateLesson: (sectionId: string, body: TeacherLessonInput) =>
    data(
      http.post<BeAdminLesson>(`/teacher/sections/${sectionId}/lessons`, body),
    ) as Promise<AdminLessonItem>,
  teacherUpdateLesson: (id: string, body: TeacherLessonInput) =>
    data(http.put<BeAdminLesson>(`/teacher/lessons/${id}`, body)) as Promise<AdminLessonItem>,
  teacherDeleteLesson: (id: string) =>
    data(http.delete<null>(`/teacher/lessons/${id}`)) as Promise<null>,
  teacherSubmitLesson: (id: string) =>
    data(http.post<BeReviewQueueItem>(`/teacher/lessons/${id}/submit`)) as Promise<ReviewQueueItem>,
  teacherWithdrawLesson: (id: string) =>
    data(
      http.post<BeReviewQueueItem>(`/teacher/lessons/${id}/withdraw`),
    ) as Promise<ReviewQueueItem>,
  teacherLessonExercises: (lessonId: string) =>
    data(http.get<BeTeacherLessonExercises>(`/teacher/lessons/${lessonId}/exercises`)).then(
      mapTeacherLessonExercises,
    ),
  teacherCreateExercise: (lessonId: string, body: TeacherExerciseInput) =>
    data(http.post<BeTeacherExerciseDetail>(`/teacher/lessons/${lessonId}/exercises`, body)).then(
      mapTeacherExerciseDetail,
    ),
  teacherCreateSectionFinalTest: (sectionId: string, body: TeacherExerciseInput) =>
    data(
      http.post<BeTeacherExerciseDetail>(`/teacher/sections/${sectionId}/final-test`, body),
    ).then(mapTeacherExerciseDetail),
  teacherExerciseDetail: (id: string) =>
    data(http.get<BeTeacherExerciseDetail>(`/teacher/exercises/${id}`)).then(
      mapTeacherExerciseDetail,
    ),
  teacherUpdateExercise: (id: string, body: TeacherExerciseInput) =>
    data(http.put<BeTeacherExerciseDetail>(`/teacher/exercises/${id}`, body)).then(
      mapTeacherExerciseDetail,
    ),
  teacherDeleteExercise: (id: string) =>
    data(http.delete<null>(`/teacher/exercises/${id}`)) as Promise<null>,
  teacherReplaceExerciseQuestions: (id: string, body: ReplaceExerciseQuestionsInput) =>
    data(http.put<BeTeacherExerciseDetail>(`/teacher/exercises/${id}/questions`, body)).then(
      mapTeacherExerciseDetail,
    ),
  teacherCourseStudents: (courseId: string, params?: { q?: string; scheduleStatus?: string }) =>
    data(
      http.get<BeCourseProgressOverview>(`/teacher/courses/${courseId}/students`, {
        params: {
          ...(params?.q?.trim() ? { q: params.q.trim() } : {}),
          ...(params?.scheduleStatus ? { scheduleStatus: params.scheduleStatus } : {}),
        },
      }),
    ).then(mapCourseProgressOverview),
  teacherStudentProgress: (courseId: string, studentId: string) =>
    data(
      http.get<BeStudentCourseProgressDetail>(`/teacher/courses/${courseId}/students/${studentId}`),
    ).then(mapStudentCourseProgressDetail),
  teacherUnlockStudentFinalTest: (
    courseId: string,
    sectionId: string,
    studentId: string,
    deadlineDays: number,
  ) =>
    data(
      http.post<BeSectionFinalTestProgress>(
        `/teacher/courses/${courseId}/sections/${sectionId}/students/${studentId}/final-test/unlock`,
        { deadlineDays },
      ),
    ).then((res) => mapSectionFinalTestProgress(res)!),
  teacherLockStudentFinalTest: (courseId: string, sectionId: string, studentId: string) =>
    data(
      http.post<BeSectionFinalTestProgress>(
        `/teacher/courses/${courseId}/sections/${sectionId}/students/${studentId}/final-test/lock`,
      ),
    ).then((res) => mapSectionFinalTestProgress(res)!),
  teacherSubmissionDetail: (submissionId: string) =>
    data(http.get<BeSubmissionDetail>(`/teacher/submissions/${submissionId}`)).then(
      toSubmissionDetail,
    ),
  teacherGradeSubmission: (submissionId: string, body: TeacherSubmissionFeedbackInput) =>
    data(
      http.put<BeSubmissionDetail>(`/teacher/submissions/${submissionId}/feedback`, body),
    ).then(toSubmissionDetail),

  /** Weaknesses of the learner across their graded Writing and Speaking attempts (learner profile + KG). */
  personalization: () => data(http.get<Personalization>('/personalization')),
  /** Why one graded Writing/Speaking attempt is not at the target band; null when it cannot be diagnosed. */
  diagnosis: (submissionId: string) =>
    data(http.get<Diagnosis | null>(`/personalization/diagnosis/${submissionId}`)),
  /** KG v1 pronunciation drills: scores one recorded sentence; nothing is stored. */
  readAloud: (exerciseId: string, item: string, audio: Blob, filename: string) => {
    const form = new FormData()
    form.append('item', item)
    form.append('audio', audio, filename)
    return data(
      // Longer than the backend's ASR limit (180 s)
      http.post<ReadAloudResult>(`/exercises/${exerciseId}/read-aloud`, form, { timeout: 200_000 }),
    )
  },
  setTargetBand: (skill: TargetSkill, targetBand: number) =>
    data(http.put<Personalization>('/personalization/target-band', { skill, targetBand })),

  // ---------------------------------------------------------------- "My practice" tab (student)
  /** Practice exercises suggested to the learner, newest first. */
  practiceItems: () => data(http.get<PracticeItem[]>('/practice/items')),
  // ---------------------------------------------------------------- chatbot (student)
  /** The conversation of a context (a graded attempt, the personalization page or general), with its messages. */
  chatOpen: (contextType: ChatContextType, contextId?: string | null) =>
    data(http.post<ChatConversation>('/chat/conversations', { contextType, contextId: contextId ?? null })),
  /**
   * Retrieval plus the Gemini calls: allow more time than the default. Longer than the backend answer deadline
   * (app.chat.answer-deadline, 80 s), so the backend answers or fails before the page gives up.
   */
  chatSend: (conversationId: string, text: string) =>
    data(
      http.post<SendChatMessageResult>(
        `/chat/conversations/${conversationId}/messages`,
        { text },
        { timeout: 100_000 },
      ),
    ),

  /** Every practice exercise of the Knowledge Graph, with the learner's attempts. */
  practiceLibrary: () => data(http.get<PracticeLibraryItem[]>('/practice/library')),
  /** Saves a suggestion of the personalization page; the backend reads it from the Knowledge Graph. */
  savePracticeItem: (body: SavePracticeItemInput) =>
    data(http.post<PracticeItem>('/practice/items', body)),
  /** DISMISSED hides the item, SUGGESTED brings it back. */
  setPracticeItemStatus: (id: string, status: Exclude<PracticeItemStatus, 'DONE'>) =>
    data(http.patch<PracticeItem>(`/practice/items/${id}`, { status })),

  // ---------------------------------------------------------------- flashcards (student)
  sectionFlashcardDecks: (sectionId: string) =>
    data(http.get<BeFlashcardDeckSummary[]>(`/sections/${sectionId}/flashcard-decks`)).then(
      (list) => list.map(toFlashcardDeckSummary),
    ),
  lessonFlashcardDecks: (lessonId: string) =>
    data(http.get<BeFlashcardDeckSummary[]>(`/lessons/${lessonId}/flashcard-decks`)).then(
      (list) => list.map(toFlashcardDeckSummary),
    ),
  flashcardHub: () =>
    data(http.get<BeFlashcardHub>('/flashcards/hub')).then(toFlashcardHub),
  flashcardDueStudy: () =>
    data(http.get<BeFlashcardStudySession>('/flashcards/due')).then(toFlashcardStudySession),
  flashcardDeckStudy: (deckId: string, mode: FlashcardStudyMode = 'DUE') =>
    data(
      http.get<BeFlashcardStudySession>(`/flashcards/decks/${deckId}/study`, {
        params: { mode },
      }),
    ).then(toFlashcardStudySession),
  reviewFlashcard: (cardId: string, rating: FlashcardRating): Promise<FlashcardReviewResult> =>
    data(http.post<BeFlashcardReviewResult>(`/flashcards/cards/${cardId}/review`, { rating })).then(
      toFlashcardReviewResult,
    ),
  createPersonalDeck: (body: FlashcardDeckInput): Promise<FlashcardDeckSummary> =>
    data(http.post<BeFlashcardDeckSummary>('/flashcards/personal/decks', body)).then(
      toFlashcardDeckSummary,
    ),
  updatePersonalDeck: (deckId: string, body: FlashcardDeckInput): Promise<FlashcardDeckSummary> =>
    data(http.put<BeFlashcardDeckSummary>(`/flashcards/personal/decks/${deckId}`, body)).then(
      toFlashcardDeckSummary,
    ),
  deletePersonalDeck: (deckId: string) =>
    data(http.delete<null>(`/flashcards/personal/decks/${deckId}`)) as Promise<null>,
  addPersonalCard: (deckId: string, body: FlashcardInput): Promise<FlashcardItem> =>
    data(http.post<BeFlashcardItem>(`/flashcards/personal/decks/${deckId}/cards`, body)).then(
      toFlashcardItem,
    ),
  updatePersonalCard: (cardId: string, body: FlashcardInput): Promise<FlashcardItem> =>
    data(http.put<BeFlashcardItem>(`/flashcards/personal/cards/${cardId}`, body)).then(
      toFlashcardItem,
    ),
  deletePersonalCard: (cardId: string) =>
    data(http.delete<null>(`/flashcards/personal/cards/${cardId}`)) as Promise<null>,
  quickSaveFlashcard: (body: QuickSaveFlashcardInput): Promise<FlashcardItem> =>
    data(http.post<BeFlashcardItem>('/flashcards/personal/quick-save', body)).then(toFlashcardItem),

  // ---------------------------------------------------------------- flashcards (teacher)
  teacherLessonFlashcards: (lessonId: string): Promise<TeacherLessonFlashcards> =>
    data(http.get<BeTeacherLessonFlashcards>(`/teacher/lessons/${lessonId}/flashcards`)).then(
      (res) => ({
        ...res,
        decks: (res.decks ?? []).map((d) => ({
          ...d,
          cards: (d.cards ?? []).map(toFlashcardItem),
        })),
      }),
    ),
  teacherCreateFlashcardDeck: (
    lessonId: string,
    body: FlashcardDeckInput,
  ): Promise<TeacherFlashcardDeck> =>
    data(http.post<BeTeacherFlashcardDeck>(`/teacher/lessons/${lessonId}/flashcard-decks`, body)).then(
      (d) => ({ ...d, cards: (d.cards ?? []).map(toFlashcardItem) }),
    ),
  teacherUpdateFlashcardDeck: (
    deckId: string,
    body: FlashcardDeckInput,
  ): Promise<TeacherFlashcardDeck> =>
    data(http.put<BeTeacherFlashcardDeck>(`/teacher/flashcard-decks/${deckId}`, body)).then(
      (d) => ({ ...d, cards: (d.cards ?? []).map(toFlashcardItem) }),
    ),
  teacherDeleteFlashcardDeck: (deckId: string) =>
    data(http.delete<null>(`/teacher/flashcard-decks/${deckId}`)) as Promise<null>,
  teacherAddFlashcards: (deckId: string, cards: FlashcardInput[]): Promise<FlashcardItem[]> =>
    data(http.post<BeFlashcardItem[]>(`/teacher/flashcard-decks/${deckId}/cards`, { cards })).then(
      (list) => list.map(toFlashcardItem),
    ),
  teacherUpdateFlashcard: (cardId: string, body: FlashcardInput): Promise<FlashcardItem> =>
    data(http.put<BeFlashcardItem>(`/teacher/flashcards/${cardId}`, body)).then(toFlashcardItem),
  teacherDeleteFlashcard: (cardId: string) =>
    data(http.delete<null>(`/teacher/flashcards/${cardId}`)) as Promise<null>,
  teacherAiExtractFlashcards: (
    lessonId: string,
    body: AiExtractFlashcardsInput,
  ): Promise<AiExtractFlashcardsResponse> =>
    data(
      http.post<BeAiExtractFlashcardsResponse>(
        `/teacher/lessons/${lessonId}/flashcard-decks/ai-extract`,
        body,
        { timeout: 90_000 },
      ),
    ),

  // ---------------------------------------------------------------- realtime speaking (F2/F3)
  wsTicket: (): Promise<WsTicketResponse> =>
    data(http.post<WsTicketResponse>('/ws/ticket')),
  scenarios: (params?: { topic?: string; difficulty?: string }): Promise<ScenarioSummary[]> =>
    data(
      http.get<ScenarioSummary[]>('/scenarios', {
        params: {
          ...(params?.topic ? { topic: params.topic } : {}),
          ...(params?.difficulty ? { difficulty: params.difficulty } : {}),
        },
      }),
    ),
  scenarioDetail: (id: string): Promise<ScenarioDetail> =>
    data(http.get<ScenarioDetail>(`/scenarios/${id}`)),
  conversationHistory: (): Promise<ConversationSessionDetail[]> =>
    data(http.get<ConversationSessionDetail[]>('/conversations/history')),
  conversationDetail: (id: string): Promise<ConversationSessionDetail> =>
    data(http.get<ConversationSessionDetail>(`/conversations/${id}`)),
  conversationHint: (id: string): Promise<{ hints: string[] }> =>
    data(http.post<{ hints: string[] }>(`/conversations/${id}/hint`)),
  finishConversation: (id: string): Promise<ConversationSessionDetail> =>
    data(http.post<ConversationSessionDetail>(`/conversations/${id}/finish`)),
}
