import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useReducer,
  type ReactNode,
} from 'react'
import { login as loginRequest, register as registerRequest } from '@/api/generated/auth/auth'
import type { AuthTokenVO, LoginRequest, RegisterRequest, UserVO } from '@/api/generated/model'
import { getCurrentUser } from '@/api/generated/user/user'
import { ApiError } from '@/lib/axios'
import { authReducer, initialAuthState, type AuthStatus, type UserPatch } from '@/lib/auth-state'
import { clearToken, getToken, setToken, subscribeToken } from '@/lib/auth-token'

interface AuthContextValue {
  status: AuthStatus
  user: UserVO | null
  login: (payload: LoginRequest) => Promise<AuthTokenVO>
  register: (payload: RegisterRequest) => Promise<AuthTokenVO>
  logout: () => void
  updateUser: (patch: UserPatch) => void
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, dispatch] = useReducer(authReducer, initialAuthState)

  useEffect(() => {
    let cancelled = false
    if (!getToken()) {
      return
    }
    dispatch({ type: 'RESTORE_START' })
    getCurrentUser()
      .then((user) => {
        if (!cancelled) {
          dispatch({ type: 'RESTORE_SUCCESS', user })
        }
      })
      .catch((error: unknown) => {
        if (cancelled) {
          return
        }
        if (error instanceof ApiError && error.status === 401) {
          clearToken()
        }
        dispatch({ type: 'RESTORE_FAILURE' })
      })
    return () => {
      cancelled = true
    }
  }, [])

  useEffect(
    () =>
      subscribeToken(() => {
        if (!getToken()) {
          dispatch({ type: 'LOGOUT' })
        }
      }),
    [],
  )

  const login = useCallback(async (payload: LoginRequest): Promise<AuthTokenVO> => {
    const result = await loginRequest(payload)
    setToken(result.token)
    dispatch({ type: 'AUTHENTICATED', user: result.user })
    return result
  }, [])

  const register = useCallback(async (payload: RegisterRequest): Promise<AuthTokenVO> => {
    const result = await registerRequest(payload)
    setToken(result.token)
    dispatch({ type: 'AUTHENTICATED', user: result.user })
    return result
  }, [])

  const logout = useCallback(() => {
    clearToken()
    dispatch({ type: 'LOGOUT' })
  }, [])

  const updateUser = useCallback((patch: UserPatch) => {
    dispatch({ type: 'UPDATE_USER', patch })
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      status: state.status,
      user: state.user,
      login,
      register,
      logout,
      updateUser,
    }),
    [state.status, state.user, login, register, logout, updateUser],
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
