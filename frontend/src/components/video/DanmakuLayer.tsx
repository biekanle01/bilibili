import { useEffect, useRef } from 'react'
import type { DanmakuVO } from '@/api/generated/model'
import { useDanmakuSettings } from '@/contexts/DanmakuSettingsContext'
import { DanmakuRenderer } from '@/lib/danmaku-renderer'

interface DanmakuLayerProps {
  video: HTMLVideoElement | null
  comments: DanmakuVO[]
}

/**
 * 弹幕画面层：只负责挂载/销毁 danmu.js 适配器并同步数据与设置。
 */
export default function DanmakuLayer({ video, comments }: DanmakuLayerProps) {
  const containerRef = useRef<HTMLDivElement>(null)
  const rendererRef = useRef<DanmakuRenderer | null>(null)
  const commentsRef = useRef<DanmakuVO[]>(comments)
  const { settings } = useDanmakuSettings()

  useEffect(() => {
    const container = containerRef.current
    if (!video || !container) {
      return
    }

    const renderer = new DanmakuRenderer({ container, video })
    renderer.init(settings)
    renderer.sync(commentsRef.current)
    rendererRef.current = renderer

    const handlePlay = () => renderer.play()
    const handlePause = () => renderer.pause()
    const handleRateChange = () => renderer.setPlayRate(video.playbackRate)
    const handleSeeking = () => renderer.clear()
    const handleSeeked = () => renderer.sync(commentsRef.current, true)
    const handleEnded = () => renderer.clear()

    video.addEventListener('play', handlePlay)
    video.addEventListener('pause', handlePause)
    video.addEventListener('ratechange', handleRateChange)
    video.addEventListener('seeking', handleSeeking)
    video.addEventListener('seeked', handleSeeked)
    video.addEventListener('ended', handleEnded)

    return () => {
      video.removeEventListener('play', handlePlay)
      video.removeEventListener('pause', handlePause)
      video.removeEventListener('ratechange', handleRateChange)
      video.removeEventListener('seeking', handleSeeking)
      video.removeEventListener('seeked', handleSeeked)
      video.removeEventListener('ended', handleEnded)
      renderer.destroy()
      rendererRef.current = null
    }
    // settings 通过独立 effect 同步，避免重建第三方引擎
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [video])

  useEffect(() => {
    commentsRef.current = comments
    rendererRef.current?.sync(comments)
  }, [comments])

  useEffect(() => {
    rendererRef.current?.updateSettings(settings)
  }, [settings])

  return (
    <div
      ref={containerRef}
      aria-hidden="true"
      data-danmaku-layer
      className="pointer-events-none absolute inset-x-0 top-0 bottom-11 z-[1] overflow-hidden sm:bottom-14"
    />
  )
}
