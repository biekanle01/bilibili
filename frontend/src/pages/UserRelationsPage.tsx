import { useEffect, useMemo, useRef } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { AlertCircle, RotateCcw, Users } from 'lucide-react'
import {
  useListMyFollowers,
  useListMyFollowing,
} from '@/api/generated/follow/follow'
import type { UserSummaryVO } from '@/api/generated/model'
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
import { Skeleton } from '@/components/ui/skeleton'
import UserAvatar from '@/components/user/UserAvatar'
import UserFollowButton from '@/components/user/UserFollowButton'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import {
  USER_LIST_PAGE_SIZE,
  parseUserListPage,
  userListLoginPath,
} from '@/lib/user-follow-state'

type RelationMode = 'following' | 'followers'

export default function UserRelationsPage({ mode }: { mode: RelationMode }) {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseUserListPage(searchParams.get('page'))
  const authenticated = status === 'AUTHENTICATED'

  const followingQuery = useListMyFollowing(
    { page, size: USER_LIST_PAGE_SIZE },
    { query: { enabled: authenticated && mode === 'following', staleTime: 0 } },
  )
  const followersQuery = useListMyFollowers(
    { page, size: USER_LIST_PAGE_SIZE },
    { query: { enabled: authenticated && mode === 'followers', staleTime: 0 } },
  )
  const query = mode === 'following' ? followingQuery : followersQuery

  useEffect(() => {
    if (status !== 'ANONYMOUS') {
      restoringSeenRef.current = true
      return
    }
    if (getToken() && !restoringSeenRef.current) {
      return
    }
    navigate(userListLoginPath(location.pathname, location.search), { replace: true })
  }, [status, location.pathname, location.search, navigate])

  const total = query.data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / USER_LIST_PAGE_SIZE))
  const users = query.data?.list ?? []
  const title = mode === 'following' ? '我的关注' : '我的粉丝'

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

  if (status === 'RESTORING' || status === 'ANONYMOUS' || (authenticated && query.isPending)) {
    return (
      <div className="flex flex-col gap-4">
        <div className="flex flex-col gap-2">
          <Skeleton className="h-7 w-32" />
          <Skeleton className="h-4 w-48" />
        </div>
        {Array.from({ length: 4 }).map((_, index) => (
          <div key={index} className="flex items-center gap-3">
            <Skeleton className="size-12" />
            <div className="flex flex-1 flex-col gap-2">
              <Skeleton className="h-4 w-40" />
              <Skeleton className="h-3 w-64" />
            </div>
          </div>
        ))}
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-3 border-b border-border pb-3">
        <h1 className="flex items-center gap-2 text-xl font-semibold">
          <Users className="size-5" />
          {title}
        </h1>
        <div className="flex items-center gap-2">
          <Button asChild size="sm" variant={mode === 'following' ? 'default' : 'outline'}>
            <Link to="/following">我的关注</Link>
          </Button>
          <Button asChild size="sm" variant={mode === 'followers' ? 'default' : 'outline'}>
            <Link to="/followers">我的粉丝</Link>
          </Button>
        </div>
      </div>

      <div className="text-xs text-muted-foreground">共 {total} 人</div>

      {query.isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>{title}加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>
              {query.error instanceof ApiError ? query.error.message : '网络异常，请稍后重试'}
            </span>
            <Button
              variant="outline"
              size="sm"
              className="w-fit"
              onClick={() => void query.refetch()}
            >
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!query.isError && users.length === 0 ? (
        <Alert>
          <AlertTitle>
            {mode === 'following' ? '还没有关注任何人' : '还没有粉丝'}
          </AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>
              {mode === 'following'
                ? '在 UP 主个人主页点击关注后，会出现在这里。'
                : '其他用户关注你后，会出现在这里。'}
            </span>
            <Button asChild variant="outline" size="sm" className="w-fit">
              <Link to="/">去逛逛</Link>
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!query.isError && users.length > 0 ? (
        <ul className="flex flex-col divide-y divide-border border-y border-border">
          {users.map((item: UserSummaryVO, index: number) => {
            const targetId = item.id ?? ''
            return (
              <li key={targetId || index} className="flex items-center gap-3 py-3">
                <Link to={`/space/${targetId}`} aria-label={`访问 ${item.nickname ?? ''} 的主页`}>
                  <UserAvatar src={item.avatarUrl} nickname={item.nickname} size="md" />
                </Link>
                <div className="flex min-w-0 flex-1 flex-col gap-0.5">
                  <Link
                    to={`/space/${targetId}`}
                    className="truncate text-sm font-medium hover:text-primary"
                  >
                    {item.nickname ?? '未命名用户'}
                  </Link>
                  <p className="truncate text-xs text-muted-foreground">
                    {item.bio?.trim() ? item.bio : '这个人很懒，还没有填写简介'}
                  </p>
                </div>
                <UserFollowButton
                  targetUserId={targetId}
                  followed={mode === 'following' ? true : Boolean(item.followed)}
                />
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
    </div>
  )
}
