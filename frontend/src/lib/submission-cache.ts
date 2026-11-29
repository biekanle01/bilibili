/**
 * 我的投稿列表缓存更新，删除或编辑成功后立即反映到当前分页。
 */

export interface SubmissionPageLike<T> {
  list?: T[]
  page?: number
  size?: number
  total?: number
  hasMore?: boolean
}

export function removeSubmissionFromPage<T extends { id?: string }>(
  page: SubmissionPageLike<T> | undefined,
  videoId: string,
): SubmissionPageLike<T> | undefined {
  if (!page) {
    return page
  }
  const list = page.list ?? []
  const nextList = list.filter((item) => item.id !== videoId)
  if (nextList.length === list.length) {
    return page
  }
  return {
    ...page,
    list: nextList,
    total: Math.max(0, (page.total ?? 0) - (list.length - nextList.length)),
  }
}

export function updateSubmissionInPage<T extends { id?: string }>(
  page: SubmissionPageLike<T> | undefined,
  updated: T,
): SubmissionPageLike<T> | undefined {
  if (!page) {
    return page
  }
  const list = page.list ?? []
  let changed = false
  const nextList = list.map((item) => {
    if (item.id === updated.id) {
      changed = true
      return updated
    }
    return item
  })
  return changed ? { ...page, list: nextList } : page
}
