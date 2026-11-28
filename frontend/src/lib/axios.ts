import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import { isProtectedAuthUrl } from './auth-state'
import { clearToken, getToken } from './auth-token'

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

/**
 * 全站唯一 Axios 实例：统一 Base URL、超时与响应解包。
 */
export const axiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '/api',
  timeout: 10_000,
  headers: {
    'Content-Type': 'application/json',
  },
})

/**
 * 仅当 401 来自受保护接口且本地存在 Token 时才清理登录态。
 * 登录 / 注册与公开视频接口的 401 不得触发登出。
 */
function clearAuthIfUnauthorized(
  status: number | undefined,
  url: string | undefined,
  method: string | undefined,
): void {
  if (status !== 401 || !getToken() || !isProtectedAuthUrl(url, method)) {
    return
  }
  clearToken()
}

axiosInstance.interceptors.request.use((config) => {
  const url = config.url ?? ''
  if (!url.startsWith('/auth/')) {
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
  (error: AxiosError<ApiPayload<unknown>>) => {
    clearAuthIfUnauthorized(error.response?.status, error.config?.url, error.config?.method)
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
