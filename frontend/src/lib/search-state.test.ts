import { describe, expect, it } from 'vitest'
import { getListVideosQueryKey } from '@/api/generated/video/video'
import {
  applySearchCondition,
  buildSearchParams,
  parseSearchState,
  type SearchState,
} from './search-state'

describe('parseSearchState', () => {
  it('解析完整搜索条件', () => {
    const state = parseSearchState(
      new URLSearchParams('keyword=Java&categoryId=1&sort=latest&page=2'),
    )
    expect(state).toEqual({ keyword: 'Java', categoryId: 1, sort: 'latest', page: 2 })
  })

  it('缺少参数时使用默认值', () => {
    expect(parseSearchState(new URLSearchParams())).toEqual({
      keyword: '',
      categoryId: undefined,
      sort: 'recommend',
      page: 1,
    })
  })

  it('非法参数回退到默认值', () => {
    const state = parseSearchState(
      new URLSearchParams('keyword=%20%20Java%20%20&categoryId=abc&sort=hot&page=-1'),
    )
    expect(state.keyword).toBe('Java')
    expect(state.categoryId).toBeUndefined()
    expect(state.sort).toBe('recommend')
    expect(state.page).toBe(1)
  })

  it('关键词超长时截断', () => {
    const state = parseSearchState(new URLSearchParams(`keyword=${'a'.repeat(150)}`))
    expect(state.keyword).toHaveLength(100)
  })
})

describe('buildSearchParams', () => {
  it('完整条件序列化', () => {
    const params = buildSearchParams({
      keyword: 'Java',
      categoryId: 1,
      sort: 'most_played',
      page: 2,
    })
    expect(params.toString()).toBe('keyword=Java&categoryId=1&sort=most_played&page=2')
  })

  it('默认值不写入 URL', () => {
    const params = buildSearchParams({
      keyword: '',
      categoryId: undefined,
      sort: 'recommend',
      page: 1,
    })
    expect(params.toString()).toBe('')
  })

  it('解析与序列化可往返', () => {
    const raw = 'keyword=%E5%8A%A8%E7%94%BB&categoryId=3&sort=latest&page=2'
    const state = parseSearchState(new URLSearchParams(raw))
    expect(buildSearchParams(state).toString()).toBe(raw)
  })
})

describe('applySearchCondition', () => {
  const base: SearchState = { keyword: 'Java', categoryId: 1, sort: 'latest', page: 3 }

  it('修改关键词时重置页码并保留其他条件', () => {
    expect(applySearchCondition(base, { keyword: 'Spring' })).toEqual({
      keyword: 'Spring',
      categoryId: 1,
      sort: 'latest',
      page: 1,
    })
  })

  it('切换分类时重置页码', () => {
    expect(applySearchCondition(base, { categoryId: 2 })).toMatchObject({
      categoryId: 2,
      page: 1,
    })
  })

  it('清除分类使用 null', () => {
    expect(applySearchCondition(base, { categoryId: null })).toMatchObject({
      categoryId: undefined,
      page: 1,
    })
  })

  it('切换排序时重置页码', () => {
    expect(applySearchCondition(base, { sort: 'most_played' })).toMatchObject({
      sort: 'most_played',
      page: 1,
    })
  })
})

describe('搜索缓存隔离', () => {
  it('不同关键词、分类、排序、页码生成不同 Query Key', () => {
    const keys = [
      getListVideosQueryKey({ keyword: 'Java', page: 1, size: 12 }),
      getListVideosQueryKey({ keyword: 'Spring', page: 1, size: 12 }),
      getListVideosQueryKey({ keyword: 'Java', categoryId: 1, page: 1, size: 12 }),
      getListVideosQueryKey({ keyword: 'Java', sort: 'latest', page: 1, size: 12 }),
      getListVideosQueryKey({ keyword: 'Java', page: 2, size: 12 }),
    ]
    const serialized = keys.map((key) => JSON.stringify(key))
    expect(new Set(serialized).size).toBe(keys.length)
  })
})
