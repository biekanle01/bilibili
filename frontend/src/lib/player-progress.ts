/**
 * 基于视频 ID 的本地播放进度记忆（localStorage）。
 *
 * 设计要点：
 * - 每个视频独立 key，互不影响。
 * - 读取失败、数据损坏、字段非法时安全降级为「无进度」。
 * - 接近结尾不恢复；播放结束后清除。
 * - 写入节流，避免 timeupdate 频繁写 localStorage。
 */

export interface ProgressStorage {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
  removeItem(key: string): void
}

export interface StoredProgress {
  position: number
  duration: number
  updatedAt: number
}

export const PROGRESS_KEY_PREFIX = 'bilibili:video-progress:'
export const MIN_RESUME_SECONDS = 3
export const END_THRESHOLD_SECONDS = 3
export const DEFAULT_SAVE_INTERVAL_MS = 5000

export function progressKey(videoId: number | string): string {
  return `${PROGRESS_KEY_PREFIX}${videoId}`
}

function getDefaultStorage(): ProgressStorage | null {
  if (typeof window === 'undefined') {
    return null
  }
  try {
    return window.localStorage
  } catch {
    return null
  }
}

const isFiniteNumber = (value: unknown): value is number =>
  typeof value === 'number' && Number.isFinite(value)

/**
 * 读取并校验进度，数据异常返回 null，不影响播放。
 */
export function readProgress(
  videoId: number | string,
  storage: ProgressStorage | null = getDefaultStorage(),
): StoredProgress | null {
  if (!storage) {
    return null
  }
  try {
    const raw = storage.getItem(progressKey(videoId))
    if (!raw) {
      return null
    }
    const parsed: unknown = JSON.parse(raw)
    if (typeof parsed !== 'object' || parsed === null) {
      return null
    }
    const record = parsed as Record<string, unknown>
    const position = record.position
    const duration = record.duration
    const updatedAt = record.updatedAt

    if (!isFiniteNumber(position) || position < 0) {
      return null
    }
    if (!isFiniteNumber(duration) || duration <= 0) {
      return null
    }
    return {
      position,
      duration,
      updatedAt: isFiniteNumber(updatedAt) ? updatedAt : 0,
    }
  } catch {
    return null
  }
}

export function writeProgress(
  videoId: number | string,
  position: number,
  duration: number,
  storage: ProgressStorage | null = getDefaultStorage(),
): boolean {
  if (!storage || !isFiniteNumber(position) || !isFiniteNumber(duration) || duration <= 0) {
    return false
  }
  try {
    const payload: StoredProgress = {
      position: Math.max(0, position),
      duration,
      updatedAt: Date.now(),
    }
    storage.setItem(progressKey(videoId), JSON.stringify(payload))
    return true
  } catch {
    return false
  }
}

export function clearProgress(
  videoId: number | string,
  storage: ProgressStorage | null = getDefaultStorage(),
): void {
  if (!storage) {
    return
  }
  try {
    storage.removeItem(progressKey(videoId))
  } catch {
    // 忽略存储异常，播放不受影响
  }
}

/**
 * 计算可恢复的播放位置：
 * - 太靠前（< 3 秒）不恢复，避免首次播放产生多余跳转；
 * - 距结尾不足 3 秒不恢复，避免一进入就播放结束。
 */
export function getResumePosition(position: number, duration: number): number | null {
  if (!isFiniteNumber(position) || !isFiniteNumber(duration) || duration <= 0) {
    return null
  }
  if (position < MIN_RESUME_SECONDS) {
    return null
  }
  if (position >= duration - END_THRESHOLD_SECONDS) {
    return null
  }
  return position
}

/**
 * 只有处于有效播放区间才需要持久化。
 */
export function shouldPersistProgress(position: number, duration: number): boolean {
  return getResumePosition(position, duration) !== null
}

export function isNearEnd(position: number, duration: number): boolean {
  if (!isFiniteNumber(position) || !isFiniteNumber(duration) || duration <= 0) {
    return false
  }
  return position >= duration - END_THRESHOLD_SECONDS
}

export interface StartupPositionInput {
  retryPosition?: number | null
  stored?: StoredProgress | null
  duration: number
}

/**
 * 计算进入播放器时的起始位置：
 * - 播放资源错误后重试，优先回到出错前的位置；
 * - 否则按本地进度记忆恢复；
 * - 都没有时返回 null，保证首次播放不跳转。
 */
export function resolveStartupPosition({
  retryPosition,
  stored,
  duration,
}: StartupPositionInput): number | null {
  if (isFiniteNumber(retryPosition) && retryPosition > 0) {
    return retryPosition
  }
  if (!stored) {
    return null
  }
  return getResumePosition(stored.position, duration > 0 ? duration : stored.duration)
}

export interface ProgressSaver {
  record(videoId: number | string, position: number, duration: number): void
  flush(videoId: number | string, position: number, duration: number): void
  clear(videoId: number | string): void
}

export interface ProgressSaverOptions {
  storage?: ProgressStorage | null
  intervalMs?: number
  now?: () => number
}

/**
 * 节流保存器：timeupdate 高频调用，内部按视频 ID 限制写入间隔。
 * 接近结尾时直接清除进度，避免下次恢复到结束位置。
 */
export function createProgressSaver({
  storage = getDefaultStorage(),
  intervalMs = DEFAULT_SAVE_INTERVAL_MS,
  now = () => Date.now(),
}: ProgressSaverOptions = {}): ProgressSaver {
  const lastSavedAt = new Map<string, number>()

  return {
    record(videoId, position, duration) {
      const key = progressKey(videoId)
      if (isNearEnd(position, duration)) {
        clearProgress(videoId, storage)
        lastSavedAt.delete(key)
        return
      }
      if (!shouldPersistProgress(position, duration)) {
        return
      }
      const last = lastSavedAt.get(key)
      const current = now()
      if (last !== undefined && current - last < intervalMs) {
        return
      }
      if (writeProgress(videoId, position, duration, storage)) {
        lastSavedAt.set(key, current)
      }
    },
    flush(videoId, position, duration) {
      const key = progressKey(videoId)
      if (isNearEnd(position, duration)) {
        clearProgress(videoId, storage)
        lastSavedAt.delete(key)
        return
      }
      if (!shouldPersistProgress(position, duration)) {
        return
      }
      if (writeProgress(videoId, position, duration, storage)) {
        lastSavedAt.set(key, now())
      }
    },
    clear(videoId) {
      lastSavedAt.delete(progressKey(videoId))
      clearProgress(videoId, storage)
    },
  }
}
