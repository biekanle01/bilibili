import { apiMutator } from '@/lib/axios'

export type AdminUserStatus = 'ACTIVE' | 'BANNED'

export type AdminUserSort = 'LATEST' | 'OLDEST'

export interface ListAdminUsersParams {
  page: number
  size: number
  uid?: number
  nickname?: string
  status?: AdminUserStatus
  sort?: AdminUserSort
}

export interface AdminUserListVO {
  id: string
  username: string
  nickname: string
  avatarUrl: string | null
  role: string
  status: string
  createdAt: string
  videoCount: number
}

export interface AdminUserVideoVO {
  id: string
  title: string
  coverUrl: string | null
  playCount: number
  processingStatus: string
  createdAt: string
}

export interface AdminUserDetailVO {
  id: string
  username: string
  nickname: string
  avatarUrl: string | null
  bio: string | null
  role: string
  status: string
  createdAt: string
  videoCount: number
  commentCount: number
  followerCount: number
  followingCount: number
  banReason: string | null
  bannedAt: string | null
  bannedBy: string | null
  bannedByNickname: string | null
  recentVideos: AdminUserVideoVO[]
}

export interface AdminUserOperationVO {
  id: string
  adminUserId: string
  adminNickname: string | null
  targetUserId: string
  operationType: string
  reason: string | null
  createdAt: string
}

export interface AdminUserPage<T> {
  list: T[]
  page: number
  size: number
  total: number
  hasMore: boolean
}

/**
 * 管理员用户管理接口。
 * 独立模块便于后续由 Orval 生成代码替换，页面组件不直接拼接接口地址。
 */
export const listAdminUsers = (params: ListAdminUsersParams) =>
  apiMutator<AdminUserPage<AdminUserListVO>>({
    url: '/admin/users',
    method: 'GET',
    params,
  })

export const getAdminUser = (id: string) =>
  apiMutator<AdminUserDetailVO>({
    url: `/admin/users/${id}`,
    method: 'GET',
  })

export const banAdminUser = (id: string, reason: string) =>
  apiMutator<AdminUserDetailVO>({
    url: `/admin/users/${id}/ban`,
    method: 'POST',
    data: { reason },
  })

export const unbanAdminUser = (id: string, reason?: string) =>
  apiMutator<AdminUserDetailVO>({
    url: `/admin/users/${id}/unban`,
    method: 'POST',
    data: reason ? { reason } : {},
  })

export const listAdminUserOperations = (id: string, page: number, size: number) =>
  apiMutator<AdminUserPage<AdminUserOperationVO>>({
    url: `/admin/users/${id}/operations`,
    method: 'GET',
    params: { page, size },
  })
