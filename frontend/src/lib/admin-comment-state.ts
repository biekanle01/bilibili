import type { AdminCommentQuery } from '@/api/admin-comments'

export const COMMENT_PAGE_SIZE = 20

export const COMMENT_STATUSES = ['ACTIVE', 'DELETED'] as const

export const COMMENT_SORTS = ['desc', 'asc'] as const

export type CommentStatus = (typeof COMMENT_STATUSES)[number]

export type CommentStatusFilter = CommentStatus | ''

export type CommentSort = (typeof COMMENT_SORTS)[number]

const STATUS_LABELS: Record<CommentStatus, string> = {
  ACTIVE: '正常',
  DELETED: '已删除',
}

const STATUS_BADGE_VARIANTS: Record<CommentStatus, 'secondary' | 'destructive'> = {
  ACTIVE: 'secondary',
  DELETED: 'destructive',
}

const ACTION_LABELS: Record<string, string> = {
  DELETE: '删除评论',
}

export function parseCommentPage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page > 0 ? page : 1
}

export function parseCommentStatus(value: string | null): CommentStatusFilter {
  return COMMENT_STATUSES.includes(value as CommentStatus) ? (value as CommentStatus) : ''
}

export function parseCommentSort(value: string | null): CommentSort {
  return COMMENT_SORTS.includes(value as CommentSort) ? (value as CommentSort) : 'desc'
}

/** 精确 ID 搜索只接受正整数，非法输入不进入请求参数。 */
export function parsePositiveId(value: string | null): string {
  if (!value) {
    return ''
  }
  const trimmed = value.trim()
  if (!/^[1-9]\d*$/.test(trimmed)) {
    return ''
  }
  return trimmed
}

export function commentStatusLabel(status: string | null | undefined): string {
  return STATUS_LABELS[status as CommentStatus] ?? '未知状态'
}

export function commentStatusBadgeVariant(
  status: string | null | undefined,
): 'secondary' | 'destructive' {
  return STATUS_BADGE_VARIANTS[status as CommentStatus] ?? 'secondary'
}

export function operationActionLabel(action: string | null | undefined): string {
  return ACTION_LABELS[action ?? ''] ?? action ?? '未知操作'
}

export function canDeleteComment(deleted: boolean): boolean {
  return !deleted
}

/** 删除原因去除首尾空白后必须非空。 */
export function isValidDeleteReason(reason: string): boolean {
  const trimmed = reason.trim()
  return trimmed.length > 0 && trimmed.length <= 500
}

/**
 * 组装评论列表参数：空筛选不传，避免生成无意义的查询串。
 */
export function buildCommentQuery(input: {
  page: number
  status: CommentStatusFilter
  sort: CommentSort
  commentId: string
  keyword: string
  userId: string
  videoId: string
}): AdminCommentQuery {
  const params: AdminCommentQuery = {
    page: input.page,
    size: COMMENT_PAGE_SIZE,
    sort: input.sort,
  }
  if (input.status) {
    params.status = input.status
  }
  if (input.commentId) {
    params.commentId = Number(input.commentId)
  }
  if (input.userId) {
    params.userId = Number(input.userId)
  }
  if (input.videoId) {
    params.videoId = Number(input.videoId)
  }
  const keyword = input.keyword.trim()
  if (keyword) {
    params.keyword = keyword
  }
  return params
}
