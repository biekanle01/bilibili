import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, Bookmark, RotateCcw } from 'lucide-react'
import {
  getGetVideoFavoriteStatusQueryKey,
  getListMyFavoritesQueryKey,
  useListMyFavorites,
  useUnfavoriteVideo,
} from '@/api/generated/favorite/favorite'
import VideoCard from '@/components/video/VideoCard'
import VideoGridSkeleton from '@/components/video/VideoGridSkeleton'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import {
  Pagination,
  PaginationContent,
  PaginationItem,
  PaginationLink,
  PaginationNext,
  PaginationPrevious,
} from '@/components/ui/pagination'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import {
  FAVORITE_PAGE_SIZE,
  favoriteLoginPath,
  parseFavoritePage,
} from '@/lib/favorite-state'

export default function FavoritesPage() {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseFavoritePage(searchParams.get('page'))
  const [actionError, setActionError] = useState<string | null>(null)

  const { data, isPending, isError, error, refetch } = useListMyFavorites(
    { page, size: FAVORITE_PAGE_SIZE },
    { query: { enabled: status === 'AUTHENTICATED', staleTime: 15_000 } },
  )
  const unfavorite = useUnfavoriteVideo()

  useEffect(() => {
    if (status !== 'ANONYMOUS') {
      restoringSeenRef.current = true
      return
    }
    if (getToken() && !restoringSeenRef.current) {
      return
    }
    navigate(favoriteLoginPath(location.pathname, location.search), { replace: true })
  }, [status, location.pathname, location.search, navigate])

  const total = data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / FAVORITE_PAGE_SIZE))
  const videos = data?.list ?? []

  const pageNumbers = useMemo(() => {
    const numbers: number[] = []
    const start = Math.max(1, Math.min(page - 2, totalPages - 4))
    const end = Math.min(totalPages, start + 4)
    for (let current = start; current <= end; current += 1) {
      numbers.push(current)
    }
    return numbers
  }, [page, totalPages])

  const goToPage = (target: number) => {
    const next = Math.min(Math.max(target, 1), totalPages)
    setSearchParams(next === 1 ? {} : { page: String(next) })
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const handleRemove = (videoId: string | undefined) => {
    if (!videoId || unfavorite.isPending) {
      return
    }
    const numericId = Number(videoId)
    if (!Number.isInteger(numericId) || numericId <= 0) {
      return
    }
    setActionError(null)
    unfavorite.mutate(
      { videoId: numericId },
      {
        onSuccess: () => {
          void queryClient.invalidateQueries({ queryKey: getListMyFavoritesQueryKey() })
          void queryClient.invalidateQueries({
            queryKey: getGetVideoFavoriteStatusQueryKey(numericId),
          })
        },
        onError: (mutationError) => {
          setActionError(
            mutationError instanceof ApiError ? mutationError.message : '取消收藏失败，请稍后重试',
          )
        },
      },
    )
  }

  if (status === 'RESTORING' || status === 'ANONYMOUS' || (status === 'AUTHENTICATED' && isPending)) {
    return (
      <div className="space-y-6">
        <div className="space-y-2">
          <div className="h-7 w-32 animate-pulse bg-muted" aria-hidden="true" />
          <div className="h-4 w-48 animate-pulse bg-muted" aria-hidden="true" />
        </div>
        <VideoGridSkeleton />
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex items-end justify-between border-b border-border pb-3">
        <h1 className="flex items-center gap-2 text-xl font-semibold">
          <Bookmark className="h-5 w-5" />
          我的收藏
        </h1>
        <span className="text-xs text-muted-foreground">共 {total} 个视频</span>
      </div>

      {actionError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>操作失败</AlertTitle>
          <AlertDescription>{actionError}</AlertDescription>
        </Alert>
      ) : null}

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>收藏列表加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw /> 重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && videos.length === 0 ? (
        <Alert>
          <AlertTitle>还没有收藏视频</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>在视频详情页点击收藏，喜欢的视频会出现在这里。</span>
            <Button asChild variant="outline" size="sm" className="w-fit">
              <Link to="/">去逛逛</Link>
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && videos.length > 0 ? (
        <div className="grid grid-cols-2 gap-x-4 gap-y-6 lg:grid-cols-4">
          {videos.map((video, index) => (
            <div key={video.id ?? index} className="space-y-1">
              <VideoCard video={video} />
              <Button
                type="button"
                variant="ghost"
                size="xs"
                className="text-muted-foreground"
                disabled={unfavorite.isPending}
                onClick={() => handleRemove(video.id)}
              >
                取消收藏
              </Button>
            </div>
          ))}
        </div>
      ) : null}

      {!isError && totalPages > 1 ? (
        <Pagination>
          <PaginationContent>
            <PaginationItem>
              <PaginationPrevious
                href="#"
                text="上一页"
                aria-disabled={page <= 1}
                className={page <= 1 ? 'pointer-events-none opacity-50' : undefined}
                onClick={(event) => {
                  event.preventDefault()
                  if (page > 1) goToPage(page - 1)
                }}
              />
            </PaginationItem>
            {pageNumbers.map((number) => (
              <PaginationItem key={number}>
                <PaginationLink
                  href="#"
                  isActive={number === page}
                  onClick={(event) => {
                    event.preventDefault()
                    goToPage(number)
                  }}
                >
                  {number}
                </PaginationLink>
              </PaginationItem>
            ))}
            <PaginationItem>
              <PaginationNext
                href="#"
                text="下一页"
                aria-disabled={page >= totalPages}
                className={page >= totalPages ? 'pointer-events-none opacity-50' : undefined}
                onClick={(event) => {
                  event.preventDefault()
                  if (page < totalPages) goToPage(page + 1)
                }}
              />
            </PaginationItem>
          </PaginationContent>
        </Pagination>
      ) : null}
    </div>
  )
}
