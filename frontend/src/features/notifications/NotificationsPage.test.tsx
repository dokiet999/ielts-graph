import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router-dom'
import { useAuthStore } from '@/stores/auth'
import { notificationApi } from './api'
import { NotificationsPage } from './NotificationsPage'
import type { NotificationItem } from './types'

vi.mock('./api', () => ({
  notificationApi: {
    list: vi.fn(),
    unreadCount: vi.fn(),
    markRead: vi.fn(),
    markAllRead: vi.fn(),
    remove: vi.fn(),
  },
}))

const unreadItem: NotificationItem = {
  id: 'n-1',
  type: 'SUBMISSION_CREATED',
  title: 'Nguyễn Văn A vừa nộp bài Writing',
  message: 'Bài "Essay 1" trong khóa "Writing 6.5" đang chờ xem.',
  link: '/teacher/submissions/s-1',
  metadata: null,
  actorId: 'st-1',
  actorName: 'Nguyễn Văn A',
  isRead: false,
  readAt: null,
  createdAt: new Date().toISOString(),
}

const readItem: NotificationItem = {
  id: 'n-2',
  type: 'COURSE_APPROVED',
  title: 'Khóa học đã được phê duyệt',
  message: 'Khóa học "Writing 6.5" đã được xuất bản.',
  link: '/teacher/courses/c-1',
  metadata: null,
  actorId: 'ad-1',
  actorName: 'Admin',
  isRead: true,
  readAt: new Date().toISOString(),
  createdAt: new Date().toISOString(),
}

function renderPage() {
  useAuthStore.setState({
    token: 'test-token',
    user: {
      id: 't-1',
      username: 'teacher_demo',
      email: 't@example.com',
      fullName: 'Teacher Demo',
      role: 'TEACHER',
    },
  })
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <NotificationsPage />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('NotificationsPage', () => {
  beforeEach(() => {
    vi.mocked(notificationApi.list).mockReset()
    vi.mocked(notificationApi.unreadCount).mockReset()
    vi.mocked(notificationApi.markRead).mockReset()
    vi.mocked(notificationApi.markAllRead).mockReset()
    vi.mocked(notificationApi.remove).mockReset()

    vi.mocked(notificationApi.unreadCount).mockResolvedValue({ count: 1 })
    vi.mocked(notificationApi.list).mockResolvedValue({
      items: [unreadItem, readItem],
      page: 1,
      size: 15,
      total: 2,
      totalPages: 1,
    })
    vi.mocked(notificationApi.markRead).mockResolvedValue({ ...unreadItem, isRead: true })
    vi.mocked(notificationApi.markAllRead).mockResolvedValue({ updated: 1 })
    vi.mocked(notificationApi.remove).mockResolvedValue(undefined)
  })

  it('lists notifications, switches to unread filter, and triggers mark read & delete', async () => {
    const user = userEvent.setup()
    renderPage()

    expect(await screen.findByText('Nguyễn Văn A vừa nộp bài Writing')).toBeInTheDocument()
    expect(screen.getByText('Khóa học đã được phê duyệt')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /^Chưa đọc/i }))
    expect(notificationApi.list).toHaveBeenCalledWith({ unreadOnly: true, page: 1, size: 15 })

    await user.click(screen.getByRole('button', { name: 'Đánh dấu đã đọc' }))
    expect(notificationApi.markRead).toHaveBeenCalledWith('n-1')

    const deleteButtons = screen.getAllByRole('button', { name: 'Xóa thông báo' })
    await user.click(deleteButtons[0])
    expect(notificationApi.remove).toHaveBeenCalledWith('n-1')
  })
})
