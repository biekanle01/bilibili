import type {
  ListAdminDanmakuReportsParams,
  ReviewDanmakuReportRequest,
  UserVO,
} from '@/api/generated/model'

export const REPORT_PAGE_SIZE = 20

export const REPORT_STATUSES = ['PENDING', 'APPROVED', 'REJECTED'] as const

export type ReportStatus = (typeof REPORT_STATUSES)[number]

export type ReportStatusFilter = ReportStatus | ''

const STATUS_LABELS: Record<ReportStatus, string> = {
  PENDING: '待审核',
  APPROVED: '举报成立',
  REJECTED: '已驳回',
}

const STATUS_BADGE_VARIANTS: Record<ReportStatus, 'secondary' | 'destructive' | 'outline'> = {
  PENDING: 'secondary',
  APPROVED: 'destructive',
  REJECTED: 'outline',
}

/** 管理员身份只认服务端返回的角色字段，前端校验仅用于隐藏入口。 */
export function isAdminUser(user: UserVO | null | undefined): boolean {
  return user?.role === 'ADMIN'
}

export function parseReportPage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page > 0 ? page : 1
}

export function parseReportStatus(value: string | null): ReportStatusFilter {
  return REPORT_STATUSES.includes(value as ReportStatus) ? (value as ReportStatus) : ''
}

export function reportStatusLabel(status: string | null | undefined): string {
  return STATUS_LABELS[status as ReportStatus] ?? '未知状态'
}

export function reportStatusBadgeVariant(
  status: string | null | undefined,
): 'secondary' | 'destructive' | 'outline' {
  return STATUS_BADGE_VARIANTS[status as ReportStatus] ?? 'outline'
}

export function canReviewReport(status: string | null | undefined): boolean {
  return status === 'PENDING'
}

/**
 * 组装列表参数：空筛选不传，避免生成无意义的查询串。
 */
export function buildReportQuery(input: {
  page: number
  status: ReportStatusFilter
  keyword: string
}): ListAdminDanmakuReportsParams {
  const params: ListAdminDanmakuReportsParams = {
    page: input.page,
    size: REPORT_PAGE_SIZE,
  }
  if (input.status) {
    params.status = input.status
  }
  const keyword = input.keyword.trim()
  if (keyword) {
    params.keyword = keyword
  }
  return params
}

export type ReviewResult = Extract<ReportStatus, 'APPROVED' | 'REJECTED'>

/**
 * 审核请求只包含结果与备注，审核人由后端从 JWT 获取。
 */
export function buildReviewRequest(
  result: ReviewResult,
  note: string,
): ReviewDanmakuReportRequest {
  const trimmed = note.trim()
  return trimmed ? { result, note: trimmed } : { result }
}
