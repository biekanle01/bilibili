const TOKEN_KEY = 'bilibili_token'

type TokenListener = () => void

const listeners = new Set<TokenListener>()

function notify(): void {
  listeners.forEach((listener) => listener())
}

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token: string): void {
  localStorage.setItem(TOKEN_KEY, token)
  notify()
}

export function clearToken(): void {
  if (localStorage.getItem(TOKEN_KEY) === null) {
    return
  }
  localStorage.removeItem(TOKEN_KEY)
  notify()
}

export function subscribeToken(listener: TokenListener): () => void {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}
