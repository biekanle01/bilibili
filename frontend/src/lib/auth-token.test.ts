import { beforeEach, describe, expect, it, vi } from 'vitest'
import { clearToken, getToken, setToken, subscribeToken } from './auth-token'

function installStorage(): Map<string, string> {
  const store = new Map<string, string>()
  vi.stubGlobal('localStorage', {
    getItem: (key: string) => store.get(key) ?? null,
    setItem: (key: string, value: string) => {
      store.set(key, value)
    },
    removeItem: (key: string) => {
      store.delete(key)
    },
  })
  return store
}

describe('auth-token', () => {
  beforeEach(() => {
    installStorage()
  })

  it('读写与清除 Token', () => {
    expect(getToken()).toBeNull()
    setToken('jwt-token')
    expect(getToken()).toBe('jwt-token')
    clearToken()
    expect(getToken()).toBeNull()
  })

  it('变化时通知订阅者，退订后不再通知', () => {
    const listener = vi.fn()
    const unsubscribe = subscribeToken(listener)

    setToken('jwt-token')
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
