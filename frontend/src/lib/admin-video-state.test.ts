import { describe, expect, it } from 'vitest'
import {
  ADMIN_VIDEO_PAGE_SIZE,
  buildVideoQuery,
  operationTypeLabel,
  parseRestoreReason,
  parseReviewStatus,
  parseVideoId,
  parseVideoPage,
  parseVideoSort,
  parseVisibilityStatus,
  processingStatusLabel,
  reviewStatusBadgeVariant,
  reviewStatusLabel,
  validateTakedownReason,
  visibilityStatusBadgeVariant,
  visibilityStatusLabel,
} from './admin-video-state'

describe('admin-video-state', () => {
  it('解析页码与视频 ID', () => {
    expect(parseVideoPage(null)).toBe(1)
    expect(parseVideoPage('3')).toBe(3)
    expect(parseVideoPage('0')).toBe(1)
    expect(parseVideoId('100')).toBe(100)
    expect(parseVideoId('0')).toBeUndefined()
    expect(parseVideoId('abc')).toBeUndefined()
    expect(parseVideoId(null)).toBeUndefined()
  })

  it('解析状态筛选与排序，非法值回退默认', () => {
    expect(parseReviewStatus('APPROVED')).toBe('APPROVED')
    expect(parseReviewStatus('UNKNOWN')).toBe('')
    expect(parseVisibilityStatus('HIDDEN')).toBe('HIDDEN')
    expect(parseVisibilityStatus('DELETED')).toBe('')
    expect(parseVideoSort('OLDEST')).toBe('OLDEST')
    expect(parseVideoSort(null)).toBe('LATEST')
  })

  it('状态文案与 Badge 变体保持一致', () => {
    expect(reviewStatusLabel('APPROVED')).toBe('审核通过')
    expect(reviewStatusLabel('REJECTED')).toBe('审核未通过')
    expect(reviewStatusBadgeVariant('REJECTED')).toBe('destructive')
    expect(visibilityStatusLabel('HIDDEN')).toBe('已下架')
    expect(visibilityStatusBadgeVariant('HIDDEN')).toBe('destructive')
    expect(processingStatusLabel('FAILED')).toBe('处理失败')
    expect(operationTypeLabel('TAKEDOWN')).toBe('下架')
    expect(operationTypeLabel(undefined)).toBe('未知操作')
  })

  it('组装查询参数时忽略空筛选并转交服务端分页', () => {
    expect(
      buildVideoQuery({
        page: 1,
        title: '  ',
        reviewStatus: '',
        visibilityStatus: '',
        sort: 'LATEST',
      }),
    ).toEqual({ page: 1, size: ADMIN_VIDEO_PAGE_SIZE, sort: 'LATEST' })

    expect(
      buildVideoQuery({
        page: 2,
        videoId: 100,
        userId: 9,
        title: ' 测试 ',
        reviewStatus: 'APPROVED',
        visibilityStatus: 'HIDDEN',
        sort: 'OLDEST',
      }),
    ).toEqual({
      page: 2,
      size: ADMIN_VIDEO_PAGE_SIZE,
      sort: 'OLDEST',
      videoId: 100,
      userId: 9,
      title: '测试',
      reviewStatus: 'APPROVED',
      visibilityStatus: 'HIDDEN',
    })
  })

  it('下架原因必填，恢复原因可选', () => {
    expect(validateTakedownReason('   ').ok).toBe(false)
    expect(validateTakedownReason(' 违规 ')).toEqual({ ok: true, value: '违规' })
    expect(parseRestoreReason('  ')).toEqual({ ok: true })
    expect(parseRestoreReason(' 申诉通过 ')).toEqual({ ok: true, value: '申诉通过' })
  })
})
