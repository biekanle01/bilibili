/**
 * 关注状态相关的纯逻辑：用于乐观更新个人主页上的关注状态与粉丝数。
 */

export interface FollowableProfile {
  followed?: boolean
  followerCount?: number
}

export const USER_LIST_PAGE_SIZE = 12

export function parseUserListPage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page >= 1 ? page : 1
}

export function userListLoginPath(pathname: string, search: string): string {
  return `/login?redirect=${encodeURIComponent(pathname + search)}`
}

/**
 * 根据目标关注状态更新主页缓存；状态未变化时保持原对象。
 */
export function applyFollowState<T extends FollowableProfile>(profile: T, followed: boolean): T {
  const current = profile.followed ?? false
  if (current === followed) {
    return profile
  }
  const followerCount = profile.followerCount ?? 0
  return {
    ...profile,
    followed,
    followerCount: Math.max(0, followerCount + (followed ? 1 : -1)),
  }
}
