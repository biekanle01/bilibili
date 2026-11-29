import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useReducer,
  type ReactNode,
} from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { login as loginRequest, register as registerRequest } from '@/api/generated/auth/auth'
import type { AuthTokenVO, LoginRequest, RegisterRequest, UserVO } from '@/api/generated/model'
import { logoutRequest } from '@/lib/account-api'
import { refreshSession } from '@/lib/axios'
import { authReducer, type AuthStatus, type UserPatch } from '@/lib/auth-state'
import { clearToken, getToken, setToken, subscribeToken } from '@/lib/auth-token'

interface AuthContextValue {
  status: AuthStatus
  user: UserVO | null
  login: (payload: LoginRequest) => Promise<AuthTokenVO>
  register: (payload: RegisterRequest) => Promise<AuthTokenVO>
  logout: () => void
  updateUser: (patch: UserPatch) => void
  /** 修改密码等服务端重新签发 Access Token 后同步本地状态。 */
  applySession: (tokens: AuthTokenVO) => void
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [state, dispatch] = useReducer(authReducer, { status: 'RESTORING', user: null })

  useEffect(() => {
    let cancelled = false
    // Access Token 只在内存中，刷新页面后通过 HttpOnly Refresh Cookie 恢复登录态。
    refreshSession()
      .then((tokens) => {
        if (!cancelled) {
          dispatch({ type: 'RESTORE_SUCCESS', user: tokens.user })
        }
      })
      .catch(() => {
        if (!cancelled) {
          dispatch({ type: 'RESTORE_FAILURE' })
        }
      })
    return () => {
      cancelled = true
    }
  }, [])

  useEffect(
    () =>
      subscribeToken(() => {
        if (getToken()) {
          return
        }
        // 刷新失败或主动清除 Token 时，清理登录态与前一个账号的查询缓存，防止串号。
        dispatch({ type: 'LOGOUT' })
        queryClient.clear()
      }),
    [queryClient],
  )

  const login = useCallback(
    async (payload: LoginRequest): Promise<AuthTokenVO> => {
      const result = await loginRequest(payload)
      queryClient.clear()
      setToken(result.token)
      dispatch({ type: 'AUTHENTICATED', user: result.user })
      return result
    },
    [queryClient],
  )

  const register = useCallback(
    async (payload: RegisterRequest): Promise<AuthTokenVO> => {
      const result = await registerRequest(payload)
      queryClient.clear()
      setToken(result.token)
      dispatch({ type: 'AUTHENTICATED', user: result.user })
      return result
    },
    [queryClient],
  )

  const logout = useCallback(() => {
    void logoutRequest().catch(() => undefined)
    clearToken()
    dispatch({ type: 'LOGOUT' })
    queryClient.clear()
  }, [queryClient])

  const updateUser = useCallback((patch: UserPatch) => {
    dispatch({ type: 'UPDATE_USER', patch })
  }, [])

  const applySession = useCallback((tokens: AuthTokenVO) => {
    setToken(tokens.token)
    dispatch({ type: 'AUTHENTICATED', user: tokens.user })
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      status: state.status,
      user: state.user,
      login,
      register,
      logout,
      updateUser,
      applySession,
    }),
    [state.status, state.user, login, register, logout, updateUser, applySession],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext)
  if (!value) {
    throw new Error('useAuth 必须在 AuthProvider 内使用')
  }
  return value
}
