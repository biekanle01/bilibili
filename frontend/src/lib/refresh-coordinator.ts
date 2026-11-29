/**
 * 刷新协调器：保证同一时刻只有一个 Refresh 请求在途，避免并发请求
 * 各自携带同一个 Refresh Token 轮换，导致服务端判定为重放并撤销会话。
 */
export type RefreshFn<T> = () => Promise<T>

export interface RefreshCoordinator<T> {
  refresh: () => Promise<T>
  isRefreshing: () => boolean
}

export function createRefreshCoordinator<T>(refresh: RefreshFn<T>): RefreshCoordinator<T> {
  let pending: Promise<T> | null = null

  return {
    refresh: () => {
      if (pending) {
        return pending
      }
      pending = refresh().finally(() => {
        pending = null
      })
      return pending
    },
    isRefreshing: () => pending !== null,
  }
}
