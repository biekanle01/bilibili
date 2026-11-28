import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, History, RotateCcw, Trash2 } from 'lucide-react'
import {
  getListMyWatchHistoryQueryKey,
  useClearMyWatchHistory,
  useDeleteMyWatchHistory,
  useListMyWatchHistory,
} from '@/api/generated/history/history'
import type { PageResultWatchHistoryItemVO } from '@/api/generated/model'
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
import { Progress } from '@/components/ui/progress'
import { Skeleton } from '@/components/ui/skeleton'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import { formatDateTime, formatDuration } from '@/lib/format'
import {
  HISTORY_PAGE_SIZE,
  clearHistoryPage,
  historyLoginPath,
  parseHistoryPage,
  removeHistoryItemFromPage,
} from '@/lib/watch-history-state'

export default function HistoryPage() {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseHistoryPage(searchParams.get('page'))
  const [actionError, setActionError] = useState<string | null>(null)
  const [actionMessage, setActionMessage] = useState<string | null>(null)
  const [confirmingVideoId, setConfirmingVideoId] = useState<string | null>(null)
  const [confirmingClear, setConfirmingClear] = useState(false)

  const { data, isPending, isError, error, refetch } = useListMyWatchHistory(
    { page, size: HISTORY_PAGE_SIZE },
    { query: { enabled: status === 'AUTHENTICATED', staleTime: 0 } },
  )
  const deleteHistory = useDeleteMyWatchHistory()
  const clearHistory = useClearMyWatchHistory()

  useEffect(() => {
    if (status !== 'ANONYMOUS') {
      restoringSeenRef.current = true
      return
    }
    if (getToken() && !restoringSeenRef.current) {
      return
    }
    navigate(historyLoginPath(location.pathname, location.search), { replace: true })
  }, [status, location.pathname, location.search, navigate])

  const total = data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / HISTORY_PAGE_SIZE))
  const items = data?.list ?? []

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

  const resetFeedback = () => {
    setActionError(null)
    setActionMessage(null)
  }

  const isHistoryListQuery = (queryKey: readonly unknown[]) =>
    queryKey[0] === '/users/me/history' && queryKey.length === 2

  const handleDelete = (videoId: string | undefined) => {
    if (!videoId || deleteHistory.isPending) {
      return
    }
    const numericId = Number(videoId)
    if (!Number.isInteger(numericId) || numericId <= 0) {
      return
    }
    resetFeedback()
    deleteHistory.mutate(
      { videoId: numericId },
      {
        onSuccess: () => {
          const remaining = (data?.list ?? []).filter((item) => item.videoId !== videoId).length
          queryClient.setQueryData<PageResultWatchHistoryItemVO>(
            getListMyWatchHistoryQueryKey({ page, size: HISTORY_PAGE_SIZE }),
            (previous) => removeHistoryItemFromPage(previous, videoId),
          )
          setConfirmingVideoId(null)
          setActionMessage('已删除该条观看记录')
          void queryClient.invalidateQueries({
            predicate: (query) => isHistoryListQuery(query.queryKey),
          })
          if (remaining === 0 && page > 1) {
            goToPage(page - 1)
          }
        },
        onError: (mutationError) => {
          setActionError(
            mutationError instanceof ApiError ? mutationError.message : '删除失败，请稍后重试',
          )
        },
      },
    )
  }

  const handleClear = () => {
    if (clearHistory.isPending) {
      return
    }
    resetFeedback()
    clearHistory.mutate(undefined, {
      onSuccess: () => {
        queryClient.removeQueries({
          predicate: (query) => isHistoryListQuery(query.queryKey),
        })
        const cleared = clearHistoryPage(data) ?? {
          list: [],
          page: 1,
          size: HISTORY_PAGE_SIZE,
          total: 0,
          hasMore: false,
        }
        queryClient.setQueryData<PageResultWatchHistoryItemVO>(
          getListMyWatchHistoryQueryKey({ page: 1, size: HISTORY_PAGE_SIZE }),
          { ...cleared, page: 1 },
        )
        setConfirmingClear(false)
        setSearchParams({})
        setActionMessage('已清空观看历史')
      },
      onError: (mutationError) => {
        setActionError(
          mutationError instanceof ApiError ? mutationError.message : '清空失败，请稍后重试',
        )
      },
    })
  }

  if (status === 'RESTORING' || status === 'ANONYMOUS' || (status === 'AUTHENTICATED' && isPending)) {
    return (
      <div className="flex flex-col gap-4">
        <div className="flex flex-col gap-2">
          <Skeleton className="h-7 w-32" />
          <Skeleton className="h-4 w-48" />
        </div>
        {Array.from({ length: 4 }).map((_, index) => (
          <div key={index} className="flex gap-3">
            <Skeleton className="aspect-video w-40 shrink-0" />
            <div className="flex flex-1 flex-col gap-2">
              <Skeleton className="h-5 w-2/3" />
              <Skeleton className="h-4 w-1/3" />
              <Skeleton className="h-4 w-1/4" />
            </div>
          </div>
        ))}
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-6">
      <div className="flex items-end justify-between border-b border-border pb-3">
        <h1 className="flex items-center gap-2 text-xl font-semibold">
          <History className="size-5" />
          观看历史
        </h1>
        <div className="flex items-center gap-3">
          <span className="text-xs text-muted-foreground">共 {total} 条记录</span>
          {total > 0 && !confirmingClear ? (
            <Button
              type="button"
              variant="destructive"
              size="sm"
              onClick={() => {
                resetFeedback()
                setConfirmingClear(true)
              }}
            >
              <Trash2 data-icon="inline-start" />
              清空全部历史
            </Button>
          ) : null}
        </div>
      </div>

      {actionError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>操作失败</AlertTitle>
          <AlertDescription>{actionError}</AlertDescription>
        </Alert>
      ) : null}

      {actionMessage ? (
        <Alert>
          <AlertTitle>{actionMessage}</AlertTitle>
        </Alert>
      ) : null}

      {confirmingClear ? (
        <Alert variant="destructive">
          <AlertTitle>确认清空全部观看历史？</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>该操作会删除当前账号的全部观看记录，且无法恢复。</span>
            <div className="flex items-center gap-2">
              <Button
                type="button"
                variant="destructive"
                size="sm"
                disabled={clearHistory.isPending}
                onClick={handleClear}
              >
                {clearHistory.isPending ? '清空中…' : '确认清空'}
              </Button>
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={clearHistory.isPending}
                onClick={() => setConfirmingClear(false)}
              >
                取消
              </Button>
            </div>
          </AlertDescription>
        </Alert>
      ) : null}

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>观看历史加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && items.length === 0 ? (
        <Alert>
          <AlertTitle>还没有观看记录</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>观看视频后，这里会记录你的播放进度，方便继续观看。</span>
            <Button asChild variant="outline" size="sm" className="w-fit">
              <Link to="/">去逛逛</Link>
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && items.length > 0 ? (
        <ul className="flex flex-col gap-3">
          {items.map((item, index) => {
            const videoId = item.videoId ?? ''
            const duration = item.durationSec ?? 0
            const progress = item.progressSeconds ?? 0
            const percent = duration > 0 ? Math.min(100, (progress / duration) * 100) : 0
            const confirming = confirmingVideoId === videoId

            return (
              <li
                key={item.id ?? index}
                className="flex gap-3 border-b border-border pb-3 last:border-b-0"
              >
                <Link
                  to={`/video/${videoId}`}
                  className="relative aspect-video w-32 shrink-0 overflow-hidden bg-muted sm:w-44"
                  aria-label={`继续观看 ${item.title ?? ''}`}
                >
                  <img
                    src={item.coverUrl ?? ''}
                    alt={item.title ?? '视频封面'}
                    loading="lazy"
                    className="size-full object-cover"
                  />
                </Link>

                <div className="flex min-w-0 flex-1 flex-col gap-1">
                  <Link
                    to={`/video/${videoId}`}
                    className="line-clamp-2 text-sm leading-snug font-medium hover:text-primary sm:text-base"
                  >
                    {item.title ?? '未命名视频'}
                  </Link>
                  <span className="truncate text-xs text-muted-foreground">
                    {item.upName ?? '未知 UP 主'}
                  </span>
                  <span className="text-xs text-muted-foreground">
                    最后观看：{formatDateTime(item.lastWatchedAt ?? '')}
                  </span>
                  <div className="mt-1 flex max-w-md items-center gap-2">
                    <Progress value={percent} aria-label="观看进度" />
                    <span className="shrink-0 text-xs whitespace-nowrap text-muted-foreground tabular-nums">
                      {formatDuration(progress)} / {formatDuration(duration)}
                    </span>
                  </div>
                </div>

                <div className="flex shrink-0 flex-col items-end gap-1">
                  <Button asChild variant="outline" size="sm">
                    <Link to={`/video/${videoId}`}>继续观看</Link>
                  </Button>
                  {confirming ? (
                    <>
                      <Button
                        type="button"
                        variant="destructive"
                        size="xs"
                        disabled={deleteHistory.isPending}
                        onClick={() => handleDelete(videoId)}
                      >
                        确认删除
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="xs"
                        disabled={deleteHistory.isPending}
                        onClick={() => setConfirmingVideoId(null)}
                      >
                        取消
                      </Button>
                    </>
                  ) : (
                    <Button
                      type="button"
                      variant="ghost"
                      size="xs"
                      className="text-muted-foreground"
                      onClick={() => {
                        resetFeedback()
                        setConfirmingVideoId(videoId)
                      }}
                    >
                      删除
                    </Button>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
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
