import { useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, ArrowLeft, RotateCcw, UserRound } from 'lucide-react'
import {
  getGetVideoQueryKey,
  useGetVideo,
  useIncrementVideoPlayCount,
} from '@/api/generated/video/video'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import CommentSection from '@/components/video/CommentSection'
import VideoFavoriteButton from '@/components/video/VideoFavoriteButton'
import VideoLikeButton from '@/components/video/VideoLikeButton'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { ApiError } from '@/lib/axios'
import { formatDateTime, formatDuration, formatPlayCount } from '@/lib/format'

export default function VideoDetailPage() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const numericId = Number(id)
  const hasValidId = Number.isInteger(numericId) && numericId > 0

  const { data, isPending, isError, error, refetch } = useGetVideo(numericId, {
    query: { enabled: hasValidId, staleTime: 30_000 },
  })
  const increment = useIncrementVideoPlayCount()
  const playedRef = useRef(false)
  const [videoFailed, setVideoFailed] = useState(false)

  const handlePlay = () => {
    if (playedRef.current) {
      return
    }
    playedRef.current = true
    increment.mutate(
      { id: numericId },
      {
        onSuccess: () => {
          void queryClient.invalidateQueries({ queryKey: getGetVideoQueryKey(numericId) })
        },
      },
    )
  }

  const notFound =
    !hasValidId || (error instanceof ApiError && (error.code === 40401 || error.status === 404))

  if (notFound) {
    return (
      <div className="flex min-h-[50vh] flex-col items-center justify-center gap-4 text-center">
        <p className="text-lg font-semibold">视频不存在或已删除</p>
        <p className="text-sm text-muted-foreground">该视频可能已被 UP 主删除，或者链接有误。</p>
        <Button asChild>
          <Link to="/">返回首页</Link>
        </Button>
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
    <div className="space-y-4">
      <Button variant="ghost" size="sm" onClick={() => navigate('/')}>
        <ArrowLeft /> 返回首页
      </Button>

      <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_300px]">
        <div className="space-y-4">
          <div className="relative aspect-video w-full bg-black">
            <video
              controls
              preload="metadata"
              src={data.videoUrl}
              className="h-full w-full"
              onPlay={handlePlay}
              onError={() => setVideoFailed(true)}
            />
            {videoFailed ? (
              <div className="absolute inset-0 flex items-center justify-center bg-black/85 px-4 text-center text-sm text-white">
                视频加载失败，请稍后重试
              </div>
            ) : null}
          </div>

          <div>
            <h1 className="text-xl leading-snug font-semibold">{data.title ?? '未命名视频'}</h1>
            <div className="mt-2 flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
              <span className="flex items-center gap-1">
                <UserRound className="h-3.5 w-3.5" />
                {data.upName ?? '未知 UP 主'}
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
  )
}
