import { beforeEach, describe, expect, it, vi } from 'vitest'
import { clearToken, getToken, setToken, subscribeToken } from './auth-token'

describe('auth-token', () => {
  beforeEach(() => {
    clearToken()
  })

  it('读写与清除内存中的 Access Token', () => {
    expect(getToken()).toBeNull()
    setToken('access-token')
    expect(getToken()).toBe('access-token')
    clearToken()
    expect(getToken()).toBeNull()
  })

  it('不写入 localStorage，避免 XSS 持久化窃取', () => {
    const setItem = vi.fn()
    vi.stubGlobal('localStorage', { setItem, getItem: vi.fn(), removeItem: vi.fn() })
    setToken('access-token')
    expect(setItem).not.toHaveBeenCalled()
    vi.unstubAllGlobals()
  })

  it('变化时通知订阅者，退订后不再通知', () => {
    const listener = vi.fn()
    const unsubscribe = subscribeToken(listener)

    setToken('access-token')
    expect(listener).toHaveBeenCalledTimes(1)

    clearToken()
    expect(listener).toHaveBeenCalledTimes(2)

    unsubscribe()
    setToken('another-token')
    expect(listener).toHaveBeenCalledTimes(2)
  })

  it('无 Token 时清除不触发通知', () => {
    const listener = vi.fn()
    const unsubscribe = subscribeToken(listener)

    clearToken()
    expect(listener).not.toHaveBeenCalled()

    unsubscribe()
  })
})
