import { useMemo } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { keepPreviousData } from '@tanstack/react-query'
import { AlertCircle, RotateCcw, Search } from 'lucide-react'
import { useListVideoCategories } from '@/api/generated/category/category'
import { useListVideos } from '@/api/generated/video/video'
import VideoCard from '@/components/video/VideoCard'
import VideoGridSkeleton from '@/components/video/VideoGridSkeleton'
import CategoryNav from '@/components/video/CategoryNav'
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
import { ApiError } from '@/lib/axios'
import {
  SEARCH_PAGE_SIZE,
  SEARCH_SORT_OPTIONS,
  applySearchCondition,
  buildSearchParams,
  parseSearchState,
  type SearchConditionPatch,
} from '@/lib/search-state'

export default function SearchPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const state = useMemo(() => parseSearchState(searchParams), [searchParams])

  const { data: categories = [] } = useListVideoCategories({
    query: { staleTime: 5 * 60_000 },
  })

  const { data, isPending, isError, error, refetch, isPlaceholderData } = useListVideos(
    {
      page: state.page,
      size: SEARCH_PAGE_SIZE,
      sort: state.sort,
      ...(state.keyword ? { keyword: state.keyword } : {}),
      ...(state.categoryId !== undefined ? { categoryId: state.categoryId } : {}),
    },
    { query: { placeholderData: keepPreviousData, staleTime: 15_000 } },
  )

  const total = data?.total ?? 0
  const videos = data?.list ?? []
  const totalPages = Math.max(1, Math.ceil(total / SEARCH_PAGE_SIZE))

  const pageNumbers = useMemo(() => {
    const numbers: number[] = []
    const start = Math.max(1, Math.min(state.page - 2, totalPages - 4))
    const end = Math.min(totalPages, start + 4)
    for (let current = start; current <= end; current += 1) {
      numbers.push(current)
    }
    return numbers
  }, [state.page, totalPages])

  const updateSearch = (patch: SearchConditionPatch) => {
    setSearchParams(buildSearchParams(applySearchCondition(state, patch)))
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const goToPage = (target: number) => {
    const next = Math.min(Math.max(target, 1), totalPages)
    setSearchParams(buildSearchParams({ ...state, page: next }))
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-end justify-between gap-2 border-b border-border pb-3">
        <div className="flex min-w-0 flex-col gap-1">
          <h1 className="flex items-center gap-2 text-xl font-semibold">
            <Search className="size-5" />
            {state.keyword ? `搜索“${state.keyword}”` : '全部视频'}
          </h1>
          <span className="text-xs text-muted-foreground">共 {total} 个结果</span>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {SEARCH_SORT_OPTIONS.map((option) => (
            <Button
              key={option.value}
              type="button"
              size="sm"
              variant={state.sort === option.value ? 'default' : 'outline'}
              aria-pressed={state.sort === option.value}
              onClick={() => updateSearch({ sort: option.value })}
            >
              {option.label}
            </Button>
          ))}
        </div>
      </div>

      <CategoryNav
        categories={categories}
        selectedId={state.categoryId}
        onSelect={(categoryId) => updateSearch({ categoryId: categoryId ?? null })}
      />

      {isPending ? <VideoGridSkeleton /> : null}

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>搜索失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw data-icon="inline-start" /> 重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isPending && !isError && videos.length === 0 ? (
        <Alert>
          <AlertTitle>没有找到相关视频</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>试试更换关键词，或清除分类筛选后再搜索。</span>
            <Button asChild variant="outline" size="sm" className="w-fit">
              <Link to="/search">清除筛选</Link>
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isPending && !isError && videos.length > 0 ? (
        <div
          className={
            isPlaceholderData
              ? 'grid grid-cols-2 gap-x-4 gap-y-6 opacity-60 lg:grid-cols-4'
              : 'grid grid-cols-2 gap-x-4 gap-y-6 lg:grid-cols-4'
          }
        >
          {videos.map((video, index) => (
            <VideoCard key={video.id ?? index} video={video} />
          ))}
        </div>
      ) : null}

      {!isPending && !isError && totalPages > 1 ? (
        <Pagination>
          <PaginationContent>
            <PaginationItem>
              <PaginationPrevious
                href="#"
                text="上一页"
                aria-disabled={state.page <= 1}
                className={state.page <= 1 ? 'pointer-events-none opacity-50' : undefined}
                onClick={(event) => {
                  event.preventDefault()
                  if (state.page > 1) goToPage(state.page - 1)
                }}
              />
            </PaginationItem>
            {pageNumbers.map((number) => (
              <PaginationItem key={number}>
                <PaginationLink
                  href="#"
                  isActive={number === state.page}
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
                aria-disabled={state.page >= totalPages}
                className={state.page >= totalPages ? 'pointer-events-none opacity-50' : undefined}
                onClick={(event) => {
                  event.preventDefault()
                  if (state.page < totalPages) goToPage(state.page + 1)
                }}
              />
            </PaginationItem>
          </PaginationContent>
        </Pagination>
      ) : null}
    </div>
  )
}
