import { useMemo, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { AlertCircle, MessageSquare, RotateCcw, Search } from 'lucide-react'
import { listAdminComments } from '@/api/admin-comments'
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
import { ApiError } from '@/lib/axios'
import {
  COMMENT_PAGE_SIZE,
  COMMENT_SORTS,
  COMMENT_STATUSES,
  buildCommentQuery,
  commentStatusBadgeVariant,
  commentStatusLabel,
  parseCommentPage,
  parseCommentSort,
  parseCommentStatus,
  parsePositiveId,
  type CommentSort,
  type CommentStatusFilter,
} from '@/lib/admin-comment-state'
import { formatDateTime } from '@/lib/format'

const ALL_STATUS = 'ALL'
const SORT_LABELS: Record<CommentSort, string> = {
  desc: '评论时间倒序',
  asc: '评论时间正序',
}

export default function AdminCommentsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseCommentPage(searchParams.get('page'))
  const status = parseCommentStatus(searchParams.get('status'))
  const sort = parseCommentSort(searchParams.get('sort'))
  const commentId = parsePositiveId(searchParams.get('commentId'))
  const keyword = searchParams.get('keyword') ?? ''
  const userId = parsePositiveId(searchParams.get('userId'))
  const videoId = parsePositiveId(searchParams.get('videoId'))

  const [commentIdInput, setCommentIdInput] = useState(commentId)
  const [keywordInput, setKeywordInput] = useState(keyword)
  const [userIdInput, setUserIdInput] = useState(userId)
  const [videoIdInput, setVideoIdInput] = useState(videoId)

  const params = useMemo(
    () => buildCommentQuery({ page, status, sort, commentId, keyword, userId, videoId }),
    [page, status, sort, commentId, keyword, userId, videoId],
  )
  const { data, isPending, isError, error, refetch, isFetching } = useQuery({
    queryKey: ['admin-comments', params],
    queryFn: () => listAdminComments(params),
    staleTime: 15_000,
  })

  const total = data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / COMMENT_PAGE_SIZE))
  const comments = data?.list ?? []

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
    status?: CommentStatusFilter
    sort?: CommentSort
    commentId?: string
    keyword?: string
    userId?: string
    videoId?: string
  }) => {
    const normalized = {
      commentId: parsePositiveId(next.commentId === undefined ? commentIdInput : next.commentId),
      keyword: (next.keyword === undefined ? keywordInput : next.keyword).trim(),
      userId: parsePositiveId(next.userId === undefined ? userIdInput : next.userId),
      videoId: parsePositiveId(next.videoId === undefined ? videoIdInput : next.videoId),
    }
    const nextPage = next.page ?? 1
    const params = new URLSearchParams()
    if (nextPage > 1) {
      params.set('page', String(nextPage))
    }
    const nextStatus = next.status === undefined ? status : next.status
    if (nextStatus) {
      params.set('status', nextStatus)
    }
    const nextSort = next.sort === undefined ? sort : next.sort
    if (nextSort !== 'desc') {
      params.set('sort', nextSort)
    }
    if (normalized.commentId) {
      params.set('commentId', normalized.commentId)
    }
    if (normalized.keyword) {
      params.set('keyword', normalized.keyword)
    }
    if (normalized.userId) {
      params.set('userId', normalized.userId)
    }
    if (normalized.videoId) {
      params.set('videoId', normalized.videoId)
    }
    setSearchParams(params)
  }

  const handleSearch = (event: FormEvent) => {
    event.preventDefault()
    applyFilters({})
  }

  const handleReset = () => {
    setCommentIdInput('')
    setKeywordInput('')
    setUserIdInput('')
    setVideoIdInput('')
    setSearchParams(new URLSearchParams())
  }

  if (isPending) {
    return (
      <div className="flex flex-col gap-4">
        <Skeleton className="h-8 w-56" />
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-72 w-full" />
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-3">
        <div className="flex flex-col gap-1">
          <h1 className="flex items-center gap-2 text-xl font-semibold">
            <MessageSquare />
            评论管理
          </h1>
          <p className="text-xs text-muted-foreground">共 {total} 条评论记录</p>
        </div>
      </div>

      <form className="grid gap-2 lg:grid-cols-6" onSubmit={handleSearch}>
        <Input
          value={commentIdInput}
          onChange={(event) => setCommentIdInput(event.target.value)}
          placeholder="评论 ID"
          inputMode="numeric"
          maxLength={19}
          aria-label="评论 ID"
        />
        <Input
          value={keywordInput}
          onChange={(event) => setKeywordInput(event.target.value)}
          placeholder="评论内容关键词"
          maxLength={100}
          aria-label="评论内容关键词"
        />
        <Input
          value={userIdInput}
          onChange={(event) => setUserIdInput(event.target.value)}
          placeholder="用户 UID"
          inputMode="numeric"
          maxLength={19}
          aria-label="用户 UID"
        />
        <Input
          value={videoIdInput}
          onChange={(event) => setVideoIdInput(event.target.value)}
          placeholder="视频 ID"
          inputMode="numeric"
          maxLength={19}
          aria-label="视频 ID"
        />
        <Select
          value={status || ALL_STATUS}
          onValueChange={(value) =>
            applyFilters({ status: value === ALL_STATUS ? '' : (value as CommentStatusFilter) })
          }
        >
          <SelectTrigger aria-label="按评论状态筛选">
            <SelectValue placeholder="全部状态" />
          </SelectTrigger>
          <SelectContent>
            <SelectGroup>
              <SelectItem value={ALL_STATUS}>全部状态</SelectItem>
              {COMMENT_STATUSES.map((item) => (
                <SelectItem key={item} value={item}>
                  {commentStatusLabel(item)}
                </SelectItem>
              ))}
            </SelectGroup>
          </SelectContent>
        </Select>
        <div className="flex gap-2">
          <Button type="submit" variant="outline" className="flex-1">
            <Search data-icon="inline-start" />
            搜索
          </Button>
          <Button type="button" variant="ghost" onClick={handleReset}>
            <RotateCcw data-icon="inline-start" />
            重置
          </Button>
        </div>
      </form>

      <div className="flex items-center justify-end">
        <Select
          value={sort}
          onValueChange={(value) => applyFilters({ sort: value as CommentSort })}
        >
          <SelectTrigger className="w-full sm:w-44" aria-label="按评论时间排序">
            <SelectValue placeholder="排序方式" />
          </SelectTrigger>
          <SelectContent>
            <SelectGroup>
              {COMMENT_SORTS.map((item) => (
                <SelectItem key={item} value={item}>
                  {SORT_LABELS[item]}
                </SelectItem>
              ))}
            </SelectGroup>
          </SelectContent>
        </Select>
      </div>

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>评论列表加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && comments.length === 0 ? (
        <Alert>
          <AlertTitle>暂无评论记录</AlertTitle>
          <AlertDescription>当前筛选条件下没有匹配的评论。</AlertDescription>
        </Alert>
      ) : null}

      {!isError && comments.length > 0 ? (
        <>
          <div className="hidden md:block">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="w-24">评论 ID</TableHead>
                  <TableHead>评论内容</TableHead>
                  <TableHead>评论用户</TableHead>
                  <TableHead>所属视频</TableHead>
                  <TableHead>评论时间</TableHead>
                  <TableHead>状态</TableHead>
                  <TableHead className="text-right">操作</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {comments.map((comment) => (
                  <TableRow key={comment.id}>
                    <TableCell className="font-medium">#{comment.id}</TableCell>
                    <TableCell className="max-w-80 truncate" title={comment.content}>
                      {comment.content}
                    </TableCell>
                    <TableCell>
                      <div className="flex flex-col gap-0.5">
                        <span>{comment.nickname}</span>
                        <span className="text-xs text-muted-foreground">UID {comment.userId}</span>
                      </div>
                    </TableCell>
                    <TableCell className="max-w-48">
                      <Link
                        to={`/video/${comment.videoId}`}
                        className="block truncate text-sm hover:text-primary"
                        title={comment.videoTitle ?? undefined}
                      >
                        {comment.videoTitle ?? `#${comment.videoId}`}
                      </Link>
                    </TableCell>
                    <TableCell className="text-xs text-muted-foreground">
                      {formatDateTime(comment.createdAt)}
                    </TableCell>
                    <TableCell>
                      <div className="flex flex-col gap-1">
                        <Badge variant={commentStatusBadgeVariant(comment.deleted ? 'DELETED' : 'ACTIVE')}>
                          {commentStatusLabel(comment.deleted ? 'DELETED' : 'ACTIVE')}
                        </Badge>
                        {comment.parentId ? (
                          <span className="text-xs text-muted-foreground">回复 #{comment.parentId}</span>
                        ) : null}
                      </div>
                    </TableCell>
                    <TableCell className="text-right">
                      <Button asChild size="sm" variant="outline">
                        <Link to={`/admin/comments/${comment.id}`}>查看</Link>
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>

          <div className="flex flex-col gap-3 md:hidden">
            {comments.map((comment) => (
              <Card key={comment.id}>
                <CardHeader>
                  <CardTitle className="flex items-center justify-between gap-2 text-sm">
                    <span>#{comment.id}</span>
                    <Badge variant={commentStatusBadgeVariant(comment.deleted ? 'DELETED' : 'ACTIVE')}>
                      {commentStatusLabel(comment.deleted ? 'DELETED' : 'ACTIVE')}
                    </Badge>
                  </CardTitle>
                </CardHeader>
                <CardContent className="flex flex-col gap-2">
                  <p className="break-words">{comment.content}</p>
                  <dl className="flex flex-col gap-1 text-xs text-muted-foreground">
                    <div className="flex justify-between gap-3">
                      <dt>评论用户</dt>
                      <dd className="text-foreground">
                        {comment.nickname}（UID {comment.userId}）
                      </dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>所属视频</dt>
                      <dd className="truncate text-foreground">
                        {comment.videoTitle ?? `#${comment.videoId}`}
                      </dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>评论时间</dt>
                      <dd className="text-foreground">{formatDateTime(comment.createdAt)}</dd>
                    </div>
                  </dl>
                  <Button asChild size="sm" variant="outline" className="w-fit">
                    <Link to={`/admin/comments/${comment.id}`}>查看详情</Link>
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
