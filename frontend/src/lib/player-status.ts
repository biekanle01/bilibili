/**
 * 视频可播放状态解析。
 *
 * 当前后端（F-10 上传发布）没有独立的视频处理状态字段，只有 videoUrl。
 * 这里预留可选的 status 字段，便于 F-11 合并后直接映射，不需要改动播放器主体。
 */

export type VideoServerStatus = 'PROCESSING' | 'FAILED' | 'READY'
export type ResolvedVideoStatus = 'processing' | 'failed' | 'ready'

export interface VideoStatusInput {
  videoUrl?: string | null
  status?: string | null
}

const hasUrl = (videoUrl?: string | null): boolean =>
  typeof videoUrl === 'string' && videoUrl.trim().length > 0

/**
 * 优先使用服务端显式状态；显式状态缺失或非法时，按 videoUrl 是否可用推导。
 * 没有 videoUrl 时视为处理中，而不是播放失败。
 */
export function resolveVideoStatus({ videoUrl, status }: VideoStatusInput): ResolvedVideoStatus {
  const normalized = typeof status === 'string' ? status.trim().toUpperCase() : ''

  if (normalized === 'FAILED') {
    return 'failed'
  }
  if (normalized === 'PROCESSING' || normalized === 'PENDING') {
    return 'processing'
  }
  if (normalized === 'READY' || normalized === 'COMPLETED') {
    return hasUrl(videoUrl) ? 'ready' : 'processing'
  }
  return hasUrl(videoUrl) ? 'ready' : 'processing'
}
