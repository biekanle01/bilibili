import { describe, expect, it } from 'vitest'
import type { UserVO } from '@/api/generated/model'
import {
  REPORT_PAGE_SIZE,
  buildReportQuery,
  buildReviewRequest,
  canReviewReport,
  isAdminUser,
  parseReportPage,
  parseReportStatus,
  reportStatusBadgeVariant,
  reportStatusLabel,
} from './admin-report-state'

const user = (role: string): UserVO => ({
  id: '1',
  username: 'alice',
  nickname: '爱丽丝',
  avatarUrl: null,
  role,
  createdAt: '2026-11-29T10:00:00',
})

describe('admin-report-state', () => {
  it('仅 ADMIN 角色被识别为管理员', () => {
    expect(isAdminUser(user('ADMIN'))).toBe(true)
    expect(isAdminUser(user('USER'))).toBe(false)
    expect(isAdminUser(null)).toBe(false)
  })

  it('解析页码与状态筛选', () => {
    expect(parseReportPage(null)).toBe(1)
    expect(parseReportPage('3')).toBe(3)
    expect(parseReportPage('0')).toBe(1)
    expect(parseReportPage('abc')).toBe(1)
    expect(parseReportStatus('PENDING')).toBe('PENDING')
    expect(parseReportStatus('UNKNOWN')).toBe('')
    expect(parseReportStatus(null)).toBe('')
  })

  it('状态文案与 Badge 变体保持一致', () => {
    expect(reportStatusLabel('PENDING')).toBe('待审核')
    expect(reportStatusLabel('APPROVED')).toBe('举报成立')
    expect(reportStatusLabel('REJECTED')).toBe('已驳回')
    expect(reportStatusLabel(undefined)).toBe('未知状态')
    expect(reportStatusBadgeVariant('PENDING')).toBe('secondary')
    expect(reportStatusBadgeVariant('APPROVED')).toBe('destructive')
    expect(reportStatusBadgeVariant(undefined)).toBe('outline')
  })

  it('只有待审核记录可以审核', () => {
    expect(canReviewReport('PENDING')).toBe(true)
    expect(canReviewReport('APPROVED')).toBe(false)
    expect(canReviewReport('REJECTED')).toBe(false)
    expect(canReviewReport(undefined)).toBe(false)
  })

  it('组装查询参数时忽略空筛选项', () => {
    expect(buildReportQuery({ page: 2, status: '', keyword: '  ' })).toEqual({
      page: 2,
      size: REPORT_PAGE_SIZE,
    })
    expect(buildReportQuery({ page: 1, status: 'PENDING', keyword: ' 违规 ' })).toEqual({
      page: 1,
      size: REPORT_PAGE_SIZE,
      status: 'PENDING',
      keyword: '违规',
    })
  })

  it('审核请求不包含审核人，只提交结果与去空白备注', () => {
    expect(buildReviewRequest('APPROVED', '  确认违规  ')).toEqual({
      result: 'APPROVED',
      note: '确认违规',
    })
    expect(buildReviewRequest('REJECTED', '   ')).toEqual({ result: 'REJECTED' })
  })
})
