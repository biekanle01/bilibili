import type { UserVO } from '@/api/generated/model'

export const ADMIN_ROLES = ['ADMIN', 'SUPER_ADMIN'] as const

export const SUPER_ADMIN_ROLE = 'SUPER_ADMIN'

const ROLE_LABELS: Record<string, string> = {
  USER: '普通用户',
  ADMIN: '管理员',
  SUPER_ADMIN: '超级管理员',
}

/** 角色只认服务端返回字段，前端判断仅用于隐藏入口，最终权限以后端为准。 */
export function isAdminRole(role: string | null | undefined): boolean {
  return ADMIN_ROLES.includes(role as (typeof ADMIN_ROLES)[number])
}

export function isSuperAdminRole(role: string | null | undefined): boolean {
  return role === SUPER_ADMIN_ROLE
}

export function isAdminUser(user: UserVO | null | undefined): boolean {
  return isAdminRole(user?.role)
}

export function isSuperAdminUser(user: UserVO | null | undefined): boolean {
  return isSuperAdminRole(user?.role)
}

export function adminRoleLabel(role: string | null | undefined): string {
  return ROLE_LABELS[role ?? ''] ?? '未知角色'
}
