/**
 * 观看历史列表的本地缓存更新，避免删除 / 清空后等待整页重新请求。
 */

export interface HistoryPageLike<T> {
  list?: T[]
  page?: number
  size?: number
  total?: number
  hasMore?: boolean
}

export const HISTORY_PAGE_SIZE = 10

export function parseHistoryPage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page >= 1 ? page : 1
}

export function historyLoginPath(pathname: string, search: string): string {
  return `/login?redirect=${encodeURIComponent(pathname + search)}`
}

/**
 * 从分页缓存中移除指定视频的历史记录，并同步总数。
 */
export function removeHistoryItemFromPage<T extends { videoId?: string }>(
  page: HistoryPageLike<T> | undefined,
  videoId: string,
): HistoryPageLike<T> | undefined {
  if (!page) {
    return page
  }
  const list = page.list ?? []
  const nextList = list.filter((item) => item.videoId !== videoId)
  if (nextList.length === list.length) {
    return page
  }
  const removed = list.length - nextList.length
  return {
    ...page,
    list: nextList,
    total: Math.max(0, (page.total ?? 0) - removed),
  }
}

/**
 * 清空分页缓存。
 */
export function clearHistoryPage<T>(
  page: HistoryPageLike<T> | undefined,
): HistoryPageLike<T> | undefined {
  if (!page) {
    return page
  }
  return { ...page, list: [], total: 0, hasMore: false }
}
