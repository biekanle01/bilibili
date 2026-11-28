import { describe, expect, it } from 'vitest'
import {
  clearHistoryPage,
  historyLoginPath,
  parseHistoryPage,
  removeHistoryItemFromPage,
} from './watch-history-state'

describe('watch history page state', () => {
  const page = {
    list: [
      { videoId: '1', title: '视频一' },
      { videoId: '2', title: '视频二' },
    ],
    page: 1,
    size: 10,
    total: 2,
    hasMore: false,
  }

  it('removes a single history item and decrements total', () => {
    const result = removeHistoryItemFromPage(page, '1')

    expect(result?.list).toEqual([{ videoId: '2', title: '视频二' }])
    expect(result?.total).toBe(1)
  })

  it('keeps the same page when the item is not present', () => {
    expect(removeHistoryItemFromPage(page, '9')).toBe(page)
    expect(removeHistoryItemFromPage(undefined, '1')).toBeUndefined()
  })

  it('clears the cached page', () => {
    const result = clearHistoryPage(page)

    expect(result?.list).toEqual([])
    expect(result?.total).toBe(0)
    expect(result?.hasMore).toBe(false)
  })

  it('parses invalid page values as page 1', () => {
    expect(parseHistoryPage('2')).toBe(2)
    expect(parseHistoryPage('0')).toBe(1)
    expect(parseHistoryPage('-1')).toBe(1)
    expect(parseHistoryPage('abc')).toBe(1)
    expect(parseHistoryPage(null)).toBe(1)
  })

  it('builds a safe login redirect path', () => {
    expect(historyLoginPath('/history', '?page=2')).toBe(
      '/login?redirect=%2Fhistory%3Fpage%3D2',
    )
  })
})
