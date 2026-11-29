import { describe, expect, it } from 'vitest'
import { ApiError } from './axios'
import {
  canReportDanmaku,
  resolveDanmakuReportError,
  validateDanmakuReport,
} from './danmaku-report'

describe('validateDanmakuReport', () => {
  it('要求必须选择举报原因', () => {
    expect(validateDanmakuReport('', '')).toEqual({ valid: false, error: '请选择举报原因' })
    expect(validateDanmakuReport('   ', '补充')).toEqual({
      valid: false,
      error: '请选择举报原因',
    })
  })

  it('仅选择原因时不提交空补充说明', () => {
    expect(validateDanmakuReport('人身攻击', '   ')).toEqual({
      valid: true,
      payload: { reason: '人身攻击' },
    })
  })

  it('提交 trim 后的原因与补充说明', () => {
    expect(validateDanmakuReport(' 广告 spam ', ' 重复刷屏 ')).toEqual({
      valid: true,
      payload: { reason: '广告 spam', description: '重复刷屏' },
    })
  })

  it('拒绝超过 500 字的补充说明', () => {
    const result = validateDanmakuReport('其他', 'a'.repeat(501))
    expect(result.valid).toBe(false)
    if (!result.valid) {
      expect(result.error).toBe('补充说明不能超过 500 个字符')
    }
  })

  it('接受 500 字的边界补充说明', () => {
    const result = validateDanmakuReport('其他', 'a'.repeat(500))
    expect(result.valid).toBe(true)
  })
})

describe('canReportDanmaku', () => {
  it('自己的弹幕不显示举报入口', () => {
    expect(canReportDanmaku({ id: '1', userId: '7' }, '7')).toBe(false)
  })

  it('他人的弹幕显示举报入口', () => {
    expect(canReportDanmaku({ id: '2', userId: '8' }, '7')).toBe(true)
  })

  it('匿名访问者对可见弹幕显示举报入口，由点击后再引导登录', () => {
    expect(canReportDanmaku({ id: '3', userId: '8' }, null)).toBe(true)
    expect(canReportDanmaku({ id: '3', userId: '8' }, undefined)).toBe(true)
  })

  it('缺少弹幕 ID 时不显示举报入口', () => {
    expect(canReportDanmaku({ userId: '8' }, '7')).toBe(false)
  })
})

describe('resolveDanmakuReportError', () => {
  it('重复举报返回明确提示', () => {
    expect(resolveDanmakuReportError(new ApiError(40904, '重复举报', 409))).toEqual({
      message: '你已经举报过这条弹幕',
      requiresLogin: false,
    })
  })

  it('401 要求重新登录', () => {
    expect(resolveDanmakuReportError(new ApiError(40101, '未登录', 401))).toEqual({
      message: '登录已过期，请重新登录',
      requiresLogin: true,
    })
  })

  it('404、403、429 分别给出对应提示', () => {
    expect(resolveDanmakuReportError(new ApiError(40401, '不存在', 404)).message).toBe(
      '弹幕不存在或已删除',
    )
    expect(resolveDanmakuReportError(new ApiError(40301, '无权限', 403)).message).toBe(
      '无权举报该弹幕',
    )
    expect(resolveDanmakuReportError(new ApiError(42901, '太频繁', 429)).message).toBe(
      '操作过于频繁，请稍后再试',
    )
  })

  it('未知错误使用后端消息或网络兜底', () => {
    expect(resolveDanmakuReportError(new ApiError(40001, '参数错误', 400)).message).toBe(
      '参数错误',
    )
    expect(resolveDanmakuReportError(new Error('boom')).message).toBe(
      '举报失败，请检查网络后重试',
    )
  })
})
