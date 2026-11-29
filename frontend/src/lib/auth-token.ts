/**
 * Access Token 仅保存在内存中，避免被 XSS 从 localStorage 读取。
 * Refresh Token 由服务端通过 HttpOnly Cookie 下发，前端不可读取。
 * 页面刷新后 Access Token 丢失，由 AuthProvider 调用 /auth/refresh 重新获取。
 */
let accessToken: string | null = null

type TokenListener = () => void

const listeners = new Set<TokenListener>()

function notify(): void {
  listeners.forEach((listener) => listener())
}

export function getToken(): string | null {
  return accessToken
}

export function setToken(token: string): void {
  accessToken = token
  notify()
}

export function clearToken(): void {
  if (accessToken === null) {
    return
  }
  accessToken = null
  notify()
}

export function subscribeToken(listener: TokenListener): () => void {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}
