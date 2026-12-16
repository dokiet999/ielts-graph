import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useAuthStore } from '@/stores/auth'
import type { PagedResult } from '@/lib/types'
import { notificationApi } from './api'
import type { NotificationItem, UnreadCountResult } from './types'

export const notificationKeys = {
  all: ['notifications'] as const,
  unreadCount: ['notifications', 'unread-count'] as const,
  list: (p: { unreadOnly?: boolean; page?: number; size?: number }) =>
    ['notifications', 'list', Boolean(p.unreadOnly), p.page ?? 1, p.size ?? 15] as const,
}

export function useUnreadNotificationCount() {
  const user = useAuthStore((s) => s.user)
  return useQuery({
    queryKey: notificationKeys.unreadCount,
    queryFn: notificationApi.unreadCount,
    enabled: Boolean(user),
    refetchInterval: 30_000,
    refetchOnWindowFocus: true,
    staleTime: 10_000,
  })
}

export function useNotifications(params: {
  unreadOnly?: boolean
  page?: number
  size?: number
  enabled?: boolean
}) {
  const user = useAuthStore((s) => s.user)
  return useQuery({
    queryKey: notificationKeys.list(params),
    queryFn: () => notificationApi.list(params),
    enabled: Boolean(user) && (params.enabled ?? true),
    staleTime: 10_000,
  })
}

export function useMarkNotificationRead() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => notificationApi.markRead(id),
    onMutate: async (id) => {
      await qc.cancelQueries({ queryKey: notificationKeys.all })
      const prevCount = qc.getQueryData<UnreadCountResult>(notificationKeys.unreadCount)
      let wasUnread = false

      qc.setQueriesData<PagedResult<NotificationItem>>(
        { queryKey: ['notifications', 'list'] },
        (old) => {
          if (!old) return old
          const items = old.items.map((item) => {
            if (item.id === id && !item.isRead) {
              wasUnread = true
              return { ...item, isRead: true, readAt: new Date().toISOString() }
            }
            return item
          })
          return { ...old, items }
        },
      )

      if (wasUnread && prevCount) {
        qc.setQueryData<UnreadCountResult>(notificationKeys.unreadCount, {
          count: Math.max(0, prevCount.count - 1),
        })
      }
      return { prevCount }
    },
    onSettled: () => {
      qc.invalidateQueries({ queryKey: notificationKeys.all })
    },
  })
}

export function useMarkAllNotificationsRead() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: notificationApi.markAllRead,
    onMutate: async () => {
      await qc.cancelQueries({ queryKey: notificationKeys.all })
      const prevCount = qc.getQueryData<UnreadCountResult>(notificationKeys.unreadCount)
      const now = new Date().toISOString()

      qc.setQueryData<UnreadCountResult>(notificationKeys.unreadCount, { count: 0 })
      qc.setQueriesData<PagedResult<NotificationItem>>(
        { queryKey: ['notifications', 'list'] },
        (old) => {
          if (!old) return old
          return {
            ...old,
            items: old.items.map((item) =>
              item.isRead ? item : { ...item, isRead: true, readAt: now },
            ),
          }
        },
      )
      return { prevCount }
    },
    onError: (_err, _vars, ctx) => {
      if (ctx?.prevCount) {
        qc.setQueryData(notificationKeys.unreadCount, ctx.prevCount)
      }
    },
    onSettled: () => {
      qc.invalidateQueries({ queryKey: notificationKeys.all })
    },
  })
}

export function useDeleteNotification() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => notificationApi.remove(id),
    onSettled: () => {
      qc.invalidateQueries({ queryKey: notificationKeys.all })
    },
  })
}
