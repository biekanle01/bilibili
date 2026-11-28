import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { Heart } from 'lucide-react'
import {
  getGetVideoLikeStatusQueryKey,
  useGetVideoLikeStatus,
  useLikeVideo,
  useUnlikeVideo,
} from '@/api/generated/like/like'
import type { LikeStatusVO } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { formatPlayCount } from '@/lib/format'
import { cn } from '@/lib/utils'

/**
 * 视频点赞按钮：未登录点击跳转登录并回跳当前详情页，登录后可点赞/取消点赞。
 */
export default function VideoLikeButton({ videoId }: { videoId: number }) {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const [error, setError] = useState<string | null>(null)

  const { data, isPending } = useGetVideoLikeStatus(videoId, {
    query: { staleTime: 30_000 },
  })
  const like = useLikeVideo()
  const unlike = useUnlikeVideo()

  const liked = data?.liked ?? false
  const likeCount = data?.likeCount ?? 0
  const mutating = like.isPending || unlike.isPending
  const queryKey = getGetVideoLikeStatusQueryKey(videoId)
  const loginPath = `/login?redirect=${encodeURIComponent(location.pathname + location.search)}`

  const handleClick = () => {
    if (status === 'RESTORING' || mutating) {
      return
    }
    if (status === 'ANONYMOUS') {
      navigate(loginPath)
      return
    }
    setError(null)
    const options = {
      onSuccess: (result: LikeStatusVO) => {
        queryClient.setQueryData(queryKey, result)
      },
      onError: (mutationError: unknown) => {
        if (mutationError instanceof ApiError && mutationError.code === 40101) {
          navigate(loginPath)
          return
        }
        setError(mutationError instanceof ApiError ? mutationError.message : '操作失败，请稍后重试')
      },
    }
    if (liked) {
      unlike.mutate({ videoId }, options)
    } else {
      like.mutate({ videoId }, options)
    }
  }

  return (
    <div className="space-y-1">
      <Button
        type="button"
        variant="outline"
        size="sm"
        aria-pressed={liked}
        aria-label={liked ? '取消点赞' : '点赞'}
        disabled={mutating || status === 'RESTORING'}
        onClick={handleClick}
        className={cn(liked && 'border-destructive/40 text-destructive')}
      >
        <Heart className={cn('h-3.5 w-3.5', liked && 'fill-destructive text-destructive')} />
        {liked ? '已点赞' : '点赞'}
        <span className="text-xs text-muted-foreground">
          {isPending ? '…' : formatPlayCount(likeCount)}
        </span>
      </Button>
      {error ? <p className="text-xs text-destructive">{error}</p> : null}
    </div>
  )
}
