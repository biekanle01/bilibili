import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { AlertCircle, ImageIcon, Pencil, RotateCcw, Search, Trash2, Video } from 'lucide-react'
import { useListMySubmissions } from '@/api/generated/submission/submission'
import type { VideoManagementVO } from '@/api/generated/model'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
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
import SubmissionCoverDialog from '@/components/submission/SubmissionCoverDialog'
import SubmissionDeleteDialog from '@/components/submission/SubmissionDeleteDialog'
import SubmissionEditDialog from '@/components/submission/SubmissionEditDialog'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import { formatDateTime, formatDuration, formatPlayCount } from '@/lib/format'
import { favoriteLoginPath } from '@/lib/favorite-state'
import {
  SUBMISSION_STATUS_OPTIONS,
  hasActiveProcessing,
  isSubmissionEditable,
  submissionStatusLabel,
  submissionStatusVariant,
} from '@/lib/submission-status'

const PAGE_SIZE = 10

export default function MySubmissionsPage() {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const [page, setPage] = useState(1)
  const [statusFilter, setStatusFilter] = useState('')
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [notice, setNotice] = useState<string | null>(null)
  const [editing, setEditing] = useState<VideoManagementVO | null>(null)
  const [coverEditing, setCoverEditing] = useState<VideoManagementVO | null>(null)
  const [deleting, setDeleting] = useState<VideoManagementVO | null>(null)

  const query = useListMySubmissions(
    {
      page,
      size: PAGE_SIZE,
      status: statusFilter || undefined,
      keyword: keyword || undefined,
    },
    {
      query: {
        enabled: status === 'AUTHENTICATED',
        staleTime: 0,
        refetchInterval: (current) =>
          hasActiveProcessing(current.state.data?.list) ? 5000 : false,
      },
    },
  )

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

  const total = query.data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE))
  const submissions = query.data?.list ?? []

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
    setPage(Math.min(Math.max(target, 1), totalPages))
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const handleSearch = (event: FormEvent) => {
    event.preventDefault()
    setKeyword(keywordInput.trim())
    setPage(1)
  }

  if (status === 'RESTORING' || status === 'ANONYMOUS' || (status === 'AUTHENTICATED' && query.isPending)) {
    return (
      <div className="flex flex-col gap-4">
        <div className="flex flex-col gap-2">
          <Skeleton className="h-7 w-32" />
          <Skeleton className="h-4 w-56" />
        </div>
        {Array.from({ length: 4 }).map((_, index) => (
          <div key={index} className="flex gap-3">
            <Skeleton className="aspect-video w-40 shrink-0" />
            <div className="flex flex-1 flex-col gap-2">
              <Skeleton className="h-5 w-2/3" />
              <Skeleton className="h-4 w-1/2" />
              <Skeleton className="h-4 w-1/3" />
            </div>
          </div>
        ))}
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-3">
        <div>
          <h1 className="flex items-center gap-2 text-xl font-semibold">
            <Video className="size-5" />
            我的投稿
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            管理自己发布的视频，处理中的投稿会自动刷新状态。
          </p>
        </div>
        <Button asChild size="sm">
          <Link to="/upload">去投稿</Link>
        </Button>
      </div>

      <div className="flex flex-wrap items-center gap-2">
        <form className="flex flex-1 items-center gap-2 sm:max-w-md" onSubmit={handleSearch}>
          <Input
            value={keywordInput}
            placeholder="搜索我的投稿标题"
            maxLength={100}
            onChange={(event) => setKeywordInput(event.target.value)}
          />
          <Button type="submit" variant="outline" size="sm">
            <Search data-icon="inline-start" />
            搜索
          </Button>
        </form>
        <Select
          value={statusFilter || 'all'}
          onValueChange={(value) => {
            setStatusFilter(value === 'all' ? '' : value)
            setPage(1)
          }}
        >
          <SelectTrigger size="sm" aria-label="投稿状态筛选" className="w-36">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectGroup>
              {SUBMISSION_STATUS_OPTIONS.map((option) => (
                <SelectItem key={option.value || 'all'} value={option.value || 'all'}>
                  {option.label}
                </SelectItem>
              ))}
            </SelectGroup>
          </SelectContent>
        </Select>
        <span className="text-xs text-muted-foreground">共 {total} 个投稿</span>
      </div>

      {notice ? (
        <Alert>
          <AlertTitle>{notice}</AlertTitle>
        </Alert>
      ) : null}

      {query.isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>投稿列表加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>
              {query.error instanceof ApiError ? query.error.message : '网络异常，请稍后重试'}
            </span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void query.refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!query.isError && submissions.length === 0 ? (
        <Alert>
          <AlertTitle>{keyword || statusFilter ? '没有符合条件的投稿' : '还没有投稿'}</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>
              {keyword || statusFilter
                ? '试试调整搜索关键词或状态筛选。'
                : '上传并发布视频后，会在这里展示。'}
            </span>
            <Button asChild variant="outline" size="sm" className="w-fit">
              <Link to="/upload">去投稿</Link>
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!query.isError && submissions.length > 0 ? (
        <ul className="flex flex-col gap-3">
          {submissions.map((submission, index) => {
            const videoId = submission.id ?? ''
            const published = submission.processingStatus === 'COMPLETED'
            const editable = isSubmissionEditable(submission.processingStatus)
            const cover = (
              <div className="relative aspect-video w-32 shrink-0 overflow-hidden bg-muted sm:w-44">
                <img
                  src={submission.coverUrl ?? ''}
                  alt={submission.title ?? '视频封面'}
                  loading="lazy"
                  className="size-full object-cover"
                />
                <span className="absolute right-1.5 bottom-1.5 bg-black/75 px-1.5 py-0.5 text-[11px] text-white">
                  {formatDuration(submission.durationSec ?? 0)}
                </span>
              </div>
            )

            return (
              <li
                key={videoId || index}
                className="flex flex-col gap-3 border-b border-border pb-3 last:border-b-0 sm:flex-row"
              >
                {published ? (
                  <Link to={`/video/${videoId}`} className="shrink-0">
                    {cover}
                  </Link>
                ) : (
                  cover
                )}

                <div className="flex min-w-0 flex-1 flex-col gap-1">
                  <div className="flex flex-wrap items-center gap-2">
                    {published ? (
                      <Link
                        to={`/video/${videoId}`}
                        className="line-clamp-1 text-sm font-medium hover:text-primary sm:text-base"
                      >
                        {submission.title ?? '未命名视频'}
                      </Link>
                    ) : (
                      <span className="line-clamp-1 text-sm font-medium sm:text-base">
                        {submission.title ?? '未命名视频'}
                      </span>
                    )}
                    <Badge variant={submissionStatusVariant(submission.processingStatus)}>
                      {submissionStatusLabel(submission.processingStatus)}
                    </Badge>
                  </div>

                  <p className="line-clamp-2 text-xs leading-relaxed text-muted-foreground">
                    {submission.description?.trim() ? submission.description : '暂无简介'}
                  </p>

                  <div className="flex flex-wrap items-center gap-3 text-xs text-muted-foreground">
                    <span>{formatDateTime(submission.createdAt ?? '')}</span>
                    <span>{formatPlayCount(submission.playCount ?? 0)} 播放</span>
                    <span>{formatPlayCount(submission.likeCount ?? 0)} 点赞</span>
                  </div>

                  {submission.processingStatus === 'FAILED' && submission.processingError ? (
                    <p className="line-clamp-2 text-xs text-destructive">
                      失败原因：{submission.processingError}
                    </p>
                  ) : null}
                </div>

                <div className="flex shrink-0 flex-wrap items-start gap-1 sm:flex-col sm:items-end">
                  {published ? (
                    <Button asChild variant="outline" size="sm">
                      <Link to={`/video/${videoId}`}>查看</Link>
                    </Button>
                  ) : null}
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={!editable}
                    title={editable ? undefined : '视频转码中，暂不能编辑'}
                    onClick={() => {
                      setNotice(null)
                      setEditing(submission)
                    }}
                  >
                    <Pencil data-icon="inline-start" />
                    编辑
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={!editable}
                    title={editable ? undefined : '视频转码中，暂不能修改封面'}
                    onClick={() => {
                      setNotice(null)
                      setCoverEditing(submission)
                    }}
                  >
                    <ImageIcon data-icon="inline-start" />
                    封面
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="text-destructive hover:text-destructive"
                    onClick={() => {
                      setNotice(null)
                      setDeleting(submission)
                    }}
                  >
                    <Trash2 data-icon="inline-start" />
                    删除
                  </Button>
                </div>
              </li>
            )
          })}
        </ul>
      ) : null}

      {!query.isError && totalPages > 1 ? (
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

      {editing ? (
        <SubmissionEditDialog
          key={editing.id}
          submission={editing}
          open
          onOpenChange={(open) => {
            if (!open) {
              setEditing(null)
            }
          }}
          onSaved={(message) => {
            setNotice(message)
            setPage(1)
          }}
        />
      ) : null}

      {coverEditing ? (
        <SubmissionCoverDialog
          key={coverEditing.id}
          submission={coverEditing}
          open
          onOpenChange={(open) => {
            if (!open) {
              setCoverEditing(null)
            }
          }}
          onSaved={(message) => {
            setNotice(message)
          }}
        />
      ) : null}

      {deleting ? (
        <SubmissionDeleteDialog
          key={deleting.id}
          submission={deleting}
          open
          onOpenChange={(open) => {
            if (!open) {
              setDeleting(null)
            }
          }}
          onDeleted={(message) => {
            setNotice(message)
            if (submissions.length === 1 && page > 1) {
              setPage(page - 1)
            }
          }}
        />
      ) : null}
    </div>
  )
}
