import { useMemo, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { AlertCircle, RotateCcw, Search, ShieldCheck, Users } from 'lucide-react'
import { listAdminUsers } from '@/api/admin-users'
import UserAvatar from '@/components/user/UserAvatar'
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
  ADMIN_USER_PAGE_SIZE,
  ADMIN_USER_STATUSES,
  buildUserQuery,
  parseUid,
  parseUserPage,
  parseUserSort,
  parseUserStatus,
  userStatusBadgeVariant,
  userStatusLabel,
} from '@/lib/admin-user-state'
import { ApiError } from '@/lib/axios'
import { formatDateTime } from '@/lib/format'

const ALL_STATUS = 'ALL'

/**
 * 管理员用户列表：服务端分页、UID/昵称搜索、状态筛选与注册时间排序。
 * 独立页面组件，不依赖管理后台整体布局。
 */
export default function AdminUsersPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseUserPage(searchParams.get('page'))
  const uid = parseUid(searchParams.get('uid'))
  const nickname = searchParams.get('nickname') ?? ''
  const status = parseUserStatus(searchParams.get('status'))
  const sort = parseUserSort(searchParams.get('sort'))
  const [uidInput, setUidInput] = useState(searchParams.get('uid') ?? '')
  const [nicknameInput, setNicknameInput] = useState(nickname)

  const params = useMemo(
    () => buildUserQuery({ page, uid, nickname, status, sort }),
    [page, uid, nickname, status, sort],
  )
  const { data, isPending, isError, error, refetch, isFetching } = useQuery({
    queryKey: ['admin-users', params],
    queryFn: () => listAdminUsers(params),
    staleTime: 15_000,
  })

  const total = data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / ADMIN_USER_PAGE_SIZE))
  const users = data?.list ?? []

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
    uid?: string
    nickname?: string
    status?: string
    sort?: string
  }) => {
    const nextUid = next.uid === undefined ? (searchParams.get('uid') ?? '') : next.uid
    const nextNickname =
      next.nickname === undefined ? (searchParams.get('nickname') ?? '') : next.nickname
    const nextStatus = next.status === undefined ? status : next.status
    const nextSort = next.sort === undefined ? sort : next.sort
    const nextPage = next.page ?? 1
    const query = new URLSearchParams()
    if (nextPage > 1) {
      query.set('page', String(nextPage))
    }
    if (nextUid.trim()) {
      query.set('uid', nextUid.trim())
    }
    if (nextNickname.trim()) {
      query.set('nickname', nextNickname.trim())
    }
    if (nextStatus) {
      query.set('status', nextStatus)
    }
    if (nextSort === 'OLDEST') {
      query.set('sort', 'OLDEST')
    }
    setSearchParams(query)
  }

  const handleSearch = (event: FormEvent) => {
    event.preventDefault()
    applyFilters({ uid: uidInput, nickname: nicknameInput })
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
            <Users />
            用户管理
          </h1>
          <p className="flex items-center gap-1 text-xs text-muted-foreground">
            <ShieldCheck className="size-3.5" />
            共 {total} 位用户
          </p>
        </div>
      </div>

      <div className="flex flex-col gap-2">
        <form className="flex flex-col gap-2 sm:flex-row sm:items-center" onSubmit={handleSearch}>
          <Input
            value={uidInput}
            onChange={(event) => setUidInput(event.target.value)}
            placeholder="按 UID 精确搜索"
            inputMode="numeric"
            aria-label="按 UID 搜索"
            className="sm:w-40"
          />
          <Input
            value={nicknameInput}
            onChange={(event) => setNicknameInput(event.target.value)}
            placeholder="按昵称搜索"
            maxLength={20}
            aria-label="按昵称搜索"
            className="flex-1"
          />
          <Button type="submit" variant="outline">
            <Search data-icon="inline-start" />
            搜索
          </Button>
        </form>
        <div className="flex flex-col gap-2 sm:flex-row">
          <Select
            value={status || ALL_STATUS}
            onValueChange={(value) =>
              applyFilters({ status: value === ALL_STATUS ? '' : value })
            }
          >
            <SelectTrigger className="w-full sm:w-40" aria-label="按账号状态筛选">
              <SelectValue placeholder="全部状态" />
            </SelectTrigger>
            <SelectContent>
              <SelectGroup>
                <SelectItem value={ALL_STATUS}>全部状态</SelectItem>
                {ADMIN_USER_STATUSES.map((item) => (
                  <SelectItem key={item} value={item}>
                    {userStatusLabel(item)}
                  </SelectItem>
                ))}
              </SelectGroup>
            </SelectContent>
          </Select>
          <Select value={sort} onValueChange={(value) => applyFilters({ sort: value })}>
            <SelectTrigger className="w-full sm:w-48" aria-label="按注册时间排序">
              <SelectValue placeholder="注册时间" />
            </SelectTrigger>
            <SelectContent>
              <SelectGroup>
                <SelectItem value="LATEST">注册时间：从新到旧</SelectItem>
                <SelectItem value="OLDEST">注册时间：从旧到新</SelectItem>
              </SelectGroup>
            </SelectContent>
          </Select>
        </div>
      </div>

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>用户列表加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && users.length === 0 ? (
        <Alert>
          <AlertTitle>暂无用户</AlertTitle>
          <AlertDescription>当前筛选条件下没有匹配的用户。</AlertDescription>
        </Alert>
      ) : null}

      {!isError && users.length > 0 ? (
        <>
          <div className="hidden md:block">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>UID</TableHead>
                  <TableHead>用户</TableHead>
                  <TableHead>注册时间</TableHead>
                  <TableHead>账号状态</TableHead>
                  <TableHead>投稿数</TableHead>
                  <TableHead className="text-right">操作</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {users.map((user) => (
                  <TableRow key={user.id}>
                    <TableCell className="font-medium">#{user.id}</TableCell>
                    <TableCell>
                      <div className="flex items-center gap-2">
                        <UserAvatar src={user.avatarUrl} nickname={user.nickname} size="sm" />
                        <div className="flex min-w-0 flex-col">
                          <span className="truncate font-medium">{user.nickname}</span>
                          <span className="truncate text-xs text-muted-foreground">
                            @{user.username}
                          </span>
                        </div>
                      </div>
                    </TableCell>
                    <TableCell className="text-xs text-muted-foreground">
                      {formatDateTime(user.createdAt)}
                    </TableCell>
                    <TableCell>
                      <Badge variant={userStatusBadgeVariant(user.status)}>
                        {userStatusLabel(user.status)}
                      </Badge>
                    </TableCell>
                    <TableCell>{user.videoCount}</TableCell>
                    <TableCell className="text-right">
                      <Button asChild size="sm" variant="outline">
                        <Link to={`/admin/users/${user.id}`}>查看</Link>
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>

          <div className="flex flex-col gap-3 md:hidden">
            {users.map((user) => (
              <Card key={user.id}>
                <CardHeader>
                  <CardTitle className="flex items-center justify-between gap-2 text-sm">
                    <span className="flex items-center gap-2">
                      <UserAvatar src={user.avatarUrl} nickname={user.nickname} size="sm" />
                      {user.nickname}
                    </span>
                    <Badge variant={userStatusBadgeVariant(user.status)}>
                      {userStatusLabel(user.status)}
                    </Badge>
                  </CardTitle>
                </CardHeader>
                <CardContent className="flex flex-col gap-2">
                  <dl className="flex flex-col gap-1 text-xs text-muted-foreground">
                    <div className="flex justify-between gap-3">
                      <dt>UID</dt>
                      <dd className="text-foreground">#{user.id}</dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>注册时间</dt>
                      <dd className="text-foreground">{formatDateTime(user.createdAt)}</dd>
                    </div>
                    <div className="flex justify-between gap-3">
                      <dt>投稿数</dt>
                      <dd className="text-foreground">{user.videoCount}</dd>
                    </div>
                  </dl>
                  <Button asChild size="sm" variant="outline" className="w-fit">
                    <Link to={`/admin/users/${user.id}`}>查看详情</Link>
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
