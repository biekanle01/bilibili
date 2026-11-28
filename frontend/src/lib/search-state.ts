export const SEARCH_PAGE_SIZE = 12
export const SEARCH_KEYWORD_MAX_LENGTH = 100

export type SearchSort = 'recommend' | 'latest' | 'most_played'

export interface SearchState {
  keyword: string
  categoryId?: number
  sort: SearchSort
  page: number
}

export const SEARCH_SORT_OPTIONS: { value: SearchSort; label: string }[] = [
  { value: 'recommend', label: '综合排序' },
  { value: 'latest', label: '最新发布' },
  { value: 'most_played', label: '最多播放' },
]

export interface SearchConditionPatch {
  keyword?: string
  categoryId?: number | null
  sort?: SearchSort
}

/**
 * 从 URL 查询参数解析搜索条件，非法值回退到默认值。
 */
export function parseSearchState(params: URLSearchParams): SearchState {
  const sortValue = params.get('sort')
  const sort: SearchSort =
    sortValue === 'latest' || sortValue === 'most_played' ? sortValue : 'recommend'

  const categoryValue = params.get('categoryId')
  const categoryNumber = categoryValue === null ? Number.NaN : Number(categoryValue)
  const categoryId =
    Number.isInteger(categoryNumber) && categoryNumber > 0 ? categoryNumber : undefined

  const keyword = (params.get('keyword') ?? '')
    .trim()
    .slice(0, SEARCH_KEYWORD_MAX_LENGTH)

  const pageValue = params.get('page')
  const pageNumber = pageValue === null ? Number.NaN : Number(pageValue)
  const page = Number.isInteger(pageNumber) && pageNumber >= 1 ? pageNumber : 1

  return { keyword, categoryId, sort, page }
}

/**
 * 序列化搜索条件到 URL，默认值不写入地址栏。
 */
export function buildSearchParams(state: SearchState): URLSearchParams {
  const params = new URLSearchParams()
  if (state.keyword) {
    params.set('keyword', state.keyword)
  }
  if (state.categoryId !== undefined) {
    params.set('categoryId', String(state.categoryId))
  }
  if (state.sort !== 'recommend') {
    params.set('sort', state.sort)
  }
  if (state.page > 1) {
    params.set('page', String(state.page))
  }
  return params
}

/**
 * 修改关键词/分类/排序时重置页码为 1，其余条件保持不变。
 * categoryId 传 null 表示清除分类筛选。
 */
export function applySearchCondition(
  state: SearchState,
  patch: SearchConditionPatch,
): SearchState {
  const categoryId =
    patch.categoryId === null ? undefined : (patch.categoryId ?? state.categoryId)
  return {
    keyword: patch.keyword ?? state.keyword,
    categoryId,
    sort: patch.sort ?? state.sort,
    page: 1,
  }
}
