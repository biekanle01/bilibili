import { describe, expect, it } from 'vitest'
import {
  COMMENT_PAGE_SIZE,
  buildCommentQuery,
  canDeleteComment,
  commentStatusBadgeVariant,
  commentStatusLabel,
  isValidDeleteReason,
  operationActionLabel,
  parseCommentPage,
  parseCommentSort,
  parseCommentStatus,
  parsePositiveId,
} from './admin-comment-state'

describe('admin-comment-state', () => {
  it('解析页码、状态与排序', () => {
    expect(parseCommentPage(null)).toBe(1)
    expect(parseCommentPage('3')).toBe(3)
    expect(parseCommentPage('0')).toBe(1)
    expect(parseCommentPage('abc')).toBe(1)
    expect(parseCommentStatus('ACTIVE')).toBe('ACTIVE')
    expect(parseCommentStatus('DELETED')).toBe('DELETED')
    expect(parseCommentStatus('UNKNOWN')).toBe('')
    expect(parseCommentStatus(null)).toBe('')
    expect(parseCommentSort('asc')).toBe('asc')
    expect(parseCommentSort('bad')).toBe('desc')
    expect(parseCommentSort(null)).toBe('desc')
  })

  it('精确 ID 仅接受正整数', () => {
    expect(parsePositiveId('12')).toBe('12')
    expect(parsePositiveId(' 12 ')).toBe('12')
    expect(parsePositiveId('0')).toBe('')
    expect(parsePositiveId('-1')).toBe('')
    expect(parsePositiveId('1.5')).toBe('')
    expect(parsePositiveId(null)).toBe('')
  })

  it('状态与操作文案保持一致', () => {
    expect(commentStatusLabel('ACTIVE')).toBe('正常')
    expect(commentStatusLabel('DELETED')).toBe('已删除')
    expect(commentStatusLabel(undefined)).toBe('未知状态')
    expect(commentStatusBadgeVariant('DELETED')).toBe('destructive')
    expect(commentStatusBadgeVariant('ACTIVE')).toBe('secondary')
    expect(operationActionLabel('DELETE')).toBe('删除评论')
    expect(operationActionLabel('OTHER')).toBe('OTHER')
  })

  it('仅未删除评论可删除，删除原因必须非空且不超长', () => {
    expect(canDeleteComment(false)).toBe(true)
    expect(canDeleteComment(true)).toBe(false)
    expect(isValidDeleteReason(' 违规内容 ')).toBe(true)
    expect(isValidDeleteReason('   ')).toBe(false)
    expect(isValidDeleteReason('a'.repeat(501))).toBe(false)
  })

  it('组装查询参数时忽略空筛选', () => {
    const params = buildCommentQuery({
      page: 2,
      status: 'DELETED',
      sort: 'asc',
      commentId: '5',
      keyword: '  违规 ',
      userId: '',
      videoId: '9',
    })
    expect(params).toEqual({
      page: 2,
      size: COMMENT_PAGE_SIZE,
      status: 'DELETED',
      sort: 'asc',
      commentId: 5,
      videoId: 9,
      keyword: '违规',
    })

    expect(
      buildCommentQuery({
        page: 1,
        status: '',
        sort: 'desc',
        commentId: '',
        keyword: '  ',
        userId: '',
        videoId: '',
      }),
    ).toEqual({ page: 1, size: COMMENT_PAGE_SIZE, sort: 'desc' })
  })
})
