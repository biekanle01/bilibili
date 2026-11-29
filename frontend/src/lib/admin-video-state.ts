import type {
  AdminVideoReviewStatus,
  AdminVideoSort,
  AdminVideoVisibilityStatus,
  ListAdminVideosParams,
} from '@/api/admin-videos'

export const ADMIN_VIDEO_PAGE_SIZE = 20

export const ADMIN_VIDEO_OPERATION_PAGE_SIZE = 20

export const ADMIN_VIDEO_REVIEW_STATUSES: AdminVideoReviewStatus[] = [
  'PENDING',
  'APPROVED',
  'REJECTED',
]

export const ADMIN_VIDEO_VISIBILITY_STATUSES: AdminVideoVisibilityStatus[] = ['VISIBLE', 'HIDDEN']

export type AdminVideoReviewFilter = AdminVideoReviewStatus | ''

export type AdminVideoVisibilityFilter = AdminVideoVisibilityStatus | ''

const REVIEW_STATUS_LABELS: Record<AdminVideoReviewStatus, string> = {
  PENDING: '待审核',
  APPROVED: '审核通过',
  REJECTED: '审核未通过',
}

const REVIEW_BADGE_VARIANTS: Record<
  AdminVideoReviewStatus,
  'secondary' | 'destructive' | 'outline'
> = {
  PENDING: 'secondary',
  APPROVED: 'outline',
  REJECTED: 'destructive',
}

const VISIBILITY_STATUS_LABELS: Record<AdminVideoVisibilityStatus, string> = {
  VISIBLE: '公开',
  HIDDEN: '已下架',
}

const VISIBILITY_BADGE_VARIANTS: Record<
  AdminVideoVisibilityStatus,
  'secondary' | 'destructive' | 'outline'
> = {
  VISIBLE: 'outline',
  HIDDEN: 'destructive',
}

const PROCESSING_STATUS_LABELS: Record<string, string> = {
  PENDING: '等待处理',
  PROCESSING: '处理中',
  COMPLETED: '处理完成',
  FAILED: '处理失败',
}

const OPERATION_TYPE_LABELS: Record<string, string> = {
  TAKEDOWN: '下架',
  RESTORE: '恢复',
}

export const MAX_VIDEO_TAKEDOWN_REASON_LENGTH = 500

export function reviewStatusLabel(status: string | null | undefined): string {
  return REVIEW_STATUS_LABELS[status as AdminVideoReviewStatus] ?? '未知状态'
}

export function reviewStatusBadgeVariant(
  status: string | null | undefined,
): 'secondary' | 'destructive' | 'outline' {
  return REVIEW_BADGE_VARIANTS[status as AdminVideoReviewStatus] ?? 'outline'
}

export function visibilityStatusLabel(status: string | null | undefined): string {
  return VISIBILITY_STATUS_LABELS[status as AdminVideoVisibilityStatus] ?? '未知状态'
}

export function visibilityStatusBadgeVariant(
  status: string | null | undefined,
): 'secondary' | 'destructive' | 'outline' {
  return VISIBILITY_BADGE_VARIANTS[status as AdminVideoVisibilityStatus] ?? 'outline'
}

export function processingStatusLabel(status: string | null | undefined): string {
  return PROCESSING_STATUS_LABELS[status ?? ''] ?? '未知状态'
}

export function operationTypeLabel(type: string | null | undefined): string {
  return OPERATION_TYPE_LABELS[type ?? ''] ?? '未知操作'
}

export function parseVideoPage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page > 0 ? page : 1
}

export function parseVideoId(value: string | null): number | undefined {
  if (!value) {
    return undefined
  }
  const id = Number(value.trim())
  return Number.isInteger(id) && id > 0 ? id : undefined
}

export function parseReviewStatus(value: string | null): AdminVideoReviewFilter {
  return ADMIN_VIDEO_REVIEW_STATUSES.includes(value as AdminVideoReviewStatus)
    ? (value as AdminVideoReviewStatus)
    : ''
}

export function parseVisibilityStatus(value: string | null): AdminVideoVisibilityFilter {
  return ADMIN_VIDEO_VISIBILITY_STATUSES.includes(value as AdminVideoVisibilityStatus)
    ? (value as AdminVideoVisibilityStatus)
    : ''
}

export function parseVideoSort(value: string | null): AdminVideoSort {
  return value === 'OLDEST' ? 'OLDEST' : 'LATEST'
}

/**
 * 组装列表参数：空筛选不传，避免生成无意义的查询串。
 */
export function buildVideoQuery(input: {
  page: number
  videoId?: number
  userId?: number
  title: string
  reviewStatus: AdminVideoReviewFilter
  visibilityStatus: AdminVideoVisibilityFilter
  sort: AdminVideoSort
}): ListAdminVideosParams {
  const params: ListAdminVideosParams = {
    page: input.page,
    size: ADMIN_VIDEO_PAGE_SIZE,
    sort: input.sort,
  }
  if (input.videoId) {
    params.videoId = input.videoId
  }
  if (input.userId) {
    params.userId = input.userId
  }
  const title = input.title.trim()
  if (title) {
    params.title = title
  }
  if (input.reviewStatus) {
    params.reviewStatus = input.reviewStatus
  }
  if (input.visibilityStatus) {
    params.visibilityStatus = input.visibilityStatus
  }
  return params
}

/**
 * 下架原因校验：必填且不超过 500 字符；通过时返回去空格后的原因。
 */
export function validateTakedownReason(
  reason: string,
): { ok: true; value: string } | { ok: false; message: string } {
  const value = reason.trim()
  if (!value) {
    return { ok: false, message: '请填写下架原因' }
  }
  if (value.length > MAX_VIDEO_TAKEDOWN_REASON_LENGTH) {
    return { ok: false, message: `下架原因不能超过 ${MAX_VIDEO_TAKEDOWN_REASON_LENGTH} 个字符` }
  }
  return { ok: true, value }
}

/**
 * 恢复原因可选，空值与超长分别处理；通过时返回去空格后的原因或 undefined。
 */
export function parseRestoreReason(
  reason: string,
): { ok: true; value?: string } | { ok: false; message: string } {
  const value = reason.trim()
  if (value.length > MAX_VIDEO_TAKEDOWN_REASON_LENGTH) {
    return { ok: false, message: `恢复原因不能超过 ${MAX_VIDEO_TAKEDOWN_REASON_LENGTH} 个字符` }
  }
  return value ? { ok: true, value } : { ok: true }
}
