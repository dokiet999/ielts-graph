import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Bell, Check, CheckCheck, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Pagination } from '@/components/ui/pagination'
import { EmptyState, ErrorState, PageLoader } from '@/components/ui/states'
import { errorMessage } from '@/lib/api'
import { cn, formatDateTime } from '@/lib/utils'
import {
  useDeleteNotification,
  useMarkAllNotificationsRead,
  useMarkNotificationRead,
  useNotifications,
  useUnreadNotificationCount,
} from './hooks'
import { formatRelativeTime, NOTIFICATION_META } from './notificationMeta'
import type { NotificationItem } from './types'

const PAGE_SIZE = 15

export function NotificationsPage() {
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [page, setPage] = useState(1)
  const navigate = useNavigate()

  const { data: unreadData } = useUnreadNotificationCount()
  const unreadCount = unreadData?.count ?? 0

  const { data, isLoading, error, refetch } = useNotifications({
    unreadOnly,
    page,
    size: PAGE_SIZE,
  })
  const markRead = useMarkNotificationRead()
  const markAllRead = useMarkAllNotificationsRead()
  const removeNotification = useDeleteNotification()

  function handleFilterChange(nextUnreadOnly: boolean) {
    setUnreadOnly(nextUnreadOnly)
    setPage(1)
  }

  function handleOpen(item: NotificationItem) {
    if (!item.isRead) {
      markRead.mutate(item.id)
    }
    if (item.link) {
      navigate(item.link)
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2.5">
            <h1 className="text-2xl font-bold tracking-tight">Thông báo</h1>
            {unreadCount > 0 && <Badge tone="primary">{unreadCount} chưa đọc</Badge>}
          </div>
          <p className="mt-1 text-sm text-muted-foreground">
            Cập nhật mới nhất về bài làm, chấm điểm, khóa học và kiểm duyệt.
          </p>
        </div>

        <Button
          variant="outline"
          size="sm"
          disabled={unreadCount === 0 || markAllRead.isPending}
          onClick={() => markAllRead.mutate()}
        >
          <CheckCheck className="size-4" /> Đánh dấu tất cả đã đọc
        </Button>
      </div>

      <div className="flex items-center gap-2 border-b pb-3">
        <Button
          variant={!unreadOnly ? 'primary' : 'ghost'}
          size="sm"
          onClick={() => handleFilterChange(false)}
        >
          Tất cả
        </Button>
        <Button
          variant={unreadOnly ? 'primary' : 'ghost'}
          size="sm"
          onClick={() => handleFilterChange(true)}
        >
          Chưa đọc {unreadCount > 0 ? `(${unreadCount})` : ''}
        </Button>
      </div>

      {isLoading ? (
        <PageLoader />
      ) : error ? (
        <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />
      ) : !data || data.items.length === 0 ? (
        <EmptyState
          icon={Bell}
          title={unreadOnly ? 'Không có thông báo chưa đọc' : 'Chưa có thông báo nào'}
          description={
            unreadOnly
              ? 'Bạn đã đọc hết các thông báo hiện có.'
              : 'Các thông báo về học tập và hoạt động hệ thống sẽ hiển thị tại đây.'
          }
        />
      ) : (
        <>
          <div className="overflow-hidden rounded-2xl border bg-surface divide-y">
            {data.items.map((item) => {
              const meta = NOTIFICATION_META[item.type]
              const Icon = meta?.icon ?? Bell
              return (
                <div
                  key={item.id}
                  className={cn(
                    'flex items-start gap-4 px-5 py-4 transition-colors',
                    !item.isRead && 'bg-primary-soft/25',
                    item.link && 'hover:bg-muted/40',
                  )}
                >
                  <div
                    className={cn(
                      'mt-0.5 flex size-10 shrink-0 items-center justify-center rounded-full',
                      meta?.iconBg ?? 'bg-muted text-foreground',
                    )}
                  >
                    <Icon className="size-5" />
                  </div>

                  <div
                    role={item.link ? 'button' : undefined}
                    tabIndex={item.link ? 0 : undefined}
                    onClick={() => item.link && handleOpen(item)}
                    onKeyDown={(e) => {
                      if (item.link && (e.key === 'Enter' || e.key === ' ')) {
                        e.preventDefault()
                        handleOpen(item)
                      }
                    }}
                    className={cn('min-w-0 flex-1', item.link && 'cursor-pointer')}
                  >
                    <div className="flex flex-wrap items-center gap-2">
                      {meta && <Badge tone={meta.tone}>{meta.label}</Badge>}
                      {!item.isRead && (
                        <span className="inline-flex items-center gap-1 text-xs font-medium text-primary">
                          <span className="size-2 rounded-full bg-primary" /> Chưa đọc
                        </span>
                      )}
                      <span
                        className="text-xs text-muted-foreground"
                        title={formatDateTime(item.createdAt)}
                      >
                        {formatRelativeTime(item.createdAt)}
                      </span>
                    </div>

                    <p
                      className={cn(
                        'mt-1.5 text-[15px] leading-snug',
                        !item.isRead ? 'font-semibold text-foreground' : 'font-medium text-foreground/90',
                      )}
                    >
                      {item.title}
                    </p>
                    {item.message && (
                      <p className="mt-1 text-sm text-muted-foreground">{item.message}</p>
                    )}
                  </div>

                  <div className="flex shrink-0 items-center gap-1">
                    {!item.isRead && (
                      <Button
                        variant="ghost"
                        size="icon"
                        className="size-8"
                        title="Đánh dấu đã đọc"
                        aria-label="Đánh dấu đã đọc"
                        disabled={markRead.isPending}
                        onClick={() => markRead.mutate(item.id)}
                      >
                        <Check className="size-4" />
                      </Button>
                    )}
                    <Button
                      variant="ghost"
                      size="icon"
                      className="size-8 text-muted-foreground hover:text-danger"
                      title="Xóa thông báo"
                      aria-label="Xóa thông báo"
                      disabled={removeNotification.isPending}
                      onClick={() => removeNotification.mutate(item.id)}
                    >
                      <Trash2 className="size-4" />
                    </Button>
                  </div>
                </div>
              )
            })}
          </div>

          <Pagination
            page={data.page}
            totalPages={data.totalPages}
            totalItems={data.total}
            pageSize={data.size}
            itemLabel="thông báo"
            onPageChange={setPage}
          />
        </>
      )}
    </div>
  )
}
