import { useMemo, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { AlertCircle, RotateCcw, Search, ShieldCheck } from 'lucide-react'
import { useListAdminDanmakuReports } from '@/api/generated/admin-danmaku-report/admin-danmaku-report'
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
  REPORT_PAGE_SIZE,
  REPORT_STATUSES,
  buildReportQuery,
  parseReportPage,
  parseReportStatus,
  reportStatusBadgeVariant,
  reportStatusLabel,
} from '@/lib/admin-report-state'
import { formatDateTime } from '@/lib/format'

const ALL_STATUS = 'ALL'

export default function AdminDanmakuReportsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseReportPage(searchParams.get('page'))
  const status = parseReportStatus(searchParams.get('status'))
  const keyword = searchParams.get('keyword') ?? ''
  const [keywordInput, setKeywordInput] = useState(keyword)

  const params = useMemo(
    () => buildReportQuery({ page, status, keyword }),
    [page, status, keyword],
  )
  const { data, isPending, isError, error, refetch, isFetching } =
    useListAdminDanmakuReports(params, { query: { staleTime: 15_000 } })

  const total = data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / REPORT_PAGE_SIZE))
  const reports = data?.list ?? []

  const pageNumbers = useMemo(() => {
    const numbers: number[] = []
    const start = Math.max(1, Math.min(page - 2, totalPages - 4))
    const end = Math.min(totalPages, start + 4)
    for (let current = start; current <= end; current += 1) {
      numbers.push(current)
    }
    return numbers
  }, [page, totalPages])

  const applyFilters = (next: { status?: string; keyword?: string; page?: number }) => {
    const nextStatus = next.status === undefined ? status : next.status
    const nextKeyword = next.keyword === undefined ? keyword : next.keyword
    const nextPage = next.page ?? 1
    const params = new URLSearchParams()
    if (nextPage > 1) {
      params.set('page', String(nextPage))
    }
    if (nextStatus) {
      params.set('status', nextStatus)
    }
    if (nextKeyword.trim()) {
      params.set('keyword', nextKeyword.trim())
    }
    setSearchParams(params)
  }

  const handleSearch = (event: FormEvent) => {
    event.preventDefault()
    applyFilters({ keyword: keywordInput })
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
            <ShieldCheck />
            弹幕举报审核
          </h1>
          <p className="text-xs text-muted-foreground">共 {total} 条举报记录</p>
        </div>
      </div>

      <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
        <form className="flex flex-1 gap-2" onSubmit={handleSearch}>
          <Input
            value={keywordInput}
            onChange={(event) => setKeywordInput(event.target.value)}
            placeholder="搜索弹幕内容、视频标题或举报人"
            maxLength={100}
            aria-label="搜索举报"
          />
          <Button type="submit" variant="outline">
            <Search data-icon="inline-start" />
            搜索
          </Button>
        </form>
        <Select
          value={status || ALL_STATUS}
          onValueChange={(value) =>
            applyFilters({ status: value === ALL_STATUS ? '' : value, keyword: keywordInput })
          }
        >
          <SelectTrigger className="w-full sm:w-40" aria-label="按状态筛选">
            <SelectValue placeholder="全部状态" />
          </SelectTrigger>
          <SelectContent>
            <SelectGroup>
              <SelectItem value={ALL_STATUS}>全部状态</SelectItem>
              {REPORT_STATUSES.map((item) => (
                <SelectItem key={item} value={item}>
                  {reportStatusLabel(item)}
                </SelectItem>
              ))}
            </SelectGroup>
          </SelectContent>
        </Select>
      </div>

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>举报列表加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && reports.length === 0 ? (
        <Alert>
          <AlertTitle>暂无举报记录</AlertTitle>
          <AlertDescription>当前筛选条件下没有待处理或已处理的举报。</AlertDescription>
        </Alert>
      ) : null}

      {!isError && reports.length > 0 ? (
        <>
          <div className="hidden md:block">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>举报信息</TableHead>
                  <TableHead>弹幕内容</TableHead>
                  <TableHead>所属视频</TableHead>
                  <TableHead>举报人</TableHead>
                  <TableHead>原因</TableHead>
                  <TableHead>状态</TableHead>
                  <TableHead className="text-right">操作</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {reports.map((report) => (
                  <TableRow key={report.id}>
                    <TableCell>
                      <div className="flex flex-col gap-0.5">
                        <span className="font-medium">#{report.id}</span>
                        <span className="text-xs text-muted-foreground">
                          {report.createdAt ? formatDateTime(report.createdAt) : '-'}
                        </span>
                      </div>
                    </TableCell>
                    <TableCell className="max-w-64 truncate" title={report.danmakuContent}>
                      {report.danmakuContent ?? '弹幕已删除'}
                    </TableCell>
                    <TableCell className="max-w-48 truncate" title={report.videoTitle}>
                      {report.videoTitle ?? '视频已删除'}
                    </TableCell>
                    <TableCell>{report.reporterNickname ?? '已注销用户'}</TableCell>
                    <TableCell className="max-w-40 truncate" title={report.reason}>
                      {report.reason}
                    </TableCell>
                    <TableCell>
                      <Badge variant={reportStatusBadgeVariant(report.status)}>
                        {reportStatusLabel(report.status)}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-right">
                      <Button asChild size="sm" variant="outline">
                        <Link to={`/admin/danmaku-reports/${report.id}`}>查看</Link>
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>

          <div className="flex flex-col gap-3 md:hidden">
            {reports.map((report) => (
              <Card key={report.id}>
                <CardHeader>
                  <CardTitle className="flex items-center justify-between gap-2 text-sm">
                    <span>#{report.id}</span>
                    <Badge variant={reportStatusBadgeVariant(report.status)}>
                      {reportStatusLabel(report.status)}
                    </Badge>
                  </CardTitle>
                </CardHeader>
                <CardContent className="flex flex-col gap-2">
                  <p className="break-words">{report.danmakuContent ?? '弹幕已删除'}</p>
                  <dl className="flex flex-col gap-1 text-xs text-muted-foreground">
                    <div className="flex justify-between gap-3">
                      <dt>所属视频</dt>
                      <dd className="truncate text-foreground">{report.videoTitle ?? '-'}</dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>举报人</dt>
                      <dd className="text-foreground">{report.reporterNickname ?? '已注销用户'}</dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>举报原因</dt>
                      <dd className="truncate text-foreground">{report.reason}</dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>举报时间</dt>
                      <dd className="text-foreground">
                        {report.createdAt ? formatDateTime(report.createdAt) : '-'}
                      </dd>
                    </div>
                  </dl>
                  <Button asChild size="sm" variant="outline" className="w-fit">
                    <Link to={`/admin/danmaku-reports/${report.id}`}>进入审核</Link>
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
