/**
 * 登录用户观看进度同步控制器。
 *
 * 设计要点：
 * - 播放中按固定间隔节流，暂停 / seek / 播放结束 / 页面离开时立即提交。
 * - 同一时刻最多一个请求在途；在途期间的新进度只保留最新一份，完成后继续发送，
 *   避免乱序请求让旧进度覆盖新进度。
 * - 失败静默吞掉，不影响视频播放。
 * - 初始化阶段（进度 < 1 秒）不提交，避免把默认 0 秒覆盖服务端历史。
 */

export type WatchHistorySyncReason = 'tick' | 'pause' | 'seek' | 'ended' | 'leave'

export interface WatchHistoryProgressPayload {
  progressSeconds: number
  durationSeconds: number
}

export interface WatchHistorySyncOptions {
  send: (payload: WatchHistoryProgressPayload) => Promise<unknown>
  intervalMs?: number
  now?: () => number
  minProgressSeconds?: number
}

export interface WatchHistorySync {
  report(position: number, duration: number, reason?: WatchHistorySyncReason): void
  flush(): Promise<void>
  dispose(): void
}

export const WATCH_HISTORY_SYNC_INTERVAL_MS = 12_000
export const WATCH_HISTORY_MIN_PROGRESS_SECONDS = 1

function normalizeProgress(
  position: number,
  duration: number,
  minProgressSeconds: number,
): WatchHistoryProgressPayload | null {
  if (!Number.isFinite(position) || !Number.isFinite(duration) || duration <= 0) {
    return null
  }
  const total = Math.max(1, Math.round(duration))
  const progress = Math.min(Math.max(0, Math.floor(position)), total)
  if (progress < minProgressSeconds) {
    return null
  }
  return { progressSeconds: progress, durationSeconds: total }
}

export function createWatchHistorySync({
  send,
  intervalMs = WATCH_HISTORY_SYNC_INTERVAL_MS,
  now = () => Date.now(),
  minProgressSeconds = WATCH_HISTORY_MIN_PROGRESS_SECONDS,
}: WatchHistorySyncOptions): WatchHistorySync {
  let lastSentAt = Number.NEGATIVE_INFINITY
  let lastSentPosition: number | null = null
  let pending: WatchHistoryProgressPayload | null = null
  let inFlight = false
  let disposed = false
  let chain: Promise<void> = Promise.resolve()

  const pump = () => {
    if (inFlight || disposed || !pending) {
      return
    }
    const payload = pending
    pending = null
    inFlight = true
    lastSentAt = now()
    lastSentPosition = payload.progressSeconds
    chain = Promise.resolve(send(payload))
      .catch(() => {
        // 服务端暂时不可用不能影响播放，后续事件会再次尝试。
      })
      .then(() => {
        inFlight = false
        pump()
      })
  }

  return {
    report(position, duration, reason = 'tick') {
      if (disposed) {
        return
      }
      const payload = normalizeProgress(position, duration, minProgressSeconds)
      if (!payload) {
        return
      }
      if (reason === 'tick') {
        if (now() - lastSentAt < intervalMs) {
          return
        }
        if (lastSentPosition === payload.progressSeconds) {
          return
        }
      }
      pending = payload
      pump()
    },
    async flush() {
      while (!disposed) {
        if (!pending) {
          if (inFlight) {
            await chain
            continue
          }
          return
        }
        pump()
        if (inFlight) {
          await chain
        }
      }
    },
    dispose() {
      disposed = true
      pending = null
    },
  }
}
