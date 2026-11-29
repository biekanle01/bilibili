import type { NotificationVO, PageResultNotificationVO } from '@/api/generated/model'
import { getGetUnreadNotificationCountQueryKey } from '@/api/generated/notification/notification'

export const NOTIFICATION_PAGE_SIZE = 20

/**
 * 未读数量 Query Key 附带当前用户 ID，避免切换账号后复用上一个用户缓存。
 */
export function unreadCountQueryKey(userId: string | undefined) {
  return [...getGetUnreadNotificationCountQueryKey(), userId ?? 'anonymous'] as const
}

/**
 * 通知关联内容的路由：视频类跳详情，评论回复附带评论定位参数，关注跳用户主页。
 */
export function resolveNotificationLink(notification: NotificationVO): string | null {
  const targetId = notification.targetId
  if (!targetId) {
    return null
  }
  switch (notification.targetType) {
    case 'VIDEO':
      return `/video/${targetId}`
    case 'COMMENT': {
      const videoId = notification.videoId
      if (!videoId) {
        return null
      }
      return `/video/${videoId}?commentId=${encodeURIComponent(targetId)}`
    }
    case 'USER':
      return `/space/${targetId}`
    default:
      return null
  }
}

/**
 * 通知类型对应的动作文案，由触发用户昵称 + 动作拼接展示。
 */
export function notificationActionLabel(type: string | undefined): string {
  switch (type) {
    case 'VIDEO_LIKE':
      return '赞了你的视频'
    case 'VIDEO_COMMENT':
      return '评论了你的视频'
    case 'COMMENT_REPLY':
      return '回复了你的评论'
    case 'COMMENT_MENTION':
      return '在评论中提到了你'
    case 'USER_FOLLOW':
      return '关注了你'
    default:
      return '与你的内容互动'
  }
}

/**
 * 未读徽标：0 不展示，超过 99 展示 99+。
 */
export function formatUnreadBadge(count: number | undefined): string | null {
  if (!count || count <= 0) {
    return null
  }
  return count > 99 ? '99+' : String(count)
}

/**
 * 将列表中的指定通知标记为已读。
 */
export function applyNotificationRead(
  list: NotificationVO[],
  notificationId: string | undefined,
): NotificationVO[] {
  if (!notificationId) {
    return list
  }
  return list.map((notification) =>
    notification.id === notificationId ? { ...notification, read: true } : notification,
  )
}

/**
 * 将列表中的全部通知标记为已读。
 */
export function applyAllNotificationsRead(list: NotificationVO[]): NotificationVO[] {
  return list.map((notification) => (notification.read ? notification : { ...notification, read: true }))
}

/**
 * 将 SSE 实时到达的新通知插入第一页缓存，重复通知按 ID 去重。
 * 其他分页保持不动，避免破坏当前页数据与滚动位置。
 */
export function applyNotificationCreated(
  data: PageResultNotificationVO | undefined,
  notification: NotificationVO,
): PageResultNotificationVO | undefined {
  if (!data || !notification.id) {
    return data
  }
  const list = data.list ?? []
  if (list.some((item) => item.id === notification.id)) {
    return data
  }
  if ((data.page ?? 1) !== 1) {
    return data
  }
  const nextList = [notification, ...list].slice(0, NOTIFICATION_PAGE_SIZE)
  const total = (data.total ?? list.length) + 1
  return { ...data, list: nextList, total, hasMore: nextList.length < total }
}

/**
 * 发送者已注销时使用兜底昵称。
 */
export function notificationSenderName(notification: NotificationVO): string {
  return notification.senderNickname?.trim() || '已注销用户'
}
