/**
 * 播放器基础动作封装。
 * 组件直接使用这些函数操作真实 <video>，测试使用同构的假对象验证行为。
 */

export const PLAYBACK_RATES = [0.5, 0.75, 1, 1.25, 1.5, 2] as const
export type PlaybackRate = (typeof PLAYBACK_RATES)[number]
export const DEFAULT_PLAYBACK_RATE: PlaybackRate = 1

export interface PlaybackAdapter {
  paused: boolean
  currentTime: number
  duration: number
  volume: number
  muted: boolean
  playbackRate: number
  play(): Promise<void> | void
  pause(): void
}

export function clamp(value: number, min: number, max: number): number {
  if (!Number.isFinite(value)) {
    return min
  }
  return Math.min(max, Math.max(min, value))
}

/**
 * 切换播放/暂停，返回切换后的期望状态（true 表示播放）。
 */
export async function togglePlayback(media: PlaybackAdapter): Promise<boolean> {
  if (media.paused) {
    await media.play()
    return true
  }
  media.pause()
  return false
}

export function seekTo(media: PlaybackAdapter, time: number): number {
  const duration = Number.isFinite(media.duration) ? media.duration : 0
  const target = duration > 0 ? clamp(time, 0, duration) : Math.max(0, time)
  media.currentTime = target
  return target
}

export function seekBy(media: PlaybackAdapter, delta: number): number {
  return seekTo(media, media.currentTime + delta)
}

export function setVolume(media: PlaybackAdapter, volume: number): number {
  const next = clamp(volume, 0, 1)
  media.volume = next
  if (next > 0) {
    media.muted = false
  }
  return next
}

/**
 * 调整音量：静音状态下按音量 0 继续调整，提高音量会自动取消静音。
 */
export function adjustVolume(media: PlaybackAdapter, delta: number): number {
  const current = media.muted ? 0 : media.volume
  return setVolume(media, current + delta)
}

export function toggleMute(media: PlaybackAdapter): boolean {
  media.muted = !media.muted
  return media.muted
}

export function isPlaybackRate(value: number): value is PlaybackRate {
  return (PLAYBACK_RATES as readonly number[]).includes(value)
}

/**
 * 设置播放速度：非法值回退到 1.0，且不改变当前播放位置。
 */
export function setPlaybackRate(media: PlaybackAdapter, rate: number): number {
  const next = isPlaybackRate(rate) ? rate : DEFAULT_PLAYBACK_RATE
  media.playbackRate = next
  return next
}

export interface FullscreenElementLike {
  requestFullscreen?: () => Promise<void>
  webkitRequestFullscreen?: () => void
}

export interface FullscreenDocumentLike {
  fullscreenElement?: unknown
  webkitFullscreenElement?: unknown
  exitFullscreen?: () => Promise<void>
  webkitExitFullscreen?: () => void
}

export function isFullscreenActive(doc: FullscreenDocumentLike): boolean {
  return Boolean(doc.fullscreenElement || doc.webkitFullscreenElement)
}

async function requestFullscreen(element: FullscreenElementLike): Promise<void> {
  if (typeof element.requestFullscreen === 'function') {
    await element.requestFullscreen()
    return
  }
  if (typeof element.webkitRequestFullscreen === 'function') {
    element.webkitRequestFullscreen()
  }
}

async function exitFullscreen(doc: FullscreenDocumentLike): Promise<void> {
  if (typeof doc.exitFullscreen === 'function') {
    await doc.exitFullscreen()
    return
  }
  if (typeof doc.webkitExitFullscreen === 'function') {
    doc.webkitExitFullscreen()
  }
}

/**
 * 切换全屏，返回调用后是否处于全屏（基于切换前的状态）。
 */
export async function toggleFullscreen(
  element: FullscreenElementLike,
  doc: FullscreenDocumentLike,
): Promise<boolean> {
  const active = isFullscreenActive(doc)
  if (active) {
    await exitFullscreen(doc)
    return false
  }
  await requestFullscreen(element)
  return true
}
