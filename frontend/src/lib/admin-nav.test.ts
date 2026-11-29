import { describe, expect, it } from 'vitest'
import { ADMIN_MENU, resolveAdminPage, visibleAdminMenu } from './admin-nav'

describe('admin-nav', () => {
  it('管理员管理仅对超级管理员显示', () => {
    const adminPaths = visibleAdminMenu('ADMIN').map((item) => item.to)
    const superAdminPaths = visibleAdminMenu('SUPER_ADMIN').map((item) => item.to)

    expect(adminPaths).not.toContain('/admin/administrators')
    expect(superAdminPaths).toContain('/admin/administrators')
    expect(visibleAdminMenu('USER')).toHaveLength(ADMIN_MENU.length - 1)
  })

  it('按路径解析页面标题', () => {
    expect(resolveAdminPage('/admin').label).toBe('管理首页')
    expect(resolveAdminPage('/admin/comments').label).toBe('评论管理')
    expect(resolveAdminPage('/admin/comments/5').label).toBe('评论管理')
    expect(resolveAdminPage('/admin/danmaku-reports').label).toBe('弹幕管理')
    expect(resolveAdminPage('/admin/danmaku-reports/5').label).toBe('弹幕管理')
    expect(resolveAdminPage('/admin/administrators').label).toBe('管理员管理')
    expect(resolveAdminPage('/admin/unknown').label).toBe('管理首页')
  })

  it('菜单包含本阶段要求的入口', () => {
    const labels = ADMIN_MENU.map((item) => item.label)
    expect(labels).toEqual([
      '管理首页',
      '用户管理',
      '视频管理',
      '评论管理',
      '弹幕管理',
      '管理员管理',
    ])
  })
})
