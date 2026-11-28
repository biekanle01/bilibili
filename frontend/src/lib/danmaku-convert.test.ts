import { describe, expect, it } from 'vitest'
import type { DanmakuVO } from '@/api/generated/model'
import {
  DANMAKU_DURATION_MS,
  isOwnDanmaku,
  mergeDanmakuSegments,
  toRenderableComment,
} from './danmaku-convert'

const comment = (overrides: Partial<DanmakuVO>): DanmakuVO => ({
  id: '1',
  videoId: '1',
  userId: '7',
  content: '前方高能',
  timeOffsetMs: 1200,
  type: 'SCROLL',
  color: '#FFFFFF',
  fontSize: 'MEDIUM',
  ...overrides,
})

describe('toRenderableComment', () => {
  it('converts project dto to danmu.js comment with millisecond time', () => {
    const result = toRenderableComment(comment({ type: 'TOP', color: '#FF4D4F' }), 25)

    expect(result).toMatchObject({
      id: '1',
      txt: '前方高能',
      start: 1200,
      mode: 'top',
      duration: DANMAKU_DURATION_MS.TOP,
      style: { color: '#FF4D4F', fontSize: '25px' },
    })
  })

  it('falls back to scroll for unknown type and clamps negative time', () => {
    const result = toRenderableComment(comment({ type: 'UNKNOWN', timeOffsetMs: -10 }), 18)

    expect(result.mode).toBe('scroll')
    expect(result.start).toBe(0)
  })

  it('defaults color and content', () => {
    const result = toRenderableComment(
      comment({ content: undefined, color: undefined, type: undefined }),
      36,
    )

    expect(result.txt).toBe('')
    expect(result.style?.color).toBe('#FFFFFF')
    expect(result.style?.fontSize).toBe('36px')
  })
})

describe('mergeDanmakuSegments', () => {
  it('dedupes by id, sorts by time and id', () => {
    const result = mergeDanmakuSegments(
      [comment({ id: '2', timeOffsetMs: 3000 }), comment({ id: '1', timeOffsetMs: 1000 })],
      [comment({ id: '2', timeOffsetMs: 3000, content: '更新内容' })],
    )

    expect(result.map((item) => item.id)).toEqual(['1', '2'])
    expect(result[1].content).toBe('更新内容')
  })

  it('ignores entries without id', () => {
    expect(mergeDanmakuSegments([comment({ id: undefined })])).toEqual([])
  })
})

describe('isOwnDanmaku', () => {
  it('compares user id strings', () => {
    expect(isOwnDanmaku(comment({ userId: '7' }), '7')).toBe(true)
    expect(isOwnDanmaku(comment({ userId: '7' }), '8')).toBe(false)
    expect(isOwnDanmaku(comment({ userId: '7' }), null)).toBe(false)
  })
})
