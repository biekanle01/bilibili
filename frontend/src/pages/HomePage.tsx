import { useMemo } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { AlertCircle, RotateCcw } from 'lucide-react'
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

const PAGE_SIZE = 12

function parsePage(value: string | null): number {
  const page = Number(value)
  return Number.isInteger(page) && page >= 1 ? page : 1
}

export default function HomePage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()
  const page = parsePage(searchParams.get('page'))
  const { data, isPending, isError, error, refetch } = useListVideos({ page, size: PAGE_SIZE })
  const { data: categories = [] } = useListVideoCategories({
    query: { staleTime: 5 * 60_000 },
  })

  const total = data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE))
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

  return (
    <div className="space-y-6">
      <div className="flex items-end justify-between border-b border-border pb-3">
        <h1 className="text-xl font-semibold">推荐视频</h1>
        <span className="text-xs text-muted-foreground">共 {total} 个视频</span>
      </div>

      <CategoryNav
        categories={categories}
        onSelect={(categoryId) =>
          navigate(categoryId === undefined ? '/' : `/search?categoryId=${categoryId}`)
        }
      />

      {isPending ? <VideoGridSkeleton /> : null}

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>视频列表加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw /> 重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isPending && !isError && videos.length === 0 ? (
        <Alert>
          <AlertTitle>暂无视频</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>当前还没有可播放的视频，请稍后再来看看。</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              刷新
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isPending && !isError && videos.length > 0 ? (
        <div className="grid grid-cols-2 gap-x-4 gap-y-6 lg:grid-cols-4">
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
