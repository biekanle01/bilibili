import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, ArrowLeft, RotateCcw, UserRound } from 'lucide-react'
import {
  getGetVideoQueryKey,
  useGetVideo,
  useGetVideoProcessingStatus,
  useIncrementVideoPlayCount,
} from '@/api/generated/video/video'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import CommentSection from '@/components/video/CommentSection'
import DanmakuComposer from '@/components/video/DanmakuComposer'
import DanmakuControls from '@/components/video/DanmakuControls'
import DanmakuLayer from '@/components/video/DanmakuLayer'
import VideoFavoriteButton from '@/components/video/VideoFavoriteButton'
import VideoLikeButton from '@/components/video/VideoLikeButton'
import VideoPlayer from '@/components/video/VideoPlayer'
import { DanmakuSettingsProvider } from '@/contexts/DanmakuSettingsContext'
import { useDanmakuData } from '@/hooks/useDanmakuData'
import { useWatchHistorySync } from '@/hooks/useWatchHistorySync'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { ApiError } from '@/lib/axios'
import { formatDateTime, formatDuration, formatPlayCount } from '@/lib/format'
import { createOnceGuard } from '@/lib/play-count'
import type { VideoQuality } from '@/lib/video-quality'

export default function VideoDetailPage() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const numericId = Number(id)
  const hasValidId = Number.isInteger(numericId) && numericId > 0

  const { data, isPending, isError, error, refetch } = useGetVideo(numericId, {
    query: { enabled: hasValidId, staleTime: 30_000 },
  })
  const detailNotFound =
    error instanceof ApiError && (error.code === 40401 || error.status === 404)

  // F-11：未完成处理的视频详情返回 404，通过处理状态接口区分「处理中」与「不存在」。
  const {
    data: processingData,
    isPending: isProcessingPending,
    isError: isProcessingError,
    error: processingError,
    refetch: refetchProcessing,
  } = useGetVideoProcessingStatus(numericId, {
    query: {
      enabled: hasValidId && detailNotFound,
      staleTime: 0,
      refetchInterval: (query) => {
        const current = query.state.data?.status
        return current === 'PENDING' || current === 'PROCESSING' || current === 'FAILED'
          ? 3000
          : false
      },
    },
  })

  const serverProcessingStatus = processingData?.status?.toUpperCase() ?? null
  const processingFailed = serverProcessingStatus === 'FAILED'
  const processingInProgress =
    serverProcessingStatus === 'PENDING' || serverProcessingStatus === 'PROCESSING'
  const statusNotFound =
    detailNotFound &&
    isProcessingError &&
    processingError instanceof ApiError &&
    (processingError.code === 40401 || processingError.status === 404)

  const increment = useIncrementVideoPlayCount()
  const playGuardRef = useRef(createOnceGuard())
  const [videoElement, setVideoElement] = useState<HTMLVideoElement | null>(null)
  const danmaku = useDanmakuData(numericId, videoElement)
  const watchHistory = useWatchHistorySync(numericId)

  // 切换到另一个视频时重置播放量上报守卫，保证新视频仍能统计一次。
  useEffect(() => {
    playGuardRef.current = createOnceGuard()
  }, [numericId])

  // 处理完成后刷新详情，自动从等待态切换到播放器。
  useEffect(() => {
    if (detailNotFound && serverProcessingStatus === 'COMPLETED') {
      void refetch()
    }
  }, [detailNotFound, serverProcessingStatus, refetch])

  const handlePlay = () => {
    if (!playGuardRef.current()) {
      return
    }
    increment.mutate(
      { id: numericId },
      {
        onSuccess: () => {
          void queryClient.invalidateQueries({ queryKey: getGetVideoQueryKey(numericId) })
        },
      },
    )
  }

  const notFoundView = (
    <div className="flex min-h-[50vh] flex-col items-center justify-center gap-4 text-center">
      <p className="text-lg font-semibold">视频不存在或已删除</p>
      <p className="text-sm text-muted-foreground">该视频可能已被 UP 主删除，或者链接有误。</p>
      <Button asChild>
        <Link to="/">返回首页</Link>
      </Button>
    </div>
  )

  if (!hasValidId || statusNotFound) {
    return notFoundView
  }

  if (detailNotFound) {
    if (isProcessingPending || serverProcessingStatus === 'COMPLETED') {
      return (
        <div className="space-y-4">
          <Skeleton className="aspect-video w-full" />
          <Skeleton className="h-6 w-2/3" />
          <Skeleton className="h-4 w-1/3" />
        </div>
      )
    }

    if (isProcessingError) {
      return (
        <div className="space-y-4">
          <Button variant="ghost" size="sm" onClick={() => navigate('/')}>
            <ArrowLeft /> 返回首页
          </Button>
          <Alert variant="destructive">
            <AlertCircle />
            <AlertTitle>视频处理状态查询失败</AlertTitle>
            <AlertDescription className="flex flex-col gap-3">
              <span>
                {processingError instanceof ApiError
                  ? processingError.message
                  : '网络异常，请稍后重试'}
              </span>
              <Button
                variant="outline"
                size="sm"
                className="w-fit"
                onClick={() => {
                  void refetchProcessing()
                  void refetch()
                }}
              >
                <RotateCcw /> 重试
              </Button>
            </AlertDescription>
          </Alert>
        </div>
      )
    }

    return (
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={() => navigate('/')}>
          <ArrowLeft /> 返回首页
        </Button>

        <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_300px]">
          <div className="space-y-4">
            <VideoPlayer
              key={numericId}
              videoId={numericId}
              videoUrl={null}
              durationSec={0}
              processingStatus={serverProcessingStatus}
            />
            <div>
              <h1 className="text-xl leading-snug font-semibold">
                {processingFailed ? '视频处理失败' : '视频处理中'}
              </h1>
              <p className="mt-2 text-sm leading-relaxed text-muted-foreground">
                {processingFailed
                  ? '该视频暂时无法播放，系统可能仍在自动重试，请稍后再试或联系 UP 主。'
                  : '视频已上传，正在转码并生成封面；处理完成后页面会自动刷新，无需手动操作。'}
              </p>
              <Button
                variant="outline"
                size="sm"
                className="mt-3"
                onClick={() => {
                  void refetchProcessing()
                  void refetch()
                }}
              >
                <RotateCcw /> 重新查询
              </Button>
            </div>
          </div>

          <aside className="h-fit border border-border p-4">
            <p className="text-xs text-muted-foreground">处理状态</p>
            <p className="mt-1 text-2xl font-semibold">
              {processingFailed ? '处理失败' : processingInProgress ? '处理中' : '等待处理'}
            </p>
            <div className="mt-4 border-t border-border pt-4 text-xs text-muted-foreground">
              <p>处理完成后即可播放</p>
            </div>
          </aside>
        </div>
      </div>
    )
  }

  if (isPending) {
    return (
      <div className="space-y-4">
        <Skeleton className="aspect-video w-full" />
        <Skeleton className="h-6 w-2/3" />
        <Skeleton className="h-4 w-1/3" />
      </div>
    )
  }

  if (isError || !data) {
    return (
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={() => navigate('/')}>
          <ArrowLeft /> 返回首页
        </Button>
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>视频详情加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw /> 重试
            </Button>
          </AlertDescription>
        </Alert>
      </div>
    )
  }

  return (
    <DanmakuSettingsProvider>
      <div className="space-y-4">
        <Button variant="ghost" size="sm" onClick={() => navigate('/')}>
          <ArrowLeft /> 返回首页
        </Button>

        <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_300px]">
          <div className="space-y-4">
            <VideoPlayer
              key={numericId}
              videoId={numericId}
              videoUrl={data.videoUrl}
              posterUrl={data.coverUrl}
              durationSec={data.durationSec}
              title={data.title}
              qualities={(data as { qualities?: VideoQuality[] }).qualities ?? []}
              processingStatus={serverProcessingStatus}
              onFirstPlay={handlePlay}
              onVideoReady={setVideoElement}
              resumeInfo={watchHistory.resume}
              onResumeApplied={watchHistory.markResumeApplied}
              onProgressEvent={watchHistory.reportProgress}
              controlSlot={
                <DanmakuControls
                  comments={danmaku.comments}
                  onDelete={danmaku.deleteDanmaku}
                  onReport={danmaku.reportDanmaku}
                />
              }
            >
              <DanmakuLayer video={videoElement} comments={danmaku.comments} />
            </VideoPlayer>

            <DanmakuComposer
              video={videoElement}
              currentTimeSec={danmaku.currentTimeSec}
              isSending={danmaku.isSending}
              sendDanmaku={danmaku.sendDanmaku}
            />

            <div>
              <h1 className="text-xl leading-snug font-semibold">{data.title ?? '未命名视频'}</h1>
              <div className="mt-2 flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
                <span className="flex items-center gap-1">
                  <UserRound className="h-3.5 w-3.5" />
                  {data.userId ? (
                    <Link to={`/space/${data.userId}`} className="hover:text-primary">
                      {data.upName ?? '未知 UP 主'}
                    </Link>
                  ) : (
                    data.upName ?? '未知 UP 主'
                  )}
                </span>
                <span>·</span>
                <span>{formatPlayCount(data.playCount ?? 0)} 播放</span>
                <span>·</span>
                <span>{formatDateTime(data.createdAt ?? '')}</span>
              </div>
              <div className="mt-3 flex flex-wrap items-start gap-3">
                <VideoLikeButton videoId={numericId} />
                <VideoFavoriteButton videoId={numericId} />
              </div>
            </div>

            <details open className="border-t border-border pt-3">
              <summary className="cursor-pointer text-sm font-medium">简介</summary>
              <p className="mt-2 max-h-40 overflow-y-auto text-sm leading-relaxed whitespace-pre-line text-muted-foreground">
                {data.description?.trim() ? data.description : '暂无简介'}
              </p>
            </details>
          </div>

          <aside className="h-fit border border-border p-4">
            <p className="text-xs text-muted-foreground">播放量</p>
            <p className="mt-1 text-2xl font-semibold">{formatPlayCount(data.playCount ?? 0)}</p>
            <div className="mt-4 space-y-1 border-t border-border pt-4 text-xs text-muted-foreground">
              <p>视频时长：{formatDuration(data.durationSec ?? 0)}</p>
              <p>发布时间：{formatDateTime(data.createdAt ?? '')}</p>
            </div>
          </aside>
        </div>

        <div className="border-t border-border pt-6">
          <CommentSection videoId={numericId} />
        </div>
      </div>
    </DanmakuSettingsProvider>
  )
}
