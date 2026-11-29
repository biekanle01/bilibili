import { Link } from 'react-router-dom'
import { Bell } from 'lucide-react'
import { useGetUnreadNotificationCount } from '@/api/generated/notification/notification'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import { formatUnreadBadge, unreadCountQueryKey } from '@/lib/notification-state'

/**
 * Header 通知入口：仅登录后展示，未读数 60 秒轮询刷新。
 */
export default function NotificationBell() {
  const { status, user } = useAuth()
  const { data } = useGetUnreadNotificationCount({
    query: {
      queryKey: unreadCountQueryKey(user?.id),
      enabled: status === 'AUTHENTICATED',
      staleTime: 30_000,
      refetchInterval: 60_000,
    },
  })

  if (status !== 'AUTHENTICATED') {
    return null
  }

  const badge = formatUnreadBadge(data?.unreadCount)

  return (
    <Button asChild variant="ghost" size="icon" className="relative">
      <Link to="/notifications" aria-label={badge ? `站内通知，${badge} 条未读` : '站内通知'}>
        <Bell />
        {badge ? (
          <span className="absolute -top-0.5 -right-0.5 flex min-w-4 items-center justify-center rounded-full bg-destructive px-1 text-[10px] leading-4 font-medium text-white">
            {badge}
          </span>
        ) : null}
      </Link>
    </Button>
  )
}
