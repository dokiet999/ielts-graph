export type NotificationType =
  | 'SUBMISSION_CREATED'
  | 'SUBMISSION_GRADED'
  | 'TEACHER_FEEDBACK'
  | 'GRADING_FAILED'
  | 'FINAL_TEST_UNLOCKED'
  | 'FINAL_TEST_LOCKED'
  | 'ENROLLMENT_CONFIRMED'
  | 'NEW_ENROLLMENT'
  | 'COURSE_SUBMITTED'
  | 'LESSON_SUBMITTED'
  | 'COURSE_APPROVED'
  | 'COURSE_REJECTED'
  | 'LESSON_APPROVED'
  | 'LESSON_REJECTED'
  | 'COURSE_DEACTIVATED'
  | 'TEACHER_PENDING_APPROVAL'
  | 'DEADLINE_REMINDER'
  | 'COURSE_STARTING_SOON'
  | 'AI_QUOTA_ALERT'

export interface NotificationItem {
  id: string
  type: NotificationType
  title: string
  message: string | null
  link: string | null
  metadata: Record<string, unknown> | null
  actorId: string | null
  actorName: string | null
  isRead: boolean
  readAt: string | null
  createdAt: string
}

export interface UnreadCountResult {
  count: number
}

export interface MarkAllReadResult {
  updated: number
}
