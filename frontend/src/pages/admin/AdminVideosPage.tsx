import { useMemo, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { AlertCircle, RotateCcw, Search, ShieldCheck, Video } from 'lucide-react'
import { listAdminVideos } from '@/api/admin-videos'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import {
  Pagination,
  PaginationContent,
  PaginationItem,
  PaginationLink,
  PaginationNext,
  PaginationPrevious,
} from '@/components/ui/pagination'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import {
  ADMIN_VIDEO_PAGE_SIZE,
  ADMIN_VIDEO_REVIEW_STATUSES,
  ADMIN_VIDEO_VISIBILITY_STATUSES,
  buildVideoQuery,
  parseReviewStatus,
  parseVideoId,
  parseVideoPage,
  parseVideoSort,
  parseVisibilityStatus,
  processingStatusLabel,
  reviewStatusBadgeVariant,
  reviewStatusLabel,
  visibilityStatusBadgeVariant,
  visibilityStatusLabel,
} from '@/lib/admin-video-state'
import { ApiError } from '@/lib/axios'
import { formatDateTime } from '@/lib/format'

const ALL_REVIEW = 'ALL'
const ALL_VISIBILITY = 'ALL'

/**
 * 管理员视频列表：服务端分页、视频 ID/标题/投稿用户搜索、审核与可见状态筛选、时间排序。
 */
export default function AdminVideosPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseVideoPage(searchParams.get('page'))
  const videoId = parseVideoId(searchParams.get('videoId'))
  const userId = parseVideoId(searchParams.get('userId'))
  const title = searchParams.get('title') ?? ''
  const reviewStatus = parseReviewStatus(searchParams.get('reviewStatus'))
  const visibilityStatus = parseVisibilityStatus(searchParams.get('visibilityStatus'))
  const sort = parseVideoSort(searchParams.get('sort'))
  const [videoIdInput, setVideoIdInput] = useState(searchParams.get('videoId') ?? '')
  const [userIdInput, setUserIdInput] = useState(searchParams.get('userId') ?? '')
  const [titleInput, setTitleInput] = useState(title)

  const params = useMemo(
    () => buildVideoQuery({ page, videoId, userId, title, reviewStatus, visibilityStatus, sort }),
    [page, videoId, userId, title, reviewStatus, visibilityStatus, sort],
  )
  const { data, isPending, isError, error, refetch, isFetching } = useQuery({
    queryKey: ['admin-videos', params],
    queryFn: () => listAdminVideos(params),
    staleTime: 15_000,
  })

  const total = data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / ADMIN_VIDEO_PAGE_SIZE))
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

  const applyFilters = (next: {
    page?: number
    videoId?: string
    userId?: string
    title?: string
    reviewStatus?: string
    visibilityStatus?: string
    sort?: string
  }) => {
    const nextVideoId =
      next.videoId === undefined ? (searchParams.get('videoId') ?? '') : next.videoId
    const nextUserId =
      next.userId === undefined ? (searchParams.get('userId') ?? '') : next.userId
    const nextTitle = next.title === undefined ? (searchParams.get('title') ?? '') : next.title
    const nextReview = next.reviewStatus === undefined ? reviewStatus : next.reviewStatus
    const nextVisibility =
      next.visibilityStatus === undefined ? visibilityStatus : next.visibilityStatus
    const nextSort = next.sort === undefined ? sort : next.sort
    const nextPage = next.page ?? 1
    const query = new URLSearchParams()
    if (nextPage > 1) {
      query.set('page', String(nextPage))
    }
    if (nextVideoId.trim()) {
      query.set('videoId', nextVideoId.trim())
    }
    if (nextUserId.trim()) {
      query.set('userId', nextUserId.trim())
    }
    if (nextTitle.trim()) {
      query.set('title', nextTitle.trim())
    }
    if (nextReview) {
      query.set('reviewStatus', nextReview)
    }
    if (nextVisibility) {
      query.set('visibilityStatus', nextVisibility)
    }
    if (nextSort === 'OLDEST') {
      query.set('sort', 'OLDEST')
    }
    setSearchParams(query)
  }

  const handleSearch = (event: FormEvent) => {
    event.preventDefault()
    applyFilters({ videoId: videoIdInput, userId: userIdInput, title: titleInput })
  }

  if (isPending) {
    return (
      <div className="flex flex-col gap-4">
        <Skeleton className="h-8 w-56" />
        <Skeleton className="h-10 w-full" />
        <Skeleton className="h-72 w-full" />
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-3">
        <div className="flex flex-col gap-1">
          <h1 className="flex items-center gap-2 text-xl font-semibold">
            <Video />
            视频管理
          </h1>
          <p className="flex items-center gap-1 text-xs text-muted-foreground">
            <ShieldCheck className="size-3.5" />
            共 {total} 个视频
          </p>
        </div>
      </div>

      <div className="flex flex-col gap-2">
        <form className="flex flex-col gap-2 sm:flex-row sm:items-center" onSubmit={handleSearch}>
          <Input
            value={videoIdInput}
            onChange={(event) => setVideoIdInput(event.target.value)}
            placeholder="按视频 ID 精确搜索"
            inputMode="numeric"
            aria-label="按视频 ID 搜索"
            className="sm:w-44"
          />
          <Input
            value={userIdInput}
            onChange={(event) => setUserIdInput(event.target.value)}
            placeholder="按投稿用户 UID 搜索"
            inputMode="numeric"
            aria-label="按投稿用户 UID 搜索"
            className="sm:w-44"
          />
          <Input
            value={titleInput}
            onChange={(event) => setTitleInput(event.target.value)}
            placeholder="按视频标题搜索"
            maxLength={120}
            aria-label="按视频标题搜索"
            className="flex-1"
          />
          <Button type="submit" variant="outline">
            <Search data-icon="inline-start" />
            搜索
          </Button>
        </form>
        <div className="flex flex-col gap-2 sm:flex-row">
          <Select
            value={reviewStatus || ALL_REVIEW}
            onValueChange={(value) =>
              applyFilters({ reviewStatus: value === ALL_REVIEW ? '' : value })
            }
          >
            <SelectTrigger className="w-full sm:w-44" aria-label="按审核状态筛选">
              <SelectValue placeholder="全部审核状态" />
            </SelectTrigger>
            <SelectContent>
              <SelectGroup>
                <SelectItem value={ALL_REVIEW}>全部审核状态</SelectItem>
                {ADMIN_VIDEO_REVIEW_STATUSES.map((item) => (
                  <SelectItem key={item} value={item}>
                    {reviewStatusLabel(item)}
                  </SelectItem>
                ))}
              </SelectGroup>
            </SelectContent>
          </Select>
          <Select
            value={visibilityStatus || ALL_VISIBILITY}
            onValueChange={(value) =>
              applyFilters({ visibilityStatus: value === ALL_VISIBILITY ? '' : value })
            }
          >
            <SelectTrigger className="w-full sm:w-40" aria-label="按可见状态筛选">
              <SelectValue placeholder="全部可见状态" />
            </SelectTrigger>
            <SelectContent>
              <SelectGroup>
                <SelectItem value={ALL_VISIBILITY}>全部可见状态</SelectItem>
                {ADMIN_VIDEO_VISIBILITY_STATUSES.map((item) => (
                  <SelectItem key={item} value={item}>
                    {visibilityStatusLabel(item)}
                  </SelectItem>
                ))}
              </SelectGroup>
            </SelectContent>
          </Select>
          <Select value={sort} onValueChange={(value) => applyFilters({ sort: value })}>
            <SelectTrigger className="w-full sm:w-48" aria-label="按投稿时间排序">
              <SelectValue placeholder="投稿时间" />
            </SelectTrigger>
            <SelectContent>
              <SelectGroup>
                <SelectItem value="LATEST">投稿时间：从新到旧</SelectItem>
                <SelectItem value="OLDEST">投稿时间：从旧到新</SelectItem>
              </SelectGroup>
            </SelectContent>
          </Select>
        </div>
      </div>

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>视频列表加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && videos.length === 0 ? (
        <Alert>
          <AlertTitle>暂无视频</AlertTitle>
          <AlertDescription>当前筛选条件下没有匹配的视频。</AlertDescription>
        </Alert>
      ) : null}

      {!isError && videos.length > 0 ? (
        <>
          <div className="hidden overflow-x-auto md:block">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>视频 ID</TableHead>
                  <TableHead>视频</TableHead>
                  <TableHead>投稿用户</TableHead>
                  <TableHead>投稿时间</TableHead>
                  <TableHead>审核状态</TableHead>
                  <TableHead>处理状态</TableHead>
                  <TableHead>可见状态</TableHead>
                  <TableHead className="text-right">操作</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {videos.map((video) => (
                  <TableRow key={video.id}>
                    <TableCell className="font-medium">#{video.id}</TableCell>
                    <TableCell>
                      <div className="flex min-w-0 items-center gap-2">
                        {video.coverUrl ? (
                          <img
                            src={video.coverUrl}
                            alt={video.title}
                            className="aspect-video w-20 shrink-0 object-cover"
                          />
                        ) : (
                          <span className="flex aspect-video w-20 shrink-0 items-center justify-center bg-muted text-[10px] text-muted-foreground">
                            无封面
                          </span>
                        )}
                        <span className="line-clamp-2 max-w-56 text-sm font-medium">
                          {video.title}
                        </span>
                      </div>
                    </TableCell>
                    <TableCell>
                      <div className="flex min-w-0 flex-col">
                        <span className="truncate text-sm">{video.uploaderNickname ?? '未知用户'}</span>
                        <span className="text-xs text-muted-foreground">
                          UID {video.userId ?? '-'}
                        </span>
                      </div>
                    </TableCell>
                    <TableCell className="text-xs text-muted-foreground">
                      {formatDateTime(video.createdAt)}
                    </TableCell>
                    <TableCell>
                      <Badge variant={reviewStatusBadgeVariant(video.reviewStatus)}>
                        {reviewStatusLabel(video.reviewStatus)}
                      </Badge>
                    </TableCell>
                    <TableCell>
                      <span className="text-xs text-muted-foreground">
                        {processingStatusLabel(video.processingStatus)}
                      </span>
                    </TableCell>
                    <TableCell>
                      <Badge variant={visibilityStatusBadgeVariant(video.visibilityStatus)}>
                        {visibilityStatusLabel(video.visibilityStatus)}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-right">
                      <Button asChild size="sm" variant="outline">
                        <Link to={`/admin/videos/${video.id}`}>查看</Link>
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>

          <div className="flex flex-col gap-3 md:hidden">
            {videos.map((video) => (
              <Card key={video.id}>
                <CardHeader>
                  <CardTitle className="flex items-start justify-between gap-2 text-sm">
                    <span className="line-clamp-2">{video.title}</span>
                    <Badge variant={visibilityStatusBadgeVariant(video.visibilityStatus)}>
                      {visibilityStatusLabel(video.visibilityStatus)}
                    </Badge>
                  </CardTitle>
                </CardHeader>
                <CardContent className="flex flex-col gap-2">
                  <dl className="flex flex-col gap-1 text-xs text-muted-foreground">
                    <div className="flex justify-between gap-3">
                      <dt>视频 ID</dt>
                      <dd className="text-foreground">#{video.id}</dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>投稿用户</dt>
                      <dd className="text-foreground">
                        {video.uploaderNickname ?? '未知用户'}（UID {video.userId ?? '-'}）
                      </dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>投稿时间</dt>
                      <dd className="text-foreground">{formatDateTime(video.createdAt)}</dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>审核状态</dt>
                      <dd className="text-foreground">{reviewStatusLabel(video.reviewStatus)}</dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>处理状态</dt>
                      <dd className="text-foreground">
                        {processingStatusLabel(video.processingStatus)}
                      </dd>
                    </div>
                  </dl>
                  <Button asChild size="sm" variant="outline" className="w-fit">
                    <Link to={`/admin/videos/${video.id}`}>查看详情</Link>
                  </Button>
                </CardContent>
              </Card>
            ))}
          </div>
        </>
      ) : null}

      {!isError && totalPages > 1 ? (
        <Pagination>
          <PaginationContent>
            <PaginationItem>
              <PaginationPrevious
                href="#"
                text="上一页"
                aria-disabled={page <= 1 || isFetching}
                className={page <= 1 ? 'pointer-events-none opacity-50' : undefined}
                onClick={(event) => {
                  event.preventDefault()
                  if (page > 1) applyFilters({ page: page - 1 })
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
                    applyFilters({ page: number })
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
                aria-disabled={page >= totalPages || isFetching}
                className={page >= totalPages ? 'pointer-events-none opacity-50' : undefined}
                onClick={(event) => {
                  event.preventDefault()
                  if (page < totalPages) applyFilters({ page: page + 1 })
                }}
              />
            </PaginationItem>
          </PaginationContent>
        </Pagination>
      ) : null}
    </div>
  )
}
