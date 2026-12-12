import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Bell, CheckCheck } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger, Tooltip } from '@/components/ui/menu'
import { Spinner } from '@/components/ui/states'
import { cn } from '@/lib/utils'
import { useAuthStore } from '@/stores/auth'
import {
  useMarkAllNotificationsRead,
  useMarkNotificationRead,
  useNotifications,
  useUnreadNotificationCount,
} from './hooks'
import { formatRelativeTime, NOTIFICATION_META, notificationsPagePath } from './notificationMeta'
import type { NotificationItem } from './types'

export function NotificationBell() {
  const [open, setOpen] = useState(false)
  const navigate = useNavigate()
  const role = useAuthStore((s) => s.user?.role)

  const { data: unreadData } = useUnreadNotificationCount()
  const unreadCount = unreadData?.count ?? 0

  const { data: listData, isLoading } = useNotifications({
    page: 1,
    size: 10,
    enabled: open,
  })
  const markRead = useMarkNotificationRead()
  const markAllRead = useMarkAllNotificationsRead()

  const items = listData?.items ?? []
  const allPath = notificationsPagePath(role)

  function handleItemClick(item: NotificationItem) {
    if (!item.isRead) {
      markRead.mutate(item.id)
    }
    setOpen(false)
    if (item.link) {
      navigate(item.link)
    }
  }

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <Tooltip content="Thông báo">
        <PopoverTrigger asChild>
          <Button
            variant="outline"
            size="icon"
            className="relative rounded-full"
            aria-label={unreadCount > 0 ? `Thông báo (${unreadCount} chưa đọc)` : 'Thông báo'}
          >
            <Bell className="size-4" />
            {unreadCount > 0 && (
              <span
                data-testid="notification-unread-badge"
                className="absolute -right-1 -top-1 flex min-w-5 items-center justify-center rounded-full bg-danger px-1 text-[11px] font-bold leading-5 text-white shadow-sm"
              >
                {unreadCount > 99 ? '99+' : unreadCount}
              </span>
            )}
          </Button>
        </PopoverTrigger>
      </Tooltip>

      <PopoverContent align="end" className="w-[22rem] p-0 sm:w-96">
        <div className="flex items-center justify-between border-b px-4 py-3">
          <div className="flex items-center gap-2">
            <h2 className="text-sm font-semibold">Thông báo</h2>
            {unreadCount > 0 && (
              <span className="rounded-full bg-primary-soft px-2 py-0.5 text-xs font-medium text-primary">
                {unreadCount} mới
              </span>
            )}
          </div>
          {unreadCount > 0 && (
            <Button
              variant="ghost"
              size="sm"
              className="h-7 px-2 text-xs text-primary"
              disabled={markAllRead.isPending}
              onClick={() => markAllRead.mutate()}
            >
              <CheckCheck className="size-3.5" /> Đọc tất cả
            </Button>
          )}
        </div>

        <div className="max-h-96 overflow-y-auto divide-y">
          {isLoading ? (
            <div className="flex items-center justify-center py-10">
              <Spinner className="size-5" />
            </div>
          ) : items.length === 0 ? (
            <div className="px-4 py-10 text-center text-sm text-muted-foreground">
              Bạn chưa có thông báo nào.
            </div>
          ) : (
            items.map((item) => {
              const meta = NOTIFICATION_META[item.type]
              const Icon = meta?.icon ?? Bell
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => handleItemClick(item)}
                  className={cn(
                    'flex w-full items-start gap-3 px-4 py-3 text-left transition-colors hover:bg-muted/60',
                    !item.isRead && 'bg-primary-soft/30',
                  )}
                >
                  <div
                    className={cn(
                      'mt-0.5 flex size-8 shrink-0 items-center justify-center rounded-full',
                      meta?.iconBg ?? 'bg-muted text-foreground',
                    )}
                  >
                    <Icon className="size-4" />
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="flex items-start justify-between gap-2">
                      <p
                        className={cn(
                          'text-sm leading-snug',
                          !item.isRead ? 'font-semibold text-foreground' : 'font-medium text-foreground/85',
                        )}
                      >
                        {item.title}
                      </p>
                      {!item.isRead && (
                        <span
                          className="mt-1.5 size-2 shrink-0 rounded-full bg-primary"
                          aria-label="Chưa đọc"
                        />
                      )}
                    </div>
                    {item.message && (
                      <p className="mt-0.5 line-clamp-2 text-xs text-muted-foreground">
                        {item.message}
                      </p>
                    )}
                    <p className="mt-1 text-[11px] text-muted-foreground">
                      {formatRelativeTime(item.createdAt)}
                    </p>
                  </div>
                </button>
              )
            })
          )}
        </div>

        <div className="border-t p-2">
          <Button
            variant="ghost"
            size="sm"
            className="w-full justify-center text-xs font-medium text-primary"
            onClick={() => {
              setOpen(false)
              navigate(allPath)
            }}
          >
            Xem tất cả thông báo
          </Button>
        </div>
      </PopoverContent>
    </Popover>
  )
}
