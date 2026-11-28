import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { Bookmark } from 'lucide-react'
import {
  getGetVideoFavoriteStatusQueryKey,
  getListMyFavoritesQueryKey,
  useFavoriteVideo,
  useGetVideoFavoriteStatus,
  useUnfavoriteVideo,
} from '@/api/generated/favorite/favorite'
import type { FavoriteStatusVO } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { favoriteLoginPath, toggleFavoriteState } from '@/lib/favorite-state'
import { formatPlayCount } from '@/lib/format'
import { cn } from '@/lib/utils'

/**
 * 视频收藏按钮：未登录点击跳转登录并回跳当前详情页，登录后可收藏/取消收藏。
 */
export default function VideoFavoriteButton({ videoId }: { videoId: number }) {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const [error, setError] = useState<string | null>(null)

  const { data, isPending } = useGetVideoFavoriteStatus(videoId, {
    query: { staleTime: 30_000 },
  })
  const favorite = useFavoriteVideo()
  const unfavorite = useUnfavoriteVideo()

  const favorited = data?.favorited ?? false
  const favoriteCount = data?.favoriteCount ?? 0
  const mutating = favorite.isPending || unfavorite.isPending
  const queryKey = getGetVideoFavoriteStatusQueryKey(videoId)
  const loginPath = favoriteLoginPath(location.pathname, location.search)

  const handleClick = () => {
    if (status === 'RESTORING' || mutating) {
      return
    }
    if (status === 'ANONYMOUS') {
      navigate(loginPath)
      return
    }
    setError(null)
    const target = !favorited
    const variables = { videoId }
    const options = {
      onMutate: async () => {
        await queryClient.cancelQueries({ queryKey })
        const previous = queryClient.getQueryData<FavoriteStatusVO>(queryKey)
        const current = previous
          ? {
              favorited: previous.favorited ?? false,
              favoriteCount: previous.favoriteCount ?? 0,
            }
          : undefined
        queryClient.setQueryData(queryKey, toggleFavoriteState(current, target))
        return { previous }
      },
      onError: (mutationError: unknown, _variables: unknown, context: unknown) => {
        const previous = (context as { previous?: FavoriteStatusVO } | undefined)?.previous
        queryClient.setQueryData(queryKey, previous)
        if (mutationError instanceof ApiError && mutationError.code === 40101) {
          navigate(loginPath)
          return
        }
        setError(mutationError instanceof ApiError ? mutationError.message : '操作失败，请稍后重试')
      },
      onSuccess: (result: FavoriteStatusVO) => {
        queryClient.setQueryData(queryKey, result)
      },
      onSettled: () => {
        void queryClient.invalidateQueries({ queryKey: getListMyFavoritesQueryKey() })
      },
    }
    if (target) {
      favorite.mutate(variables, options)
    } else {
      unfavorite.mutate(variables, options)
    }
  }

  return (
    <div className="space-y-1">
      <Button
        type="button"
        variant="outline"
        size="sm"
        aria-pressed={favorited}
        aria-label={favorited ? '取消收藏' : '收藏'}
        disabled={mutating || status === 'RESTORING'}
        onClick={handleClick}
        className={cn(favorited && 'border-primary/50 text-primary')}
      >
        <Bookmark className={cn('h-3.5 w-3.5', favorited && 'fill-primary text-primary')} />
        {favorited ? '已收藏' : '收藏'}
        <span className="text-xs text-muted-foreground">
          {isPending ? '…' : formatPlayCount(favoriteCount)}
        </span>
      </Button>
      {error ? <p className="text-xs text-destructive">{error}</p> : null}
    </div>
  )
}
