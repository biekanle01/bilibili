import { describe, expect, it } from 'vitest'
import type { UserVO } from '@/api/generated/model'
import {
  adminRoleLabel,
  isAdminRole,
  isAdminUser,
  isSuperAdminRole,
  isSuperAdminUser,
} from './admin-role'

const user = (role: string): UserVO => ({
  id: '1',
  username: 'alice',
  nickname: '爱丽丝',
  avatarUrl: null,
  role,
  createdAt: '2026-11-29T10:00:00',
})

describe('admin-role', () => {
  it('ADMIN 与 SUPER_ADMIN 都视为管理员', () => {
    expect(isAdminRole('ADMIN')).toBe(true)
    expect(isAdminRole('SUPER_ADMIN')).toBe(true)
    expect(isAdminRole('USER')).toBe(false)
    expect(isAdminRole(undefined)).toBe(false)
    expect(isAdminUser(user('SUPER_ADMIN'))).toBe(true)
    expect(isAdminUser(null)).toBe(false)
  })

  it('只有 SUPER_ADMIN 视为超级管理员', () => {
    expect(isSuperAdminRole('SUPER_ADMIN')).toBe(true)
    expect(isSuperAdminRole('ADMIN')).toBe(false)
    expect(isSuperAdminRole('USER')).toBe(false)
    expect(isSuperAdminUser(user('SUPER_ADMIN'))).toBe(true)
    expect(isSuperAdminUser(user('ADMIN'))).toBe(false)
  })

  it('角色文案', () => {
    expect(adminRoleLabel('SUPER_ADMIN')).toBe('超级管理员')
    expect(adminRoleLabel('ADMIN')).toBe('管理员')
    expect(adminRoleLabel('USER')).toBe('普通用户')
    expect(adminRoleLabel('OTHER')).toBe('未知角色')
  })
})
