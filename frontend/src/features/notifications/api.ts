import { http } from '@/lib/api'
import type { BeBaseResponse } from '@/lib/backend-types'
import type { PagedResult } from '@/lib/types'
import type { MarkAllReadResult, NotificationItem, UnreadCountResult } from './types'

function unwrap<T>(body: T | BeBaseResponse<T>): T {
  if (
    body !== null &&
    typeof body === 'object' &&
    'meta' in body &&
    'data' in body &&
    body.meta !== null &&
    typeof body.meta === 'object'
  ) {
    return body.data
  }
  return body as T
}

export const notificationApi = {
  list: (params?: { unreadOnly?: boolean; page?: number; size?: number }): Promise<PagedResult<NotificationItem>> =>
    http
      .get<BeBaseResponse<NotificationItem[]>>('/notifications', {
        params: {
          unreadOnly: Boolean(params?.unreadOnly),
          page: Math.max(0, (params?.page ?? 1) - 1),
          size: params?.size ?? 15,
        },
      })
      .then((r) => {
        const items = r.data.data ?? []
        const meta = r.data.meta ?? { code: 200 }
        const size = meta.size ?? (items.length || 15)
        const total = meta.total ?? items.length
        return {
          items,
          page: (meta.page ?? 0) + 1,
          size,
          total,
          totalPages: Math.max(1, Math.ceil(total / size)),
        }
      }),

  unreadCount: (): Promise<UnreadCountResult> =>
    http.get<BeBaseResponse<UnreadCountResult>>('/notifications/unread-count').then((r) => unwrap(r.data)),

  markRead: (id: string): Promise<NotificationItem> =>
    http.patch<BeBaseResponse<NotificationItem>>(`/notifications/${id}/read`).then((r) => unwrap(r.data)),

  markAllRead: (): Promise<MarkAllReadResult> =>
    http.patch<BeBaseResponse<MarkAllReadResult>>('/notifications/read-all').then((r) => unwrap(r.data)),

  remove: (id: string): Promise<void> =>
    http.delete(`/notifications/${id}`).then(() => undefined),
}
