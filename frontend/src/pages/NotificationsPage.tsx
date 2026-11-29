import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, Bell, CheckCheck, RotateCcw } from 'lucide-react'
import {
  getListNotificationsQueryKey,
  useGetUnreadNotificationCount,
  useListNotifications,
  useMarkAllNotificationsRead,
  useMarkNotificationRead,
} from '@/api/generated/notification/notification'
import type { NotificationVO, PageResultNotificationVO } from '@/api/generated/model'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import {
  Pagination,
  PaginationContent,
  PaginationItem,
  PaginationLink,
  PaginationNext,
  PaginationPrevious,
} from '@/components/ui/pagination'
import { Skeleton } from '@/components/ui/skeleton'
import UserAvatar from '@/components/user/UserAvatar'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import { formatDateTime } from '@/lib/format'
import {
  NOTIFICATION_PAGE_SIZE,
  applyAllNotificationsRead,
  applyNotificationRead,
  notificationActionLabel,
  notificationSenderName,
  resolveNotificationLink,
  unreadCountQueryKey,
} from '@/lib/notification-state'

export default function NotificationsPage() {
  const { status, user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parsePage(searchParams.get('page'))
  const authenticated = status === 'AUTHENTICATED'
  const [actionError, setActionError] = useState<string | null>(null)

  const listQuery = useListNotifications(
    { page, size: NOTIFICATION_PAGE_SIZE },
    { query: { enabled: authenticated, staleTime: 15_000 } },
  )
  const unreadQuery = useGetUnreadNotificationCount({
    query: {
      queryKey: unreadCountQueryKey(user?.id),
      enabled: authenticated,
      staleTime: 30_000,
      refetchInterval: 60_000,
    },
  })
  const markRead = useMarkNotificationRead()
  const markAllRead = useMarkAllNotificationsRead()

  useEffect(() => {
    if (status !== 'ANONYMOUS') {
      restoringSeenRef.current = true
      return
    }
    if (getToken() && !restoringSeenRef.current) {
      return
    }
    navigate(`/login?redirect=${encodeURIComponent(location.pathname + location.search)}`, {
      replace: true,
    })
  }, [status, location.pathname, location.search, navigate])

  const notifications = listQuery.data?.list ?? []
  const total = listQuery.data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / NOTIFICATION_PAGE_SIZE))
  const unreadCount = unreadQuery.data?.unreadCount ?? 0

  const pageNumbers = useMemo(() => {
    const numbers: number[] = []
    const start = Math.max(1, Math.min(page - 2, totalPages - 4))
    const end = Math.min(totalPages, start + 4)
    for (let current = start; current <= end; current += 1) {
      numbers.push(current)
    }
    return numbers
  }, [page, totalPages])

  const goToPage = (target: number) => {
    const next = Math.min(Math.max(target, 1), totalPages)
    setSearchParams(next === 1 ? {} : { page: String(next) })
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const updateUnreadCount = (next: number) => {
    queryClient.setQueryData(unreadCountQueryKey(user?.id), { unreadCount: next })
  }

  const invalidateNotificationQueries = () => {
    void queryClient.invalidateQueries({ queryKey: getListNotificationsQueryKey() })
    void queryClient.invalidateQueries({ queryKey: unreadCountQueryKey(user?.id) })
  }

  const handleOpen = (notification: NotificationVO) => {
    const link = resolveNotificationLink(notification)
    if (notification.id && !notification.read) {
      queryClient.setQueriesData<PageResultNotificationVO>(
        { queryKey: getListNotificationsQueryKey() },
        (data) => (data ? { ...data, list: applyNotificationRead(data.list ?? [], notification.id) } : data),
      )
      updateUnreadCount(Math.max(0, unreadCount - 1))
      setActionError(null)
      markRead.mutate(
        { notificationId: Number(notification.id) },
        {
          onError: (error) => {
            setActionError(error instanceof ApiError ? error.message : '标记已读失败，请稍后重试')
            invalidateNotificationQueries()
          },
        },
      )
    }
    if (link) {
      navigate(link)
    }
  }

  const handleMarkAll = () => {
    if (unreadCount <= 0 || markAllRead.isPending) {
      return
    }
    queryClient.setQueriesData<PageResultNotificationVO>(
      { queryKey: getListNotificationsQueryKey() },
      (data) => (data ? { ...data, list: applyAllNotificationsRead(data.list ?? []) } : data),
    )
    updateUnreadCount(0)
    setActionError(null)
    markAllRead.mutate(undefined, {
      onError: (error) => {
        setActionError(error instanceof ApiError ? error.message : '全部标记已读失败，请稍后重试')
        invalidateNotificationQueries()
      },
      onSuccess: invalidateNotificationQueries,
    })
  }

  if (status === 'RESTORING' || status === 'ANONYMOUS' || (authenticated && listQuery.isPending)) {
    return (
      <div className="space-y-4">
        <div className="flex items-end justify-between border-b border-border pb-3">
          <Skeleton className="h-7 w-32" />
          <Skeleton className="h-7 w-24" />
        </div>
        {Array.from({ length: 4 }).map((_, index) => (
          <div key={index} className="flex items-center gap-3 py-2">
            <Skeleton className="size-10" />
            <div className="flex flex-1 flex-col gap-2">
              <Skeleton className="h-4 w-48" />
              <Skeleton className="h-3 w-64" />
            </div>
          </div>
        ))}
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-3">
        <div className="flex flex-col gap-1">
          <h1 className="flex items-center gap-2 text-xl font-semibold">
            <Bell className="size-5" />
            站内通知
          </h1>
          <span className="text-xs text-muted-foreground">
            共 {total} 条{unreadCount > 0 ? `，${unreadCount} 条未读` : ''}
          </span>
        </div>
        <Button
          type="button"
          size="sm"
          variant="outline"
          disabled={unreadCount <= 0 || markAllRead.isPending}
          onClick={handleMarkAll}
        >
          <CheckCheck data-icon="inline-start" />
          {markAllRead.isPending ? '处理中…' : '全部标记已读'}
        </Button>
      </div>

      {actionError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>操作失败</AlertTitle>
          <AlertDescription>{actionError}</AlertDescription>
        </Alert>
      ) : null}

      {listQuery.isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>通知加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>
              {listQuery.error instanceof ApiError
                ? listQuery.error.message
                : '网络异常，请稍后重试'}
            </span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void listQuery.refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!listQuery.isError && notifications.length === 0 ? (
        <Alert>
          <AlertTitle>还没有通知</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>当有人点赞、评论、回复、提及或关注你时，通知会出现在这里。</span>
            <Button asChild variant="outline" size="sm" className="w-fit">
              <Link to="/">去逛逛</Link>
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!listQuery.isError && notifications.length > 0 ? (
        <ul className="flex flex-col divide-y divide-border border-y border-border">
          {notifications.map((notification, index) => {
            const senderName = notificationSenderName(notification)
            const link = resolveNotificationLink(notification)
            const unread = !notification.read
            return (
              <li key={notification.id ?? index}>
                <button
                  type="button"
                  className={`flex w-full items-start gap-3 px-2 py-3 text-left transition-colors hover:bg-muted ${
                    unread ? 'bg-muted/40' : ''
                  }`}
                  onClick={() => handleOpen(notification)}
                >
                  <span className="relative mt-0.5">
                    <UserAvatar
                      src={notification.senderAvatarUrl}
                      nickname={senderName}
                      size="sm"
                    />
                    {unread ? (
                      <span className="absolute -top-0.5 -right-0.5 size-2 rounded-full bg-destructive" />
                    ) : null}
                  </span>
                  <span className="flex min-w-0 flex-1 flex-col gap-1">
                    <span className="flex flex-wrap items-center gap-x-1.5 gap-y-0.5 text-sm">
                      <span className="font-medium">{senderName}</span>
                      <span className="text-muted-foreground">
                        {notificationActionLabel(notification.type)}
                      </span>
                      {unread ? (
                        <span className="ml-auto shrink-0 text-[11px] text-primary">未读</span>
                      ) : null}
                    </span>
                    {notification.content?.trim() ? (
                      <span className="line-clamp-2 text-sm break-words text-muted-foreground">
                        {notification.content}
                      </span>
                    ) : null}
                    <span className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                      <span>{notification.createdAt ? formatDateTime(notification.createdAt) : ''}</span>
                      {link ? null : <span className="text-destructive">关联内容已删除</span>}
                    </span>
                  </span>
                </button>
              </li>
            )
          })}
        </ul>
      ) : null}

      {!listQuery.isError && totalPages > 1 ? (
        <Pagination>
          <PaginationContent>
            <PaginationItem>
              <PaginationPrevious
                href="#"
                text="上一页"
                aria-disabled={page <= 1}
                className={page <= 1 ? 'pointer-events-none opacity-50' : undefined}
                onClick={(event) => {
                  event.preventDefault()
                  if (page > 1) goToPage(page - 1)
                }}
              />
            </PaginationItem>
            {pageNumbers.map((number) => (
              <PaginationItem key={number}>
                <PaginationLink
                  href="#"
                  isActive={number === page}
                  onClick={(event) => {
                    event.preventDefault()
                    goToPage(number)
                  }}
                >
                  {number}
                </PaginationLink>
              </PaginationItem>
            ))}
            <PaginationItem>
              <PaginationNext
                href="#"
                text="下一页"
                aria-disabled={page >= totalPages}
                className={page >= totalPages ? 'pointer-events-none opacity-50' : undefined}
                onClick={(event) => {
                  event.preventDefault()
                  if (page < totalPages) goToPage(page + 1)
                }}
              />
            </PaginationItem>
          </PaginationContent>
        </Pagination>
      ) : null}
    </div>
  )
}

function parsePage(value: string | null): number {
  const parsed = Number(value)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : 1
}
