import type { DanmakuVO, ReportDanmakuRequest } from '@/api/generated/model'
import { ApiError } from './axios'

/** 举报原因选项，value 即提交给后端的 reason 文本。 */
export const DANMAKU_REPORT_REASONS = [
  { value: '色情低俗', label: '色情低俗' },
  { value: '暴力血腥', label: '暴力血腥' },
  { value: '人身攻击', label: '人身攻击' },
  { value: '广告 spam', label: '广告 spam' },
  { value: '违法违规', label: '违法违规' },
  { value: '其他', label: '其他' },
] as const

export const DANMAKU_REPORT_DESCRIPTION_MAX = 500
export const DANMAKU_REPORT_REASON_MAX = 100

export type DanmakuReportValidation =
  | { valid: true; payload: ReportDanmakuRequest }
  | { valid: false; error: string }

/**
 * 校验举报表单并生成后端请求体。
 * reason 必填且不超过 100 字符；description 可选，trim 后为空则不提交。
 */
export function validateDanmakuReport(
  reason: string,
  description: string,
): DanmakuReportValidation {
  const normalizedReason = reason.trim()
  const normalizedDescription = description.trim()

  if (!normalizedReason) {
    return { valid: false, error: '请选择举报原因' }
  }
  if (Array.from(normalizedReason).length > DANMAKU_REPORT_REASON_MAX) {
    return { valid: false, error: '举报原因不能超过 100 个字符' }
  }
  if (Array.from(normalizedDescription).length > DANMAKU_REPORT_DESCRIPTION_MAX) {
    return { valid: false, error: '补充说明不能超过 500 个字符' }
  }

  return {
    valid: true,
    payload: {
      reason: normalizedReason,
      ...(normalizedDescription ? { description: normalizedDescription } : {}),
    },
  }
}

/**
 * 判断当前访问者是否可以举报该弹幕。
 * 匿名访问者无法确认归属，因此对可见弹幕展示举报入口，点击后再引导登录。
 */
export function canReportDanmaku(
  comment: Partial<Pick<DanmakuVO, 'id' | 'userId'>>,
  userId?: string | null,
): boolean {
  if (!comment.id) {
    return false
  }
  if (!userId) {
    return true
  }
  return comment.userId !== userId
}

export interface DanmakuReportErrorInfo {
  message: string
  requiresLogin: boolean
}

/**
 * 将举报接口错误转换为用户可理解的中文提示。
 * 40101 交由调用方跳转登录，其余错误保留 Dialog 内容供用户修改后重试。
 */
export function resolveDanmakuReportError(error: unknown): DanmakuReportErrorInfo {
  if (!(error instanceof ApiError)) {
    return { message: '举报失败，请检查网络后重试', requiresLogin: false }
  }

  switch (error.code) {
    case 40101:
      return { message: '登录已过期，请重新登录', requiresLogin: true }
    case 40301:
      return { message: '无权举报该弹幕', requiresLogin: false }
    case 40401:
      return { message: '弹幕不存在或已删除', requiresLogin: false }
    case 40904:
      return { message: '你已经举报过这条弹幕', requiresLogin: false }
    case 42901:
      return { message: '操作过于频繁，请稍后再试', requiresLogin: false }
    case 40003:
      return { message: '补充说明包含敏感词，请修改后重试', requiresLogin: false }
    default:
      return { message: error.message || '举报失败，请稍后重试', requiresLogin: false }
  }
}
