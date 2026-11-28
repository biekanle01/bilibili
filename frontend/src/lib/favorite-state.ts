export interface FavoriteState {
  favorited: boolean
  favoriteCount: number
}

export const FAVORITE_PAGE_SIZE = 12

/**
 * 计算乐观更新后的收藏状态，保证数量不小于 0 且切换幂等。
 */
export function toggleFavoriteState(
  current: FavoriteState | undefined,
  target: boolean,
): FavoriteState {
  const favorited = current?.favorited ?? false
  const favoriteCount = current?.favoriteCount ?? 0
  if (favorited === target) {
    return { favorited, favoriteCount }
  }
  const delta = target ? 1 : -1
  return { favorited: target, favoriteCount: Math.max(0, favoriteCount + delta) }
}

/**
 * 解析收藏列表页码，非法值回退到第 1 页。
 */
export function parseFavoritePage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page >= 1 ? page : 1
}

/**
 * 生成登录回跳地址，登录成功后回到当前页面。
 */
export function favoriteLoginPath(pathname: string, search: string): string {
  return `/login?redirect=${encodeURIComponent(pathname + search)}`
}
