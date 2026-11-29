import { describe, expect, it } from 'vitest'
import type { NotificationVO } from '@/api/generated/model'
import {
  applyAllNotificationsRead,
  applyNotificationCreated,
  applyNotificationRead,
  formatUnreadBadge,
  notificationActionLabel,
  notificationSenderName,
  resolveNotificationLink,
} from './notification-state'

const base: NotificationVO = {
  id: '1',
  type: 'VIDEO_LIKE',
  targetType: 'VIDEO',
  targetId: '10',
  senderId: '2',
  senderNickname: '爱丽丝',
  read: false,
}

describe('resolveNotificationLink', () => {
  it('视频类通知跳转视频详情', () => {
    expect(resolveNotificationLink(base)).toBe('/video/10')
  })

  it('评论回复跳转视频并附带评论定位参数', () => {
    expect(
      resolveNotificationLink({
        ...base,
        targetType: 'COMMENT',
        targetId: '5',
        videoId: '10',
      }),
    ).toBe('/video/10?commentId=5')
  })

  it('关注通知跳转触发用户主页', () => {
    expect(
      resolveNotificationLink({ ...base, type: 'USER_FOLLOW', targetType: 'USER', targetId: '2' }),
    ).toBe('/space/2')
  })

  it('关联对象缺失时返回 null', () => {
    expect(resolveNotificationLink({ ...base, targetId: undefined })).toBeNull()
    expect(resolveNotificationLink({ ...base, targetType: 'COMMENT', targetId: '5', videoId: undefined })).toBeNull()
    expect(resolveNotificationLink({ ...base, targetType: 'UNKNOWN' })).toBeNull()
  })
})

describe('notificationActionLabel', () => {
  it('覆盖通知类型', () => {
    expect(notificationActionLabel('VIDEO_LIKE')).toBe('赞了你的视频')
    expect(notificationActionLabel('VIDEO_COMMENT')).toBe('评论了你的视频')
    expect(notificationActionLabel('COMMENT_REPLY')).toBe('回复了你的评论')
    expect(notificationActionLabel('COMMENT_MENTION')).toBe('在评论中提到了你')
    expect(notificationActionLabel('USER_FOLLOW')).toBe('关注了你')
    expect(notificationActionLabel(undefined)).toBe('与你的内容互动')
  })
})

describe('formatUnreadBadge', () => {
  it('0 与非法值不展示', () => {
    expect(formatUnreadBadge(0)).toBeNull()
    expect(formatUnreadBadge(undefined)).toBeNull()
    expect(formatUnreadBadge(-3)).toBeNull()
  })

  it('超过 99 展示 99+', () => {
    expect(formatUnreadBadge(8)).toBe('8')
    expect(formatUnreadBadge(99)).toBe('99')
    expect(formatUnreadBadge(100)).toBe('99+')
  })
})

describe('已读状态更新', () => {
  it('单条已读只修改目标通知', () => {
    const list = [base, { ...base, id: '2' }]
    const updated = applyNotificationRead(list, '1')
    expect(updated[0].read).toBe(true)
    expect(updated[1].read).toBe(false)
    expect(applyNotificationRead(list, undefined)).toBe(list)
  })

  it('全部已读标记所有通知', () => {
    const updated = applyAllNotificationsRead([base, { ...base, id: '2', read: true }])
    expect(updated.every((notification) => notification.read)).toBe(true)
  })
})

describe('notificationSenderName', () => {
  it('昵称为空时使用已注销用户', () => {
    expect(notificationSenderName(base)).toBe('爱丽丝')
    expect(notificationSenderName({ ...base, senderNickname: '  ' })).toBe('已注销用户')
    expect(notificationSenderName({ ...base, senderNickname: undefined })).toBe('已注销用户')
  })
})

describe('applyNotificationCreated', () => {
  const page = {
    list: [base, { ...base, id: '2' }],
    page: 1,
    size: 20,
    total: 2,
    hasMore: false,
  }

  it('新通知插入第一页并更新总数', () => {
    const updated = applyNotificationCreated(page, { ...base, id: '3' })
    expect(updated?.list?.[0].id).toBe('3')
    expect(updated?.total).toBe(3)
    expect(updated?.list).toHaveLength(3)
  })

  it('已存在的通知不会重复插入', () => {
    const updated = applyNotificationCreated(page, { ...base, id: '1' })
    expect(updated).toBe(page)
  })

  it('非第一页不插入，避免分页错位', () => {
    const secondPage = { ...page, page: 2 }
    expect(applyNotificationCreated(secondPage, { ...base, id: '3' })).toBe(secondPage)
  })

  it('无缓存或缺少 ID 时保持原样', () => {
    expect(applyNotificationCreated(undefined, base)).toBeUndefined()
    expect(applyNotificationCreated(page, { ...base, id: undefined })).toBe(page)
  })
})
