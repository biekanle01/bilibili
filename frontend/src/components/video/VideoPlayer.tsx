import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react'
import {
  AlertCircle,
  AlertTriangle,
  Keyboard,
  LoaderCircle,
  Maximize,
  Minimize,
  Pause,
  Play,
  RotateCcw,
  Volume1,
  Volume2,
  VolumeX,
} from 'lucide-react'
import { Button } from '@/components/ui/button'
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { formatDuration } from '@/lib/format'
import {
  DEFAULT_PLAYBACK_RATE,
  PLAYBACK_RATES,
  adjustVolume,
  seekBy,
  seekTo,
  setPlaybackRate,
  setVolume,
  toggleFullscreen,
  toggleMute,
  togglePlayback,
  type FullscreenElementLike,
} from '@/lib/player-actions'
import {
  clearProgress,
  createProgressSaver,
  readProgress,
  resolveStartupPosition,
} from '@/lib/player-progress'
import { handlePlayerShortcut } from '@/lib/player-shortcuts'
import { resolveVideoStatus } from '@/lib/player-status'
import {
  ANONYMOUS_RESUME,
  resolveServerProgressPosition,
  type PlayerResumeInfo,
} from '@/lib/watch-history-resume'
import type { WatchHistorySyncReason } from '@/lib/watch-history-sync'
import {
  readQualityPreference,
  resolveInitialQualityLabel,
  saveQualityPreference,
  type VideoQuality,
} from '@/lib/video-quality'
import { cn } from '@/lib/utils'

interface VideoPlayerProps {
  videoId: number
  videoUrl?: string | null
  posterUrl?: string | null
  durationSec?: number | null
  title?: string | null
  /** 可用清晰度列表，已按后端结果排序；为空时使用 videoUrl 单文件播放 */
  qualities?: VideoQuality[]
  /** 预留 F-11 视频处理状态字段，缺失时按 videoUrl 推导 */
  processingStatus?: string | null
  /** 首次点击播放时触发，用于播放量统计（调用方需自行保证只上报一次） */
  onFirstPlay?: () => void
  /** video 元素挂载/卸载回调，供弹幕层等外部能力读取播放时间 */
  onVideoReady?: (video: HTMLVideoElement | null) => void
  /** 覆盖在视频画面上的附加层（弹幕等），不拦截鼠标事件 */
  children?: ReactNode
  /** 控制栏右侧插槽（弹幕开关等） */
  controlSlot?: ReactNode
  /** 进度恢复策略：登录用户优先服务端历史，匿名用户沿用本地记忆 */
  resumeInfo?: PlayerResumeInfo
  /** 完成本次恢复决策（包括从头播放）后触发，用于开启服务端进度同步 */
  onResumeApplied?: () => void
  /** 播放进度事件，供观看历史同步层节流提交 */
  onProgressEvent?: (
    position: number,
    duration: number,
    reason: WatchHistorySyncReason,
  ) => void
}

interface WebkitVideoElement extends HTMLVideoElement {
  webkitEnterFullscreen?: () => void
}

const CONTROLS_HIDE_DELAY_MS = 3000

const SHORTCUT_HINTS: Array<[string, string]> = [
  ['空格', '播放 / 暂停'],
  ['← / →', '快退 / 快进 5 秒'],
  ['↑ / ↓', '音量 + / -'],
  ['M', '静音切换'],
  ['F', '全屏切换'],
]

export default function VideoPlayer({
  videoId,
  videoUrl,
  posterUrl,
  durationSec,
  title,
  qualities = [],
  processingStatus,
  onFirstPlay,
  onVideoReady,
  children,
  controlSlot,
  resumeInfo = ANONYMOUS_RESUME,
  onResumeApplied,
  onProgressEvent,
}: VideoPlayerProps) {
  const status = resolveVideoStatus({ videoUrl, status: processingStatus })
  const containerRef = useRef<HTMLDivElement>(null)
  const videoRef = useRef<HTMLVideoElement>(null)
  const saverRef = useRef(createProgressSaver())
  const latestProgressRef = useRef({ position: 0, duration: 0 })
  const resumeAfterRetryRef = useRef<number | null>(null)
  const resumeAppliedKeyRef = useRef<string | null>(null)
  const hideTimerRef = useRef<number | null>(null)
  const pendingQualityResumeRef = useRef<{
    time: number
    shouldPlay: boolean
    rate: number
  } | null>(null)

  const [isPlaying, setIsPlaying] = useState(false)
  const [currentTime, setCurrentTime] = useState(0)
  const [duration, setDuration] = useState(durationSec && durationSec > 0 ? durationSec : 0)
  const [bufferedPercent, setBufferedPercent] = useState(0)
  const [buffering, setBuffering] = useState(false)
  const [metadataLoaded, setMetadataLoaded] = useState(false)
  const [volume, setVolumeState] = useState(1)
  const [muted, setMutedState] = useState(false)
  const [rate, setRate] = useState<number>(DEFAULT_PLAYBACK_RATE)
  const [isFullscreen, setIsFullscreen] = useState(false)
  const [sourceError, setSourceError] = useState(false)
  const [controlsVisible, setControlsVisible] = useState(true)
  const [showShortcutHints, setShowShortcutHints] = useState(false)
  const [qualityLabel, setQualityLabel] = useState<string | null>(() =>
    resolveInitialQualityLabel(qualities, readQualityPreference()),
  )

  // 切换视频时彻底重置播放器状态，避免复用上一个视频的进度与速度。
  useEffect(() => {
    setCurrentTime(0)
    setDuration(durationSec && durationSec > 0 ? durationSec : 0)
    setBufferedPercent(0)
    setIsPlaying(false)
    setBuffering(false)
    setMetadataLoaded(false)
    setVolumeState(1)
    setMutedState(false)
    setRate(DEFAULT_PLAYBACK_RATE)
    setSourceError(false)
    setIsFullscreen(false)
    setShowShortcutHints(false)
    resumeAfterRetryRef.current = null
    resumeAppliedKeyRef.current = null
    pendingQualityResumeRef.current = null
    latestProgressRef.current = { position: 0, duration: 0 }
  }, [videoId, videoUrl, durationSec])

  // 清晰度列表到达或变化时按渲染结果校验；不可用时回退到该视频最高可用清晰度。
  const resolvedQualityLabel =
    qualityLabel && qualities.some((quality) => quality.label === qualityLabel)
      ? qualityLabel
      : resolveInitialQualityLabel(qualities)
  const activeQuality =
    qualities.find((quality) => quality.label === resolvedQualityLabel) ?? qualities[0] ?? null
  const activeSource = activeQuality?.url ?? videoUrl ?? null
  const hasQualityOptions = qualities.length > 1

  // 向外部暴露真实 video 元素，弹幕层据此同步播放时间。
  useEffect(() => {
    onVideoReady?.(videoRef.current)
    return () => onVideoReady?.(null)
  }, [onVideoReady, videoUrl, status])

  /**
   * 应用本次进度恢复策略：
   * - 资源错误重试优先回到出错前位置；
   * - 登录用户使用服务端历史，并按实际元数据做安全修正；
   * - 服务端失败或无登录态时使用本地进度；
   * - 登录用户服务端明确无历史时从头播放并清理本地旧进度。
   */
  const applyResume = useCallback(
    (total: number) => {
      const video = videoRef.current
      if (!video) {
        return
      }
      const retryPosition = resumeAfterRetryRef.current
      if (retryPosition != null && Number.isFinite(retryPosition) && retryPosition > 0) {
        resumeAfterRetryRef.current = null
        const next = seekTo(video, retryPosition)
        setCurrentTime(next)
        latestProgressRef.current = { position: next, duration: total }
        onResumeApplied?.()
        return
      }
      if (!resumeInfo.ready) {
        return
      }
      const key = `${videoId}:${resumeInfo.progressSeconds ?? 'none'}:${resumeInfo.fallbackToLocal ? 'local' : 'server'}`
      if (resumeAppliedKeyRef.current === key) {
        return
      }
      resumeAppliedKeyRef.current = key

      if (resumeInfo.progressSeconds != null) {
        const position = resolveServerProgressPosition(
          resumeInfo.progressSeconds,
          total,
          resumeInfo.durationSeconds,
        )
        if (position != null) {
          const next = seekTo(video, position)
          setCurrentTime(next)
          latestProgressRef.current = { position: next, duration: total }
        } else {
          // 进度超出时长或已接近结尾：按规则从头播放，并避免残留旧本地进度。
          clearProgress(videoId)
        }
        onResumeApplied?.()
        return
      }

      if (resumeInfo.fallbackToLocal) {
        const stored = readProgress(videoId)
        const startPosition = resolveStartupPosition({ stored, duration: total })
        if (startPosition === null) {
          if (stored) {
            clearProgress(videoId)
          }
        } else {
          const next = seekTo(video, startPosition)
          setCurrentTime(next)
          latestProgressRef.current = { position: next, duration: total }
        }
      } else {
        clearProgress(videoId)
      }
      onResumeApplied?.()
    },
    [onResumeApplied, resumeInfo, videoId],
  )

  // 若元数据先于服务端历史返回，等恢复策略就绪后再应用，避免提前跳到 0 秒。
  useEffect(() => {
    if (metadataLoaded) {
      applyResume(duration)
    }
  }, [applyResume, duration, metadataLoaded])

  // 卸载、页面隐藏时保存最后进度。
  useEffect(() => {
    const persist = () => {
      const { position, duration: total } = latestProgressRef.current
      saverRef.current.flush(videoId, position, total)
      onProgressEvent?.(position, total, 'leave')
    }
    const handleVisibility = () => {
      if (document.visibilityState === 'hidden') {
        persist()
      }
    }
    window.addEventListener('pagehide', persist)
    document.addEventListener('visibilitychange', handleVisibility)
    return () => {
      window.removeEventListener('pagehide', persist)
      document.removeEventListener('visibilitychange', handleVisibility)
      persist()
    }
  }, [onProgressEvent, videoId])

  useEffect(() => {
    const handleFullscreenChange = () => {
      setIsFullscreen(
        Boolean(document.fullscreenElement || (document as unknown as { webkitFullscreenElement?: unknown }).webkitFullscreenElement),
      )
    }
    document.addEventListener('fullscreenchange', handleFullscreenChange)
    document.addEventListener('webkitfullscreenchange', handleFullscreenChange)
    return () => {
      document.removeEventListener('fullscreenchange', handleFullscreenChange)
      document.removeEventListener('webkitfullscreenchange', handleFullscreenChange)
    }
  }, [])

  // 播放中 3 秒无操作自动隐藏控制栏，暂停时始终显示。
  useEffect(() => {
    if (hideTimerRef.current !== null) {
      window.clearTimeout(hideTimerRef.current)
      hideTimerRef.current = null
    }
    if (!isPlaying || sourceError || status !== 'ready') {
      setControlsVisible(true)
      return
    }
    hideTimerRef.current = window.setTimeout(() => {
      setControlsVisible(false)
    }, CONTROLS_HIDE_DELAY_MS)
    return () => {
      if (hideTimerRef.current !== null) {
        window.clearTimeout(hideTimerRef.current)
        hideTimerRef.current = null
      }
    }
  }, [isPlaying, sourceError, status])

  const showControls = useCallback(() => {
    setControlsVisible(true)
    if (hideTimerRef.current !== null) {
      window.clearTimeout(hideTimerRef.current)
      hideTimerRef.current = null
    }
    if (isPlaying) {
      hideTimerRef.current = window.setTimeout(() => {
        setControlsVisible(false)
      }, CONTROLS_HIDE_DELAY_MS)
    }
  }, [isPlaying])

  const togglePlay = useCallback(() => {
    const video = videoRef.current
    if (!video || status !== 'ready' || sourceError) {
      return
    }
    void Promise.resolve(togglePlayback(video)).catch(() => {
      setSourceError(true)
    })
  }, [status, sourceError])

  const handleToggleMute = useCallback(() => {
    const video = videoRef.current
    if (!video) {
      return
    }
    setMutedState(toggleMute(video))
  }, [])

  const handleToggleFullscreen = useCallback(() => {
    const container = containerRef.current as (HTMLDivElement & FullscreenElementLike) | null
    if (!container) {
      return
    }
    const hasContainerApi =
      typeof container.requestFullscreen === 'function' ||
      typeof container.webkitRequestFullscreen === 'function'
    if (!hasContainerApi) {
      const video = videoRef.current as WebkitVideoElement | null
      video?.webkitEnterFullscreen?.()
      return
    }
    void toggleFullscreen(container, document).catch(() => {
      // 全屏请求可能被浏览器策略拒绝，静默降级
    })
  }, [])

  // 键盘快捷键：输入框聚焦时由 resolvePlayerShortcut 统一忽略。
  useEffect(() => {
    if (status !== 'ready' || sourceError) {
      return
    }
    const listener = (event: KeyboardEvent) => {
      handlePlayerShortcut(event, {
        togglePlay,
        seekBy: (delta) => {
          const video = videoRef.current
          if (!video) {
            return
          }
          const next = seekBy(video, delta)
          setCurrentTime(next)
          latestProgressRef.current = { position: next, duration: video.duration }
          onProgressEvent?.(next, video.duration, 'seek')
        },
        changeVolume: (delta) => {
          const video = videoRef.current
          if (!video) {
            return
          }
          setVolumeState(adjustVolume(video, delta))
          setMutedState(video.muted)
        },
        toggleMute: handleToggleMute,
        toggleFullscreen: handleToggleFullscreen,
      })
    }
    window.addEventListener('keydown', listener)
    return () => window.removeEventListener('keydown', listener)
  }, [status, sourceError, togglePlay, handleToggleMute, handleToggleFullscreen, onProgressEvent])

  const handleLoadedMetadata = () => {
    const video = videoRef.current
    if (!video) {
      return
    }
    const total = Number.isFinite(video.duration) && video.duration > 0 ? video.duration : duration
    setDuration(total)
    setMetadataLoaded(true)
    setBuffering(false)
    const pending = pendingQualityResumeRef.current
    if (pending) {
      // 切换清晰度：恢复播放位置、速度与播放/暂停状态，避免跳回开头。
      pendingQualityResumeRef.current = null
      setRate(setPlaybackRate(video, pending.rate))
      const next = seekTo(video, pending.time)
      setCurrentTime(next)
      latestProgressRef.current = { position: next, duration: total }
      if (pending.shouldPlay) {
        void Promise.resolve(video.play()).catch(() => {
          setSourceError(true)
        })
      }
      return
    }
    applyResume(total)
  }

  const handleTimeUpdate = () => {
    const video = videoRef.current
    if (!video) {
      return
    }
    const position = video.currentTime
    setCurrentTime(position)
    latestProgressRef.current = { position, duration: video.duration }
    saverRef.current.record(videoId, position, video.duration)
    onProgressEvent?.(position, video.duration, 'tick')
  }

  const handleProgress = () => {
    const video = videoRef.current
    if (!video || !video.buffered.length || !video.duration) {
      return
    }
    const end = video.buffered.end(video.buffered.length - 1)
    setBufferedPercent(Math.min(100, (end / video.duration) * 100))
  }

  const handleEnded = () => {
    const video = videoRef.current
    setIsPlaying(false)
    setBuffering(false)
    setCurrentTime(video?.duration ?? 0)
    latestProgressRef.current = { position: 0, duration: video?.duration ?? 0 }
    saverRef.current.clear(videoId)
    if (video) {
      onProgressEvent?.(video.duration, video.duration, 'ended')
    }
  }

  const handleRetry = () => {
    const video = videoRef.current
    if (!video) {
      return
    }
    resumeAfterRetryRef.current = currentTime
    setSourceError(false)
    setBuffering(true)
    setMetadataLoaded(false)
    if (activeSource) {
      video.src = activeSource
    }
    video.load()
  }

  const handleQualityChange = (label: string) => {
    const video = videoRef.current
    if (!video || label === resolvedQualityLabel) {
      return
    }
    const target = qualities.find((quality) => quality.label === label)
    if (!target) {
      return
    }
    // 记录切换前的播放状态，加载新清晰度后恢复，避免跳回开头或意外暂停。
    pendingQualityResumeRef.current = {
      time: video.currentTime,
      shouldPlay: !video.paused,
      rate: video.playbackRate,
    }
    saveQualityPreference(label)
    setSourceError(false)
    setBuffering(true)
    setQualityLabel(label)
  }

  const handleSeek = (value: number) => {
    const video = videoRef.current
    if (!video) {
      return
    }
    const next = seekTo(video, value)
    setCurrentTime(next)
    latestProgressRef.current = { position: next, duration: video.duration }
    onProgressEvent?.(next, video.duration, 'seek')
  }

  const handleVolumeChange = (value: number) => {
    const video = videoRef.current
    if (!video) {
      return
    }
    setVolumeState(setVolume(video, value))
    setMutedState(video.muted)
  }

  const handleRateChange = (value: string) => {
    const video = videoRef.current
    if (!video) {
      return
    }
    setRate(setPlaybackRate(video, Number(value)))
  }

  const volumeIcon =
    muted || volume === 0 ? <VolumeX /> : volume < 0.5 ? <Volume1 /> : <Volume2 />
  const progressPercent = duration > 0 ? (currentTime / duration) * 100 : 0
  const controlsHidden = isPlaying && !controlsVisible
  const showCenterPlay = status === 'ready' && metadataLoaded && !sourceError && !isPlaying

  return (
    <div
      ref={containerRef}
      data-video-player
      className="relative aspect-video w-full overflow-hidden bg-black [&:fullscreen]:aspect-auto [&:fullscreen]:h-full [&:fullscreen]:w-full"
      onPointerMove={showControls}
      onPointerLeave={() => {
        if (isPlaying) {
          setControlsVisible(false)
        }
      }}
      aria-label={title ? `${title} 播放器` : '视频播放器'}
    >
      {status === 'ready' ? (
        <video
          ref={videoRef}
          src={activeSource ?? undefined}
          poster={posterUrl ?? undefined}
          preload="metadata"
          playsInline
          className="h-full w-full object-contain"
          onClick={togglePlay}
          onLoadedMetadata={handleLoadedMetadata}
          onTimeUpdate={handleTimeUpdate}
          onProgress={handleProgress}
          onPlay={() => {
            setIsPlaying(true)
            setBuffering(false)
            onFirstPlay?.()
          }}
          onPause={() => {
            setIsPlaying(false)
            setBuffering(false)
            const video = videoRef.current
            if (video) {
              saverRef.current.flush(videoId, video.currentTime, video.duration)
              onProgressEvent?.(video.currentTime, video.duration, 'pause')
            }
          }}
          onWaiting={() => setBuffering(true)}
          onPlaying={() => setBuffering(false)}
          onCanPlay={() => setBuffering(false)}
          onEnded={handleEnded}
          onError={() => {
            setSourceError(true)
            setBuffering(false)
          }}
        />
      ) : (
        <div className="h-full w-full bg-black" />
      )}

      {children ? (
        <div className="pointer-events-none absolute inset-0 z-[1]">{children}</div>
      ) : null}

      {status === 'processing' ? (
        <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 bg-black/80 px-6 text-center text-white">
          <LoaderCircle className="size-7 animate-spin" aria-hidden />
          <p className="text-sm font-medium">视频处理中，请稍候</p>
          <p className="text-xs text-white/70">处理完成后即可播放，稍后刷新页面查看</p>
        </div>
      ) : null}

      {status === 'failed' ? (
        <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 bg-black/80 px-6 text-center text-white">
          <AlertTriangle className="size-7 text-amber-400" aria-hidden />
          <p className="text-sm font-medium">视频处理失败</p>
          <p className="text-xs text-white/70">该视频暂时无法播放，请稍后重试或联系 UP 主</p>
        </div>
      ) : null}

      {status === 'ready' && sourceError ? (
        <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 bg-black/85 px-6 text-center text-white">
          <AlertCircle className="size-7 text-destructive" aria-hidden />
          <p className="text-sm font-medium">视频加载失败</p>
          <p className="text-xs text-white/70">播放资源暂时不可用，请检查网络后重试</p>
          <Button variant="secondary" size="sm" onClick={handleRetry}>
            <RotateCcw /> 重试
          </Button>
        </div>
      ) : null}

      {status === 'ready' && !sourceError && (!metadataLoaded || buffering) ? (
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center">
          <LoaderCircle className="size-8 animate-spin text-white" aria-label={metadataLoaded ? '缓冲中' : '加载中'} />
        </div>
      ) : null}

      {showCenterPlay && !buffering ? (
        <Button
          type="button"
          size="icon-lg"
          aria-label="播放"
          onClick={(event) => {
            event.stopPropagation()
            togglePlay()
          }}
          className="absolute top-1/2 left-1/2 z-20 size-14 -translate-x-1/2 -translate-y-1/2 rounded-full bg-black/55 text-white backdrop-blur hover:bg-black/70 [&_svg]:size-7"
        >
          <Play className="fill-current" />
        </Button>
      ) : null}

      {status === 'ready' && !sourceError ? (
        <div
          className={cn(
            'absolute inset-x-0 bottom-0 z-10 bg-gradient-to-t from-black/85 via-black/45 to-transparent px-2 pt-8 pb-2 text-white transition-opacity duration-200 sm:px-3',
            controlsHidden && 'pointer-events-none',
          )}
          style={{ opacity: controlsHidden ? 0 : 1 }}
        >
          <div className="relative mb-1">
            <div className="pointer-events-none absolute top-1/2 right-0 left-0 h-1 -translate-y-1/2 overflow-hidden rounded-full bg-white/25">
              <div className="h-full bg-white/35" style={{ width: `${bufferedPercent}%` }} />
              <div className="absolute inset-y-0 left-0 bg-white" style={{ width: `${progressPercent}%` }} />
            </div>
            <input
              type="range"
              min={0}
              max={duration > 0 ? duration : 0}
              step={0.1}
              value={Math.min(currentTime, duration || 0)}
              aria-label="播放进度"
              onChange={(event) => handleSeek(Number(event.target.value))}
              className="relative z-10 h-4 w-full cursor-pointer appearance-none bg-transparent accent-white [&::-moz-range-thumb]:size-3 [&::-moz-range-thumb]:appearance-none [&::-moz-range-thumb]:rounded-full [&::-moz-range-thumb]:border-0 [&::-moz-range-thumb]:bg-white [&::-webkit-slider-thumb]:size-3 [&::-webkit-slider-thumb]:appearance-none [&::-webkit-slider-thumb]:rounded-full [&::-webkit-slider-thumb]:bg-white"
            />
          </div>

          <div className="flex items-center gap-1 sm:gap-2">
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={isPlaying ? '暂停' : '播放'}
              onClick={togglePlay}
              className="text-white hover:bg-white/15 hover:text-white"
            >
              {isPlaying ? <Pause className="fill-current" /> : <Play className="fill-current" />}
            </Button>

            <span className="text-[11px] whitespace-nowrap tabular-nums text-white/90 sm:text-xs">
              {formatDuration(currentTime)} / {formatDuration(duration)}
            </span>

            <div className="ml-1 flex items-center gap-1">
              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label={muted ? '取消静音' : '静音'}
                aria-pressed={muted}
                onClick={handleToggleMute}
                className="text-white hover:bg-white/15 hover:text-white"
              >
                {volumeIcon}
              </Button>
              <input
                type="range"
                min={0}
                max={1}
                step={0.05}
                value={muted ? 0 : volume}
                aria-label="音量"
                onChange={(event) => handleVolumeChange(Number(event.target.value))}
                className="hidden h-1 w-16 cursor-pointer accent-white sm:block"
              />
            </div>

            <div className="ml-auto flex items-center gap-1">
              {controlSlot}

              {hasQualityOptions ? (
                <Select value={resolvedQualityLabel ?? undefined} onValueChange={handleQualityChange}>
                  <SelectTrigger
                    size="sm"
                    aria-label="清晰度"
                    className="h-7 w-[4.25rem] border-white/25 bg-black/30 text-xs text-white hover:bg-black/50"
                  >
                    <SelectValue placeholder="清晰度" />
                  </SelectTrigger>
                  <SelectContent>
                    {qualities.map((quality) => (
                      <SelectItem key={quality.label} value={quality.label}>
                        {quality.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              ) : null}

              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label="快捷键说明"
                aria-expanded={showShortcutHints}
                onClick={() => setShowShortcutHints((value) => !value)}
                className="text-white hover:bg-white/15 hover:text-white"
              >
                <Keyboard />
              </Button>

              <Select value={String(rate)} onValueChange={handleRateChange}>
                <SelectTrigger
                  size="sm"
                  aria-label="播放速度"
                  className="h-7 w-16 border-white/25 bg-black/30 text-xs text-white hover:bg-black/50"
                >
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {PLAYBACK_RATES.map((value) => (
                    <SelectItem key={value} value={String(value)}>
                      {value}x
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>

              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label={isFullscreen ? '退出全屏' : '全屏'}
                onClick={handleToggleFullscreen}
                className="text-white hover:bg-white/15 hover:text-white"
              >
                {isFullscreen ? <Minimize /> : <Maximize />}
              </Button>
            </div>
          </div>
        </div>
      ) : null}

      {showShortcutHints ? (
        <div
          role="dialog"
          aria-label="播放器快捷键说明"
          className="absolute right-2 bottom-16 z-20 w-52 rounded-lg bg-black/85 p-3 text-xs text-white shadow-lg"
        >
          <p className="mb-2 font-medium">快捷键</p>
          <ul className="space-y-1">
            {SHORTCUT_HINTS.map(([keys, description]) => (
              <li key={keys} className="flex items-center justify-between gap-2">
                <span className="rounded bg-white/15 px-1.5 py-0.5 font-mono text-[11px]">{keys}</span>
                <span className="text-white/80">{description}</span>
              </li>
            ))}
          </ul>
        </div>
      ) : null}
    </div>
  )
}
