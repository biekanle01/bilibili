import { useEffect, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { getListNotificationsQueryKey } from '@/api/generated/notification/notification'
import type { PageResultNotificationVO } from '@/api/generated/model'
import { useAuth } from '@/contexts/AuthContext'
import { NotificationSseClient } from '@/lib/notification-stream'
import { applyNotificationCreated, unreadCountQueryKey } from '@/lib/notification-state'

/**
 * 全局通知 SSE 生命周期：登录后建立唯一连接，退出或切换账号时关闭旧连接。
 */
export default function NotificationRealtimeProvider({ children }: { children: ReactNode }) {
  const { status, user } = useAuth()
  const queryClient = useQueryClient()
  const userId = status === 'AUTHENTICATED' ? user?.id : undefined

  useEffect(() => {
    if (!userId) {
      return
    }
    const client = new NotificationSseClient(userId, {
      onNotification: (notification) => {
        queryClient.setQueriesData<PageResultNotificationVO>(
          { queryKey: getListNotificationsQueryKey() },
          (data) => applyNotificationCreated(data, notification),
        )
      },
      onUnreadCount: (unreadCount) => {
        queryClient.setQueryData(unreadCountQueryKey(userId), { unreadCount })
      },
      onOpen: (reconnected) => {
        // 每次连接成功都以服务端真实未读数为准；重连后补齐断线期间遗漏的通知。
        void queryClient.invalidateQueries({ queryKey: unreadCountQueryKey(userId) })
        if (reconnected) {
          void queryClient.invalidateQueries({
            queryKey: getListNotificationsQueryKey(),
            refetchType: 'active',
          })
        }
      },
    })
    client.start()
    return () => client.stop()
  }, [userId, queryClient])

  return <>{children}</>
}
