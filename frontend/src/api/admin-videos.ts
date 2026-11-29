import { apiMutator } from '@/lib/axios'

export type AdminVideoReviewStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

export type AdminVideoVisibilityStatus = 'VISIBLE' | 'HIDDEN'

export type AdminVideoSort = 'LATEST' | 'OLDEST'

export interface ListAdminVideosParams {
  page: number
  size: number
  videoId?: number
  title?: string
  userId?: number
  reviewStatus?: AdminVideoReviewStatus
  visibilityStatus?: AdminVideoVisibilityStatus
  sort?: AdminVideoSort
}

export interface AdminVideoListVO {
  id: string
  coverUrl: string | null
  title: string
  userId: string | null
  uploaderNickname: string | null
  createdAt: string
  reviewStatus: string
  processingStatus: string
  visibilityStatus: string
}

export interface AdminVideoQualityVO {
  label: string
  width: number | null
  height: number | null
  url: string | null
  fileSize: number | null
}

export interface AdminVideoDetailVO {
  id: string
  title: string
  description: string | null
  coverUrl: string | null
  videoUrl: string | null
  durationSec: number | null
  userId: string | null
  uploaderNickname: string | null
  uploaderUsername: string | null
  uploaderAvatarUrl: string | null
  createdAt: string
  categoryId: string | null
  categoryName: string | null
  reviewStatus: string
  processingStatus: string
  processingError: string | null
  visibilityStatus: string
  playCount: number
  likeCount: number
  favoriteCount: number
  qualities: AdminVideoQualityVO[]
}

export interface AdminVideoOperationVO {
  id: string
  videoId: string
  adminUserId: string
  adminNickname: string | null
  operationType: string
  reason: string | null
  createdAt: string
}

export interface AdminVideoPage<T> {
  list: T[]
  page: number
  size: number
  total: number
  hasMore: boolean
}

/**
 * 管理员视频管理接口：页面组件不直接拼接接口地址。
 */
export const listAdminVideos = (params: ListAdminVideosParams) =>
  apiMutator<AdminVideoPage<AdminVideoListVO>>({
    url: '/admin/videos',
    method: 'GET',
    params,
  })

export const getAdminVideo = (id: string) =>
  apiMutator<AdminVideoDetailVO>({
    url: `/admin/videos/${id}`,
    method: 'GET',
  })

export const takedownAdminVideo = (id: string, reason: string) =>
  apiMutator<AdminVideoDetailVO>({
    url: `/admin/videos/${id}/takedown`,
    method: 'POST',
    data: { reason },
  })

export const restoreAdminVideo = (id: string, reason?: string) =>
  apiMutator<AdminVideoDetailVO>({
    url: `/admin/videos/${id}/restore`,
    method: 'POST',
    data: reason ? { reason } : {},
  })

export const listAdminVideoOperations = (id: string, page: number, size: number) =>
  apiMutator<AdminVideoPage<AdminVideoOperationVO>>({
    url: `/admin/videos/${id}/operations`,
    method: 'GET',
    params: { page, size },
  })
