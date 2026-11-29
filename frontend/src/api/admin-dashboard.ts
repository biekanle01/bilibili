import { apiMutator } from '@/lib/axios'

export interface AdminDashboardStats {
  totalUsers: number
  totalVideos: number
  todayNewUsers: number
  todayNewVideos: number
  totalComments: number
  totalDanmaku: number
}

export interface AdminRecentUser {
  id: string
  username: string
  nickname: string
  avatarUrl: string | null
  createdAt: string
}

export interface AdminRecentVideo {
  id: string
  title: string
  coverUrl: string | null
  processingStatus: string
  uploaderNickname: string | null
  createdAt: string
}

export interface AdminDashboardOverview {
  stats: AdminDashboardStats
  recentUsers: AdminRecentUser[]
  recentVideos: AdminRecentVideo[]
  today: string
}

export interface AdminAccount {
  id: string
  username: string
  nickname: string
  role: string
  createdAt: string
}

/** 管理首页统计与最近动态，仅管理员可访问。 */
export const getAdminDashboard = () =>
  apiMutator<AdminDashboardOverview>({ url: '/admin/dashboard', method: 'GET' })

/** 管理员账号只读列表，仅超级管理员可访问。 */
export const listAdminAdministrators = () =>
  apiMutator<AdminAccount[]>({ url: '/admin/administrators', method: 'GET' })
