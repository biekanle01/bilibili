import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { Bookmark, Check, ChevronDown } from 'lucide-react'
import {
  getGetVideoFavoriteStatusQueryKey,
  getListMyFavoritesQueryKey,
  useFavoriteVideo,
  useGetVideoFavoriteStatus,
  useMoveFavoriteVideo,
  useUnfavoriteVideo,
} from '@/api/generated/favorite/favorite'
import { useListFavoriteFolders } from '@/api/generated/favorite-folder/favorite-folder'
import type { FavoriteStatusVO } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { favoriteLoginPath, toggleFavoriteState } from '@/lib/favorite-state'
import { formatPlayCount } from '@/lib/format'
import { cn } from '@/lib/utils'

/**
 * 视频收藏按钮：主按钮保持一键收藏/取消；下拉可选择或切换收藏夹。
 */
export default function VideoFavoriteButton({ videoId }: { videoId: number }) {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const [error, setError] = useState<string | null>(null)
  const [folderMenuOpen, setFolderMenuOpen] = useState(false)

  const authenticated = status === 'AUTHENTICATED'
  const { data, isPending } = useGetVideoFavoriteStatus(videoId, {
    query: { staleTime: 30_000 },
  })
  const foldersQuery = useListFavoriteFolders({
    query: { enabled: authenticated, staleTime: 30_000 },
  })
  const favorite = useFavoriteVideo()
  const unfavorite = useUnfavoriteVideo()
  const moveFavorite = useMoveFavoriteVideo()

  const favorited = data?.favorited ?? false
  const favoriteCount = data?.favoriteCount ?? 0
  const currentFolderId = data?.folderId ?? null
  const mutating = favorite.isPending || unfavorite.isPending || moveFavorite.isPending
  const queryKey = getGetVideoFavoriteStatusQueryKey(videoId)
  const loginPath = favoriteLoginPath(location.pathname, location.search)
  const folders = foldersQuery.data ?? []

  const invalidateFavoriteQueries = () => {
    void queryClient.invalidateQueries({ queryKey: getListMyFavoritesQueryKey() })
    void queryClient.invalidateQueries({
      predicate: (query) => {
        const key = query.queryKey[0]
        return typeof key === 'string' && key.startsWith('/users/me/favorite-folders')
      },
    })
  }

  const handleMutationError = (mutationError: unknown) => {
    if (mutationError instanceof ApiError && mutationError.code === 40101) {
      navigate(loginPath)
      return
    }
    setError(mutationError instanceof ApiError ? mutationError.message : '操作失败，请稍后重试')
  }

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
              folderId: previous.folderId,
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
        handleMutationError(mutationError)
      },
      onSuccess: (result: FavoriteStatusVO) => {
        queryClient.setQueryData(queryKey, result)
      },
      onSettled: () => {
        invalidateFavoriteQueries()
      },
    }
    if (target) {
      favorite.mutate(variables, options)
    } else {
      unfavorite.mutate(variables, options)
    }
  }

  const handleSelectFolder = (folderId: string) => {
    if (mutating) {
      return
    }
    const numericFolderId = Number(folderId)
    if (!Number.isInteger(numericFolderId) || numericFolderId <= 0) {
      return
    }
    setError(null)
    setFolderMenuOpen(false)
    const options = {
      onSuccess: (result: FavoriteStatusVO) => {
        queryClient.setQueryData(queryKey, result)
        invalidateFavoriteQueries()
      },
      onError: handleMutationError,
    }
    if (favorited) {
      moveFavorite.mutate(
        { videoId, data: { folderId: numericFolderId } },
        options,
      )
    } else {
      favorite.mutate({ videoId, params: { folderId: numericFolderId } }, options)
    }
  }

  return (
    <div className="space-y-1">
      <div className="flex items-center gap-1">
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
        {authenticated ? (
          <Popover open={folderMenuOpen} onOpenChange={setFolderMenuOpen}>
            <PopoverTrigger asChild>
              <Button
                type="button"
                variant="outline"
                size="icon-sm"
                aria-label="选择收藏夹"
                disabled={mutating}
              >
                <ChevronDown />
              </Button>
            </PopoverTrigger>
            <PopoverContent align="start" className="w-56 p-1">
              <p className="px-2 py-1.5 text-xs text-muted-foreground">
                {favorited ? '移动到收藏夹' : '收藏到收藏夹'}
              </p>
              <div className="flex max-h-64 flex-col overflow-y-auto">
                {folders.map((folder) => (
                  <button
                    key={folder.id}
                    type="button"
                    className="flex items-center justify-between gap-2 px-2 py-1.5 text-left text-sm hover:bg-muted"
                    onClick={() => handleSelectFolder(folder.id)}
                  >
                    <span className="truncate">{folder.name}</span>
                    {folder.id === currentFolderId ? (
                      <Check className="h-3.5 w-3.5 shrink-0 text-primary" />
                    ) : null}
                  </button>
                ))}
                {folders.length === 0 ? (
                  <p className="px-2 py-1.5 text-xs text-muted-foreground">暂无收藏夹</p>
                ) : null}
              </div>
            </PopoverContent>
          </Popover>
        ) : null}
      </div>
      {error ? <p className="text-xs text-destructive">{error}</p> : null}
    </div>
  )
}
