import type { UserVO } from '@/api/generated/model'

export type AuthStatus = 'ANONYMOUS' | 'RESTORING' | 'AUTHENTICATED'

export interface AuthState {
  status: AuthStatus
  user: UserVO | null
}

export type UserPatch = { nickname?: string; avatarUrl?: string | null }

export type AuthAction =
  | { type: 'RESTORE_START' }
  | { type: 'RESTORE_SUCCESS'; user: UserVO }
  | { type: 'RESTORE_FAILURE' }
  | { type: 'AUTHENTICATED'; user: UserVO }
  | { type: 'UPDATE_USER'; patch: UserPatch }
  | { type: 'LOGOUT' }

export const initialAuthState: AuthState = {
  status: 'ANONYMOUS',
  user: null,
}

export function authReducer(state: AuthState, action: AuthAction): AuthState {
  switch (action.type) {
    case 'RESTORE_START':
      return { status: 'RESTORING', user: null }
    case 'RESTORE_SUCCESS':
      return { status: 'AUTHENTICATED', user: action.user }
    case 'RESTORE_FAILURE':
      return { status: 'ANONYMOUS', user: null }
    case 'AUTHENTICATED':
      return { status: 'AUTHENTICATED', user: action.user }
    case 'UPDATE_USER':
      if (state.status !== 'AUTHENTICATED' || !state.user) {
        return state
      }
      return { ...state, user: { ...state.user, ...action.patch } }
    case 'LOGOUT':
      return { status: 'ANONYMOUS', user: null }
    default:
      return state
  }
}

/** 只有命中这些规则的 401 才允许清理登录态，公开接口与登录/注册不在其中。 */
export const PROTECTED_URL_PREFIXES = ['/users']

export function isProtectedAuthUrl(url: string | undefined, method?: string): boolean {
  if (!url) {
    return false
  }
  const path = url.replace(/^https?:\/\/[^/]+/i, '').replace(/^\/api(?=\/)/, '')
  if (path === '/notifications' || path.startsWith('/notifications/')) {
    return true
  }
  if (PROTECTED_URL_PREFIXES.some((prefix) => path.startsWith(`${prefix}/`))) {
    return true
  }
  if ((method ?? 'GET').toUpperCase() === 'GET') {
    return false
  }
  if (path.startsWith('/comments/')) {
    return true
  }
  if (/^\/danmaku\/[^/]+\/report$/.test(path)) {
    return true
  }
  if (path.startsWith('/videos/upload/')) {
    return true
  }
  if (/^\/videos\/[^/]+\/like$/.test(path)) {
    return true
  }
  if (/^\/videos\/[^/]+\/favorite$/.test(path)) {
    return true
  }
  return /^\/videos\/[^/]+\/comments$/.test(path)
}
