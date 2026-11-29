import type {
  AdminUserSort,
  AdminUserStatus,
  ListAdminUsersParams,
} from '@/api/admin-users'

export const ADMIN_USER_PAGE_SIZE = 20

export const ADMIN_USER_OPERATION_PAGE_SIZE = 20

export const ADMIN_USER_STATUSES: AdminUserStatus[] = ['ACTIVE', 'BANNED']

export type AdminUserStatusFilter = AdminUserStatus | ''

const STATUS_LABELS: Record<AdminUserStatus, string> = {
  ACTIVE: '正常',
  BANNED: '已封禁',
}

const STATUS_BADGE_VARIANTS: Record<AdminUserStatus, 'secondary' | 'destructive' | 'outline'> = {
  ACTIVE: 'outline',
  BANNED: 'destructive',
}

const OPERATION_TYPE_LABELS: Record<string, string> = {
  BAN: '封禁',
  UNBAN: '解封',
}

export const MAX_BAN_REASON_LENGTH = 500

export function userStatusLabel(status: string | null | undefined): string {
  return STATUS_LABELS[status as AdminUserStatus] ?? '未知状态'
}

export function userStatusBadgeVariant(
  status: string | null | undefined,
): 'secondary' | 'destructive' | 'outline' {
  return STATUS_BADGE_VARIANTS[status as AdminUserStatus] ?? 'outline'
}

export function operationTypeLabel(type: string | null | undefined): string {
  return OPERATION_TYPE_LABELS[type ?? ''] ?? '未知操作'
}

export function parseUserPage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page > 0 ? page : 1
}

export function parseUserStatus(value: string | null): AdminUserStatusFilter {
  return ADMIN_USER_STATUSES.includes(value as AdminUserStatus)
    ? (value as AdminUserStatus)
    : ''
}

export function parseUserSort(value: string | null): AdminUserSort {
  return value === 'OLDEST' ? 'OLDEST' : 'LATEST'
}

/**
 * UID 搜索框解析：非正整数视为未填写，避免把非法输入发给后端。
 */
export function parseUid(value: string | null): number | undefined {
  if (!value) {
    return undefined
  }
  const uid = Number(value.trim())
  return Number.isInteger(uid) && uid > 0 ? uid : undefined
}

/**
 * 组装列表参数：空筛选不传，避免生成无意义的查询串。
 */
export function buildUserQuery(input: {
  page: number
  uid?: number
  nickname: string
  status: AdminUserStatusFilter
  sort: AdminUserSort
}): ListAdminUsersParams {
  const params: ListAdminUsersParams = {
    page: input.page,
    size: ADMIN_USER_PAGE_SIZE,
    sort: input.sort,
  }
  if (input.uid) {
    params.uid = input.uid
  }
  const nickname = input.nickname.trim()
  if (nickname) {
    params.nickname = nickname
  }
  if (input.status) {
    params.status = input.status
  }
  return params
}

/**
 * 封禁原因校验：必填且不超过 500 字符；通过时返回去空格后的原因。
 */
export function validateBanReason(reason: string): { ok: true; value: string } | { ok: false; message: string } {
  const value = reason.trim()
  if (!value) {
    return { ok: false, message: '请填写封禁原因' }
  }
  if (value.length > MAX_BAN_REASON_LENGTH) {
    return { ok: false, message: `封禁原因不能超过 ${MAX_BAN_REASON_LENGTH} 个字符` }
  }
  return { ok: true, value }
}

/**
 * 解封原因可选，空值与超长分别处理；通过时返回去空格后的原因或 undefined。
 */
export function parseUnbanReason(
  reason: string,
): { ok: true; value?: string } | { ok: false; message: string } {
  const value = reason.trim()
  if (value.length > MAX_BAN_REASON_LENGTH) {
    return { ok: false, message: `解封原因不能超过 ${MAX_BAN_REASON_LENGTH} 个字符` }
  }
  return value ? { ok: true, value } : { ok: true }
}
