import axios, {
  AxiosError,
  type AxiosRequestConfig,
  type InternalAxiosRequestConfig,
} from 'axios'
import type { AuthTokenVO } from '@/api/generated/model'
import { clearToken, getToken, setToken } from './auth-token'

export interface ApiPayload<T> {
  code: number
  message: string
  data: T
}

/**
 * 统一业务异常：code 为后端业务码，status 为 HTTP 状态码。
 */
export class ApiError extends Error {
  readonly code: number
  readonly status?: number

  constructor(code: number, message: string, status?: number) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
  }
}

const baseURL = import.meta.env.VITE_API_BASE_URL ?? '/api'

/**
 * 全站唯一 Axios 实例：统一 Base URL、超时与响应解包。
 * withCredentials 用于携带 HttpOnly Refresh Cookie。
 */
export const axiosInstance = axios.create({
  baseURL,
  timeout: 10_000,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
})

/**
 * 独立实例执行刷新，避免刷新请求本身再次进入 401 刷新流程。
 */
const refreshClient = axios.create({
  baseURL,
  timeout: 10_000,
  withCredentials: true,
})

interface RetriableConfig extends InternalAxiosRequestConfig {
  _retry?: boolean
}

let refreshPromise: Promise<AuthTokenVO> | null = null

/**
 * 单次刷新协调：并发 401 共享同一个刷新请求与新的 Access Token。
 */
export function refreshSession(): Promise<AuthTokenVO> {
  if (!refreshPromise) {
    refreshPromise = refreshClient
      .post('/auth/refresh')
      .then((response) => {
        const payload = response.data as ApiPayload<AuthTokenVO> | null
        if (!payload || typeof payload.code !== 'number' || payload.code !== 0 || !payload.data) {
          throw new ApiError(
            payload && typeof payload.code === 'number' ? payload.code : -1,
            payload?.message || '登录状态已失效',
            response.status,
          )
        }
        setToken(payload.data.token)
        return payload.data
      })
      .finally(() => {
        refreshPromise = null
      })
  }
  return refreshPromise
}

/** 登录、注册、刷新与找回密码请求不携带旧 Access Token。 */
function shouldAttachToken(url: string): boolean {
  return !(
    url.startsWith('/auth/login') ||
    url.startsWith('/auth/register') ||
    url.startsWith('/auth/refresh') ||
    url.startsWith('/auth/password-reset')
  )
}

/** 非认证接口的 401 才尝试刷新，避免登录失败触发刷新循环。 */
function shouldAttemptRefresh(url: string): boolean {
  return !url.startsWith('/auth/')
}

axiosInstance.interceptors.request.use((config) => {
  const url = config.url ?? ''
  if (shouldAttachToken(url)) {
    const token = getToken()
    if (token) {
      config.headers.set('Authorization', `Bearer ${token}`)
    }
  }
  return config
})

axiosInstance.interceptors.response.use(
  (response) => {
    const payload = response.data as ApiPayload<unknown> | null
    if (payload && typeof payload === 'object' && typeof payload.code === 'number') {
      if (payload.code === 0) {
        return payload.data as never
      }
      return Promise.reject(new ApiError(payload.code, payload.message || '请求失败', response.status))
    }
    return response.data as never
  },
  async (error: AxiosError<ApiPayload<unknown>>) => {
    const config = error.config as RetriableConfig | undefined
    const status = error.response?.status
    const url = config?.url ?? ''

    if (status === 401 && config && !config._retry && shouldAttemptRefresh(url)) {
      config._retry = true
      try {
        const refreshed = await refreshSession()
        config.headers.set('Authorization', `Bearer ${refreshed.token}`)
        return await axiosInstance.request(config)
      } catch {
        // 会话已撤销或 Refresh Token 失效：统一清理登录状态
        clearToken()
      }
    }

    const payload = error.response?.data
    if (payload && typeof payload === 'object' && typeof payload.code === 'number') {
      return Promise.reject(
        new ApiError(payload.code, payload.message || '请求失败', error.response?.status),
      )
    }
    if (error.code === 'ECONNABORTED') {
      return Promise.reject(new ApiError(-1, '请求超时，请稍后重试', error.response?.status))
    }
    return Promise.reject(new ApiError(-1, '网络异常，请检查网络连接', error.response?.status))
  },
)

/**
 * Orval 生成的请求函数统一通过该 mutator 发请求。
 * 响应拦截器已解包 data，这里直接返回业务数据。
 */
export const apiMutator = <T>(config: AxiosRequestConfig, options?: AxiosRequestConfig): Promise<T> =>
  axiosInstance.request({ ...config, ...options }) as unknown as Promise<T>
