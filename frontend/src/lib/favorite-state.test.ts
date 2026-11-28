import { describe, expect, it } from 'vitest'
import {
  favoriteLoginPath,
  parseFavoritePage,
  toggleFavoriteState,
} from './favorite-state'

describe('toggleFavoriteState', () => {
  it('未收藏时收藏，数量加一', () => {
    expect(toggleFavoriteState({ favorited: false, favoriteCount: 3 }, true)).toEqual({
      favorited: true,
      favoriteCount: 4,
    })
  })

  it('已收藏时取消，数量减一', () => {
    expect(toggleFavoriteState({ favorited: true, favoriteCount: 3 }, false)).toEqual({
      favorited: false,
      favoriteCount: 2,
    })
  })

  it('数量不会减为负数', () => {
    expect(toggleFavoriteState({ favorited: true, favoriteCount: 0 }, false)).toEqual({
      favorited: false,
      favoriteCount: 0,
    })
  })

  it('目标状态与当前一致时保持不变', () => {
    expect(toggleFavoriteState({ favorited: true, favoriteCount: 3 }, true)).toEqual({
      favorited: true,
      favoriteCount: 3,
    })
  })

  it('缺少当前状态时按未收藏处理', () => {
    expect(toggleFavoriteState(undefined, true)).toEqual({
      favorited: true,
      favoriteCount: 1,
    })
  })
})

describe('parseFavoritePage', () => {
  it('合法页码原样返回', () => {
    expect(parseFavoritePage('3')).toBe(3)
  })

  it('非法页码回退到 1', () => {
    expect(parseFavoritePage(null)).toBe(1)
    expect(parseFavoritePage('0')).toBe(1)
    expect(parseFavoritePage('-2')).toBe(1)
    expect(parseFavoritePage('abc')).toBe(1)
  })
})

describe('favoriteLoginPath', () => {
  it('对回跳地址进行编码', () => {
    expect(favoriteLoginPath('/favorites', '?page=2')).toBe(
      '/login?redirect=%2Ffavorites%3Fpage%3D2',
    )
  })

  it('对详情页地址进行编码', () => {
    expect(favoriteLoginPath('/video/1', '')).toBe('/login?redirect=%2Fvideo%2F1')
  })
})
