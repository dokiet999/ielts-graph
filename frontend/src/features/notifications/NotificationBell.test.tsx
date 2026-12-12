import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { TooltipProvider } from '@/components/ui/menu'
import { useAuthStore } from '@/stores/auth'
import { notificationApi } from './api'
import { NotificationBell } from './NotificationBell'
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

const sampleItem: NotificationItem = {
  id: 'n-1',
  type: 'TEACHER_FEEDBACK',
  title: 'Ms. Lan đã chấm bài: 7.0',
  message: 'Bài "Writing Task 2" vừa nhận được phản hồi.',
  link: '/submissions/sub-1',
  metadata: { submissionId: 'sub-1' },
  actorId: 't-1',
  actorName: 'Ms. Lan',
  isRead: false,
  readAt: null,
  createdAt: new Date().toISOString(),
}

function renderBell(role: 'STUDENT' | 'TEACHER' | 'ADMIN' = 'STUDENT') {
  useAuthStore.setState({
    token: 'test-token',
    user: {
      id: 'u-1',
      username: 'user1',
      email: 'u@example.com',
      fullName: 'Test User',
      role,
    },
  })
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={qc}>
      <TooltipProvider>
        <MemoryRouter initialEntries={['/']}>
          <Routes>
            <Route path="/" element={<NotificationBell />} />
            <Route path="/submissions/:id" element={<div>Submission Detail</div>} />
            <Route path="/notifications" element={<div>Student Notifications</div>} />
            <Route path="/admin/notifications" element={<div>Admin Notifications</div>} />
          </Routes>
        </MemoryRouter>
      </TooltipProvider>
    </QueryClientProvider>,
  )
}

describe('NotificationBell', () => {
  beforeEach(() => {
    vi.mocked(notificationApi.list).mockReset()
    vi.mocked(notificationApi.unreadCount).mockReset()
    vi.mocked(notificationApi.markRead).mockReset()
    vi.mocked(notificationApi.markAllRead).mockReset()

    vi.mocked(notificationApi.unreadCount).mockResolvedValue({ count: 3 })
    vi.mocked(notificationApi.list).mockResolvedValue({
      items: [sampleItem],
      page: 1,
      size: 10,
      total: 1,
      totalPages: 1,
    })
    vi.mocked(notificationApi.markRead).mockResolvedValue({ ...sampleItem, isRead: true })
    vi.mocked(notificationApi.markAllRead).mockResolvedValue({ updated: 3 })
  })

  it('shows unread badge and navigates + marks read when clicking an item', async () => {
    const user = userEvent.setup()
    renderBell('STUDENT')

    expect(await screen.findByTestId('notification-unread-badge')).toHaveTextContent('3')

    await user.click(screen.getByRole('button', { name: /Thông báo/i }))
    expect(await screen.findByText('Ms. Lan đã chấm bài: 7.0')).toBeInTheDocument()

    await user.click(screen.getByText('Ms. Lan đã chấm bài: 7.0'))

    expect(notificationApi.markRead).toHaveBeenCalledWith('n-1')
    expect(await screen.findByText('Submission Detail')).toBeInTheDocument()
  })

  it('marks all notifications read optimistically', async () => {
    const user = userEvent.setup()
    vi.mocked(notificationApi.unreadCount)
      .mockResolvedValueOnce({ count: 3 })
      .mockResolvedValue({ count: 0 })

    renderBell('STUDENT')
    expect(await screen.findByTestId('notification-unread-badge')).toHaveTextContent('3')

    await user.click(screen.getByRole('button', { name: /Thông báo/i }))
    await user.click(await screen.findByRole('button', { name: /Đọc tất cả/i }))

    expect(notificationApi.markAllRead).toHaveBeenCalledTimes(1)
    await waitFor(() => {
      expect(screen.queryByTestId('notification-unread-badge')).not.toBeInTheDocument()
    })
  })

  it('navigates to role-specific notifications page from footer button', async () => {
    const user = userEvent.setup()
    renderBell('ADMIN')

    await user.click(screen.getByRole('button', { name: /Thông báo/i }))
    await user.click(await screen.findByRole('button', { name: /Xem tất cả thông báo/i }))

    expect(await screen.findByText('Admin Notifications')).toBeInTheDocument()
  })
})
