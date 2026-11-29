import { describe, expect, it } from 'vitest'
import {
  ADMIN_USER_PAGE_SIZE,
  buildUserQuery,
  operationTypeLabel,
  parseUid,
  parseUnbanReason,
  parseUserPage,
  parseUserSort,
  parseUserStatus,
  userStatusBadgeVariant,
  userStatusLabel,
  validateBanReason,
} from './admin-user-state'

describe('admin-user-state', () => {
  it('解析页码、状态与排序', () => {
    expect(parseUserPage(null)).toBe(1)
    expect(parseUserPage('2')).toBe(2)
    expect(parseUserPage('0')).toBe(1)
    expect(parseUserPage('abc')).toBe(1)
    expect(parseUserStatus('BANNED')).toBe('BANNED')
    expect(parseUserStatus('UNKNOWN')).toBe('')
    expect(parseUserStatus(null)).toBe('')
    expect(parseUserSort('OLDEST')).toBe('OLDEST')
    expect(parseUserSort(null)).toBe('LATEST')
  })

  it('解析 UID 搜索条件', () => {
    expect(parseUid(null)).toBeUndefined()
    expect(parseUid('')).toBeUndefined()
    expect(parseUid('0')).toBeUndefined()
    expect(parseUid('7')).toBe(7)
    expect(parseUid('7.5')).toBeUndefined()
    expect(parseUid('abc')).toBeUndefined()
  })

  it('状态文案与 Badge 变体保持一致', () => {
    expect(userStatusLabel('ACTIVE')).toBe('正常')
    expect(userStatusLabel('BANNED')).toBe('已封禁')
    expect(userStatusLabel(null)).toBe('未知状态')
    expect(userStatusBadgeVariant('BANNED')).toBe('destructive')
    expect(userStatusBadgeVariant('ACTIVE')).toBe('outline')
    expect(operationTypeLabel('BAN')).toBe('封禁')
    expect(operationTypeLabel('UNBAN')).toBe('解封')
    expect(operationTypeLabel('OTHER')).toBe('未知操作')
  })

  it('组装查询参数时省略空筛选', () => {
    expect(buildUserQuery({ page: 1, nickname: '  ', status: '', sort: 'LATEST' })).toEqual({
      page: 1,
      size: ADMIN_USER_PAGE_SIZE,
      sort: 'LATEST',
    })
    expect(
      buildUserQuery({ page: 2, uid: 7, nickname: ' 爱丽丝 ', status: 'BANNED', sort: 'OLDEST' }),
    ).toEqual({
      page: 2,
      size: ADMIN_USER_PAGE_SIZE,
      sort: 'OLDEST',
      uid: 7,
      nickname: '爱丽丝',
      status: 'BANNED',
    })
  })

  it('校验封禁原因', () => {
    expect(validateBanReason('   ')).toEqual({ ok: false, message: '请填写封禁原因' })
    expect(validateBanReason('  违规内容 ')).toEqual({ ok: true, value: '违规内容' })
    expect(validateBanReason('a'.repeat(501)).ok).toBe(false)
  })

  it('解析解封原因', () => {
    expect(parseUnbanReason('  ')).toEqual({ ok: true })
    expect(parseUnbanReason(' 申诉通过 ')).toEqual({ ok: true, value: '申诉通过' })
    expect(parseUnbanReason('a'.repeat(501)).ok).toBe(false)
  })
})
