import {
  Flag,
  LayoutDashboard,
  MessageSquare,
  ShieldCheck,
  Users,
  Video,
  type LucideIcon,
} from 'lucide-react'
import { isSuperAdminRole } from './admin-role'

export interface AdminMenuItem {
  to: string
  label: string
  description: string
  icon: LucideIcon
  /** 尚未开放的管理模块以占位页面呈现，不伪造业务能力。 */
  planned?: boolean
  /** 仅超级管理员可见，后端仍会独立校验。 */
  superAdminOnly?: boolean
}

export const ADMIN_MENU: AdminMenuItem[] = [
  {
    to: '/admin',
    label: '管理首页',
    description: '全站核心数据概览与最近动态',
    icon: LayoutDashboard,
  },
  {
    to: '/admin/users',
    label: '用户管理',
    description: '用户检索、详情、封禁与解封',
    icon: Users,
    planned: true,
  },
  {
    to: '/admin/videos',
    label: '视频管理',
    description: '视频检索、审核、下架与恢复',
    icon: Video,
    planned: true,
  },
  {
    to: '/admin/interactions',
    label: '评论与弹幕管理',
    description: '内容检索与违规内容处理',
    icon: MessageSquare,
    planned: true,
  },
  {
    to: '/admin/danmaku-reports',
    label: '举报管理',
    description: '弹幕举报受理、审核与处理记录',
    icon: Flag,
  },
  {
    to: '/admin/administrators',
    label: '管理员管理',
    description: '管理员账号与权限分配',
    icon: ShieldCheck,
    superAdminOnly: true,
  },
]

/** 按当前角色筛选可见菜单；后端权限校验不受此影响。 */
export function visibleAdminMenu(role: string | null | undefined): AdminMenuItem[] {
  return ADMIN_MENU.filter((item) => !item.superAdminOnly || isSuperAdminRole(role))
}

function matches(pathname: string, to: string): boolean {
  return pathname === to || pathname.startsWith(`${to}/`)
}

/** 根据当前路径解析页面标题与描述，供侧边栏高亮和面包屑复用。 */
export function resolveAdminPage(pathname: string): AdminMenuItem {
  const home = ADMIN_MENU.find((item) => item.to === '/admin')!
  const exact = ADMIN_MENU.find((item) => pathname === item.to)
  if (exact) {
    return exact
  }
  // 取最长前缀，避免 /admin 抢先匹配所有子路径
  const nested = ADMIN_MENU.filter((item) => item.to !== '/admin' && matches(pathname, item.to)).sort(
    (left, right) => right.to.length - left.to.length,
  )
  return nested[0] ?? home
}
