import type { AuthTokenVO } from '@/api/generated/model'
import { apiMutator } from './axios'

/**
 * 会话、密码与头像历史的补充接口。后端已实现，Orval 未包含这些新接口时由此处手写调用。
 */
export interface SessionVO {
  sessionId: string
  deviceName: string | null
  os: string | null
  browser: string | null
  ipAddress: string | null
  loginAt: string
  lastActiveAt: string
  current: boolean
  status: string
}

export interface AvatarHistoryVO {
  id: string
  avatarUrl: string
  imageFormat: string
  fileSize: number
  width: number | null
  height: number | null
  reviewStatus: 'PENDING' | 'APPROVED' | 'REJECTED'
  reviewNote: string | null
  current: boolean
  createdAt: string
}

export interface PasswordResetRequestResult {
  deliveryAvailable: boolean
}

export const logoutRequest = (): Promise<void> =>
  apiMutator<void>({ url: '/auth/logout', method: 'POST' })

export const listSessions = (): Promise<SessionVO[]> =>
  apiMutator<SessionVO[]>({ url: '/users/me/sessions', method: 'GET' })

export const revokeSession = (sessionId: string): Promise<void> =>
  apiMutator<void>({ url: `/users/me/sessions/${encodeURIComponent(sessionId)}`, method: 'DELETE' })

export const revokeOtherSessions = (): Promise<number> =>
  apiMutator<number>({ url: '/users/me/sessions/others', method: 'DELETE' })

export const revokeAllSessions = (): Promise<void> =>
  apiMutator<void>({ url: '/users/me/sessions/all', method: 'DELETE' })

export const revokeCurrentSession = (): Promise<void> =>
  apiMutator<void>({ url: '/users/me/sessions/current', method: 'DELETE' })

export const changePassword = (payload: {
  currentPassword: string
  newPassword: string
}): Promise<AuthTokenVO> =>
  apiMutator<AuthTokenVO>({ url: '/users/me/password', method: 'POST', data: payload })

export const listAvatarHistory = (): Promise<AvatarHistoryVO[]> =>
  apiMutator<AvatarHistoryVO[]>({ url: '/users/me/avatar-history', method: 'GET' })

export const restoreAvatar = (historyId: string, version: number): Promise<AvatarHistoryVO> =>
  apiMutator<AvatarHistoryVO>({
    url: `/users/me/avatar-history/${encodeURIComponent(historyId)}/restore`,
    method: 'POST',
    data: { version },
  })

export const deleteAvatarHistory = (historyId: string): Promise<void> =>
  apiMutator<void>({
    url: `/users/me/avatar-history/${encodeURIComponent(historyId)}`,
    method: 'DELETE',
  })

export const requestPasswordReset = (username: string): Promise<PasswordResetRequestResult> =>
  apiMutator<PasswordResetRequestResult>({
    url: '/auth/password-reset/request',
    method: 'POST',
    data: { username },
  })

export const confirmPasswordReset = (token: string, newPassword: string): Promise<void> =>
  apiMutator<void>({
    url: '/auth/password-reset/confirm',
    method: 'POST',
    data: { token, newPassword },
  })
