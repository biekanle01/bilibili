import { describe, expect, it } from 'vitest'
import {
  authReducer,
  initialAuthState,
  isProtectedAuthUrl,
  type AuthState,
} from './auth-state'
import type { UserVO } from '@/api/generated/model'

const user: UserVO = {
  id: '1',
  username: 'Alice_01',
  nickname: '爱丽丝',
  avatarUrl: null,
  role: 'USER',
  createdAt: '2026-11-28T22:00:00',
}

describe('authReducer', () => {
  it('无 Token 时保持匿名', () => {
    expect(initialAuthState).toEqual<AuthState>({ status: 'ANONYMOUS', user: null })
  })

  it('恢复成功进入已登录', () => {
    const restoring = authReducer(initialAuthState, { type: 'RESTORE_START' })
    const authenticated = authReducer(restoring, { type: 'RESTORE_SUCCESS', user })

    expect(restoring.status).toBe('RESTORING')
    expect(authenticated.status).toBe('AUTHENTICATED')
    expect(authenticated.user).toEqual(user)
  })

  it('恢复失败回到匿名', () => {
    const restoring = authReducer(initialAuthState, { type: 'RESTORE_START' })
    const failed = authReducer(restoring, { type: 'RESTORE_FAILURE' })

    expect(failed).toEqual<AuthState>({ status: 'ANONYMOUS', user: null })
  })

  it('登录成功与退出登录', () => {
    const authenticated = authReducer(initialAuthState, { type: 'AUTHENTICATED', user })
    const loggedOut = authReducer(authenticated, { type: 'LOGOUT' })

    expect(authenticated.status).toBe('AUTHENTICATED')
    expect(loggedOut).toEqual<AuthState>({ status: 'ANONYMOUS', user: null })
  })

  it('更新当前用户资料字段', () => {
    const authenticated = authReducer(initialAuthState, { type: 'AUTHENTICATED', user })
    const updated = authReducer(authenticated, {
      type: 'UPDATE_USER',
      patch: { nickname: '新昵称', avatarUrl: 'http://localhost:9000/bilibili-media/a.webp' },
    })

    expect(updated.user).toEqual({
      ...user,
      nickname: '新昵称',
      avatarUrl: 'http://localhost:9000/bilibili-media/a.webp',
    })
    expect(authReducer(initialAuthState, { type: 'UPDATE_USER', patch: { nickname: 'x' } })).toEqual(
      initialAuthState,
    )
  })
})

describe('isProtectedAuthUrl', () => {
  it('仅受保护前缀命中', () => {
    expect(isProtectedAuthUrl('/users/me')).toBe(true)
    expect(isProtectedAuthUrl('/api/users/me')).toBe(true)
    expect(isProtectedAuthUrl('/users/me?x=1')).toBe(true)
    expect(isProtectedAuthUrl('/users/me/profile')).toBe(true)
    expect(isProtectedAuthUrl('/api/users/me/profile')).toBe(true)
    expect(isProtectedAuthUrl('/users/me/nickname-availability')).toBe(true)
    expect(isProtectedAuthUrl('/api/users/me/avatar', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('http://localhost:8080/api/users/me')).toBe(true)
  })

  it('公开与认证接口不触发清理', () => {
    expect(isProtectedAuthUrl('/auth/login')).toBe(false)
    expect(isProtectedAuthUrl('/auth/register')).toBe(false)
    expect(isProtectedAuthUrl('/videos')).toBe(false)
    expect(isProtectedAuthUrl('/videos/1')).toBe(false)
    expect(isProtectedAuthUrl(undefined)).toBe(false)
    expect(isProtectedAuthUrl('/users')).toBe(false)
  })

  it('评论写接口 401 触发清理，读接口不触发', () => {
    expect(isProtectedAuthUrl('/videos/1/comments', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/videos/1/comments')).toBe(false)
    expect(isProtectedAuthUrl('/videos/1/comments', 'GET')).toBe(false)
    expect(isProtectedAuthUrl('/comments/5', 'DELETE')).toBe(true)
    expect(isProtectedAuthUrl('/api/comments/5', 'DELETE')).toBe(true)
  })

  it('点赞写接口 401 触发清理，状态查询不触发', () => {
    expect(isProtectedAuthUrl('/videos/1/like', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/videos/1/like', 'DELETE')).toBe(true)
    expect(isProtectedAuthUrl('/api/videos/1/like', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/videos/1/like')).toBe(false)
    expect(isProtectedAuthUrl('/videos/1/like', 'GET')).toBe(false)
  })

  it('收藏写接口 401 触发清理，状态查询不触发', () => {
    expect(isProtectedAuthUrl('/videos/1/favorite', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/videos/1/favorite', 'DELETE')).toBe(true)
    expect(isProtectedAuthUrl('/api/videos/1/favorite', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/videos/1/favorite')).toBe(false)
    expect(isProtectedAuthUrl('/videos/1/favorite', 'GET')).toBe(false)
  })

  it('视频上传接口 401 触发清理', () => {
    expect(isProtectedAuthUrl('/videos/upload/init', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/videos/upload/complete', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/videos/upload/abc', 'DELETE')).toBe(true)
  })

  it('弹幕举报接口 401 触发清理，其他弹幕接口不误触发', () => {
    expect(isProtectedAuthUrl('/danmaku/5/report', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/api/danmaku/5/report', 'POST')).toBe(true)
    expect(isProtectedAuthUrl('/danmaku/5/report')).toBe(false)
    expect(isProtectedAuthUrl('/danmaku/5', 'DELETE')).toBe(false)
    expect(isProtectedAuthUrl('/videos/1/danmaku', 'POST')).toBe(false)
  })

  it('通知接口 401 触发清理', () => {
    expect(isProtectedAuthUrl('/notifications')).toBe(true)
    expect(isProtectedAuthUrl('/api/notifications')).toBe(true)
    expect(isProtectedAuthUrl('/notifications/unread-count')).toBe(true)
    expect(isProtectedAuthUrl('/api/notifications/5/read', 'PUT')).toBe(true)
    expect(isProtectedAuthUrl('/notifications/read-all', 'PUT')).toBe(true)
  })
})
