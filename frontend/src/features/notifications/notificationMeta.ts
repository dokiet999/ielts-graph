import {
  AlarmClock,
  AlertTriangle,
  Award,
  BookCheck,
  BookOpenCheck,
  BookX,
  CalendarClock,
  ClipboardCheck,
  FileCheck2,
  FilePlus2,
  Lock,
  MessageSquareText,
  PauseCircle,
  Unlock,
  UserCheck,
  UserPlus,
  type LucideIcon,
} from 'lucide-react'
import { formatDate } from '@/lib/utils'
import type { NotificationType } from './types'

export type NotificationTone = 'primary' | 'success' | 'info' | 'warning' | 'danger' | 'neutral'

export interface NotificationMeta {
  label: string
  icon: LucideIcon
  tone: NotificationTone
  iconBg: string
}

export const NOTIFICATION_META: Record<NotificationType, NotificationMeta> = {
  SUBMISSION_CREATED: {
    label: 'Bài nộp mới',
    icon: FilePlus2,
    tone: 'info',
    iconBg: 'bg-info-soft text-info',
  },
  SUBMISSION_GRADED: {
    label: 'Đã chấm AI',
    icon: Award,
    tone: 'success',
    iconBg: 'bg-success-soft text-success',
  },
  TEACHER_FEEDBACK: {
    label: 'Nhận xét GV',
    icon: MessageSquareText,
    tone: 'primary',
    iconBg: 'bg-primary-soft text-primary',
  },
  GRADING_FAILED: {
    label: 'Lỗi chấm bài',
    icon: AlertTriangle,
    tone: 'danger',
    iconBg: 'bg-danger-soft text-danger',
  },
  FINAL_TEST_UNLOCKED: {
    label: 'Mở Final Test',
    icon: Unlock,
    tone: 'success',
    iconBg: 'bg-success-soft text-success',
  },
  FINAL_TEST_LOCKED: {
    label: 'Khóa Final Test',
    icon: Lock,
    tone: 'warning',
    iconBg: 'bg-warning-soft text-warning',
  },
  ENROLLMENT_CONFIRMED: {
    label: 'Ghi danh',
    icon: BookOpenCheck,
    tone: 'success',
    iconBg: 'bg-success-soft text-success',
  },
  NEW_ENROLLMENT: {
    label: 'Học viên mới',
    icon: UserPlus,
    tone: 'info',
    iconBg: 'bg-info-soft text-info',
  },
  COURSE_SUBMITTED: {
    label: 'Duyệt khóa học',
    icon: ClipboardCheck,
    tone: 'warning',
    iconBg: 'bg-warning-soft text-warning',
  },
  LESSON_SUBMITTED: {
    label: 'Duyệt bài học',
    icon: ClipboardCheck,
    tone: 'warning',
    iconBg: 'bg-warning-soft text-warning',
  },
  COURSE_APPROVED: {
    label: 'Khóa học được duyệt',
    icon: BookCheck,
    tone: 'success',
    iconBg: 'bg-success-soft text-success',
  },
  COURSE_REJECTED: {
    label: 'Khóa học bị từ chối',
    icon: BookX,
    tone: 'danger',
    iconBg: 'bg-danger-soft text-danger',
  },
  LESSON_APPROVED: {
    label: 'Bài học được duyệt',
    icon: FileCheck2,
    tone: 'success',
    iconBg: 'bg-success-soft text-success',
  },
  LESSON_REJECTED: {
    label: 'Bài học bị từ chối',
    icon: BookX,
    tone: 'danger',
    iconBg: 'bg-danger-soft text-danger',
  },
  COURSE_DEACTIVATED: {
    label: 'Tạm dừng khóa học',
    icon: PauseCircle,
    tone: 'danger',
    iconBg: 'bg-danger-soft text-danger',
  },
  TEACHER_PENDING_APPROVAL: {
    label: 'Duyệt giảng viên',
    icon: UserCheck,
    tone: 'warning',
    iconBg: 'bg-warning-soft text-warning',
  },
  DEADLINE_REMINDER: {
    label: 'Nhắc hạn nộp bài',
    icon: AlarmClock,
    tone: 'warning',
    iconBg: 'bg-warning-soft text-warning',
  },
  COURSE_STARTING_SOON: {
    label: 'Khóa học sắp mở',
    icon: CalendarClock,
    tone: 'info',
    iconBg: 'bg-info-soft text-info',
  },
  AI_QUOTA_ALERT: {
    label: 'Cảnh báo AI',
    icon: AlertTriangle,
    tone: 'danger',
    iconBg: 'bg-danger-soft text-danger',
  },
}

export function formatRelativeTime(iso: string): string {
  const date = new Date(iso)
  const diffSec = Math.floor((Date.now() - date.getTime()) / 1000)
  if (Number.isNaN(diffSec) || diffSec < 60) return 'Vừa xong'
  const diffMin = Math.floor(diffSec / 60)
  if (diffMin < 60) return `${diffMin} phút trước`
  const diffHour = Math.floor(diffMin / 60)
  if (diffHour < 24) return `${diffHour} giờ trước`
  const diffDay = Math.floor(diffHour / 24)
  if (diffDay < 7) return `${diffDay} ngày trước`
  return formatDate(iso)
}

export function notificationsPagePath(role: 'STUDENT' | 'TEACHER' | 'ADMIN' | undefined): string {
  if (role === 'ADMIN') return '/admin/notifications'
  if (role === 'TEACHER') return '/teacher/notifications'
  return '/notifications'
}
