/**
 * 拉黑与屏蔽的纯逻辑：用于个人主页上的状态展示（二者相互独立）。
 */

export interface BlockableProfile {
  blocked?: boolean
}

export interface MutableProfile {
  muted?: boolean
}

/**
 * 根据目标拉黑状态更新主页缓存；状态未变化时保持原对象。
 */
export function applyBlockState<T extends BlockableProfile>(profile: T, blocked: boolean): T {
  if (Boolean(profile.blocked) === blocked) {
    return profile
  }
  return { ...profile, blocked }
}

/**
 * 根据目标屏蔽状态更新主页缓存；状态未变化时保持原对象。
 */
export function applyMuteState<T extends MutableProfile>(profile: T, muted: boolean): T {
  if (Boolean(profile.muted) === muted) {
    return profile
  }
  return { ...profile, muted }
}

/**
 * 分页页码解析：与关注/粉丝列表保持一致。
 */
export function parseRelationshipPage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page >= 1 ? page : 1
}
