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
})

describe('isProtectedAuthUrl', () => {
  it('仅受保护前缀命中', () => {
    expect(isProtectedAuthUrl('/users/me')).toBe(true)
    expect(isProtectedAuthUrl('/api/users/me')).toBe(true)
    expect(isProtectedAuthUrl('/users/me?x=1')).toBe(true)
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
})
