/**
 * 播放器恢复策略：
 * - 匿名用户完全沿用 F-12 的本地进度记忆。
 * - 登录用户优先使用服务端观看历史；服务端请求失败时才降级到本地进度。
 * - 服务端明确无历史时从 0 开始，不使用本地旧进度覆盖服务端。
 */
import { getResumePosition } from './player-progress'

export type HistoryQueryStatus = 'anonymous' | 'loading' | 'success' | 'error'

export interface WatchHistoryLike {
  progressSeconds?: number | null
  durationSeconds?: number | null
}

export interface PlayerResumeInfo {
  ready: boolean
  progressSeconds: number | null
  durationSeconds: number | null
  fallbackToLocal: boolean
}

export const ANONYMOUS_RESUME: PlayerResumeInfo = {
  ready: true,
  progressSeconds: null,
  durationSeconds: null,
  fallbackToLocal: true,
}

export interface ResumePlanInput {
  isLoggedIn: boolean
  status: HistoryQueryStatus
  history: WatchHistoryLike | null | undefined
}

/**
 * 根据登录态与历史查询状态决定播放器恢复来源。
 */
export function resolveResumePlan({
  isLoggedIn,
  status,
  history,
}: ResumePlanInput): PlayerResumeInfo {
  if (!isLoggedIn || status === 'anonymous') {
    return ANONYMOUS_RESUME
  }
  if (status === 'loading') {
    return { ready: false, progressSeconds: null, durationSeconds: null, fallbackToLocal: false }
  }
  if (status === 'error') {
    return { ready: true, progressSeconds: null, durationSeconds: null, fallbackToLocal: true }
  }
  if (!history || history.progressSeconds == null) {
    return { ready: true, progressSeconds: null, durationSeconds: null, fallbackToLocal: false }
  }
  return {
    ready: true,
    progressSeconds: history.progressSeconds,
    durationSeconds: history.durationSeconds ?? null,
    fallbackToLocal: false,
  }
}

/**
 * 用播放器实际元数据校正服务端进度：
 * - 进度超过当前视频时长时收敛到时长；
 * - 太靠前或距结尾过近不恢复，从头播放。
 */
export function resolveServerProgressPosition(
  progressSeconds: number | null | undefined,
  videoDuration: number,
  fallbackDuration?: number | null,
): number | null {
  if (progressSeconds == null || !Number.isFinite(progressSeconds) || progressSeconds < 0) {
    return null
  }
  const total =
    Number.isFinite(videoDuration) && videoDuration > 0
      ? videoDuration
      : fallbackDuration != null && Number.isFinite(fallbackDuration) && fallbackDuration > 0
        ? fallbackDuration
        : 0
  if (total <= 0) {
    return null
  }
  const position = Math.min(progressSeconds, total)
  return getResumePosition(position, total)
}
