/**
 * 视频清晰度选择与本地偏好记忆。
 *
 * 设计要点：
 * - 偏好只记录清晰度标识（如 720P），不绑定具体视频。
 * - 当前视频没有该清晰度时回退到自身最高可用清晰度，避免强制高码率。
 * - localStorage 不可用或数据异常时安全降级。
 */

export interface VideoQuality {
  label: string
  width?: number
  height?: number
  url: string
  fileSize?: number
}

export interface QualityStorage {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
}

export const QUALITY_PREFERENCE_KEY = 'bilibili:video-quality'

function getDefaultStorage(): QualityStorage | null {
  if (typeof window === 'undefined') {
    return null
  }
  try {
    return window.localStorage
  } catch {
    return null
  }
}

function rankOf(label: string): number {
  const value = Number.parseInt(label, 10)
  return Number.isFinite(value) ? value : 0
}

/**
 * 按清晰度从高到低排序，保持输入顺序作为同档位时的稳定回退。
 */
export function sortQualities(qualities: VideoQuality[]): VideoQuality[] {
  return [...qualities].sort((a, b) => rankOf(b.label) - rankOf(a.label))
}

export function readQualityPreference(
  storage: QualityStorage | null = getDefaultStorage(),
): string | null {
  if (!storage) {
    return null
  }
  try {
    const value = storage.getItem(QUALITY_PREFERENCE_KEY)
    return value && value.trim() ? value.trim() : null
  } catch {
    return null
  }
}

export function saveQualityPreference(
  label: string,
  storage: QualityStorage | null = getDefaultStorage(),
): void {
  if (!storage || !label) {
    return
  }
  try {
    storage.setItem(QUALITY_PREFERENCE_KEY, label)
  } catch {
    // 忽略存储异常，不影响播放
  }
}

/**
 * 选择初始清晰度：
 * - 优先使用用户上次选择且当前视频可用的清晰度；
 * - 否则使用当前视频最高可用清晰度；
 * - 无可用版本返回 null。
 */
export function resolveInitialQualityLabel(
  qualities: VideoQuality[],
  preferred: string | null = readQualityPreference(),
): string | null {
  if (!qualities.length) {
    return null
  }
  if (preferred && qualities.some((quality) => quality.label === preferred)) {
    return preferred
  }
  return sortQualities(qualities)[0]?.label ?? null
}
