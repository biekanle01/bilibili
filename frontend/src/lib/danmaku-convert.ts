import type { DanmuComment } from 'danmu.js'
import type { DanmakuVO } from '@/api/generated/model'
import type { DanmakuType } from './danmaku-types'

export const DANMAKU_DURATION_MS: Record<DanmakuType, number> = {
  SCROLL: 8000,
  TOP: 5000,
  BOTTOM: 5000,
}

const MODE_MAP: Record<string, DanmuComment['mode']> = {
  SCROLL: 'scroll',
  TOP: 'top',
  BOTTOM: 'bottom',
}

/**
 * 将业务 DTO 转成 danmu.js 的 CommentData。
 * 时间单位统一为毫秒；字号由查看者设置统一覆盖。
 */
export function toRenderableComment(comment: DanmakuVO, fontPx: number): DanmuComment {
  const type = (comment.type ?? 'SCROLL').toUpperCase() as DanmakuType
  const mode = MODE_MAP[type] ?? 'scroll'
  const timeOffsetMs = Number.isFinite(comment.timeOffsetMs) ? Math.max(0, comment.timeOffsetMs ?? 0) : 0

  return {
    id: comment.id ?? '',
    txt: comment.content ?? '',
    start: timeOffsetMs,
    duration: DANMAKU_DURATION_MS[type] ?? DANMAKU_DURATION_MS.SCROLL,
    mode,
    style: {
      color: comment.color ?? '#FFFFFF',
      fontSize: `${fontPx}px`,
      textShadow: '0 1px 2px rgba(0, 0, 0, 0.85)',
    },
  }
}

export function sortDanmaku(comments: DanmakuVO[]): DanmakuVO[] {
  return [...comments].sort((left, right) => {
    const timeDiff = (left.timeOffsetMs ?? 0) - (right.timeOffsetMs ?? 0)
    if (timeDiff !== 0) {
      return timeDiff
    }
    return Number(left.id ?? 0) - Number(right.id ?? 0)
  })
}

/**
 * 合并多个时间窗口的弹幕并按 id 去重，避免分段边界重复。
 */
export function mergeDanmakuSegments(...segments: Array<DanmakuVO[] | undefined>): DanmakuVO[] {
  const byId = new Map<string, DanmakuVO>()
  for (const segment of segments) {
    for (const comment of segment ?? []) {
      if (comment.id) {
        byId.set(comment.id, comment)
      }
    }
  }
  return sortDanmaku([...byId.values()])
}

export function isOwnDanmaku(comment: DanmakuVO, userId?: string | null): boolean {
  return Boolean(userId && comment.userId === userId)
}
