import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, Ban, EyeOff, RotateCcw } from 'lucide-react'
import {
  getListMyBlockedUsersQueryKey,
  useListMyBlockedUsers,
  useUnblockUser,
} from '@/api/generated/block/block'
import {
  getListMyMutedUsersQueryKey,
  useListMyMutedUsers,
  useUnmuteUser,
} from '@/api/generated/mute/mute'
import { getGetUserSpaceQueryKey } from '@/api/generated/space/space'
import type { UserSummaryVO } from '@/api/generated/model'
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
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
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import { parseRelationshipPage } from '@/lib/user-relationship-state'
import { USER_LIST_PAGE_SIZE, userListLoginPath } from '@/lib/user-follow-state'

type RelationshipMode = 'blocked' | 'muted'

const MODE_COPY = {
  blocked: {
    title: '我的黑名单',
    icon: Ban,
    empty: '黑名单为空',
    emptyHint: '在 UP 主个人主页点击「拉黑」后，会出现在这里。',
    action: '解除拉黑',
    dialogTitle: '解除拉黑？',
    dialogDescription: '解除后可恢复正常互动，此前解除的关注关系不会自动恢复。',
  },
  muted: {
    title: '我的屏蔽列表',
    icon: EyeOff,
    empty: '屏蔽列表为空',
    emptyHint: '在 UP 主个人主页点击「屏蔽」后，会出现在这里。',
    action: '取消屏蔽',
    dialogTitle: '取消屏蔽？',
    dialogDescription: '取消后，该用户的投稿、评论和弹幕将重新出现在你的浏览列表中。',
  },
} as const

export default function RelationshipListPage({ mode }: { mode: RelationshipMode }) {
  const { status } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const [searchParams, setSearchParams] = useSearchParams()
  const page = parseRelationshipPage(searchParams.get('page'))
  const authenticated = status === 'AUTHENTICATED'

  const blockedQuery = useListMyBlockedUsers(
    { page, size: USER_LIST_PAGE_SIZE },
    { query: { enabled: authenticated && mode === 'blocked', staleTime: 0 } },
  )
  const mutedQuery = useListMyMutedUsers(
    { page, size: USER_LIST_PAGE_SIZE },
    { query: { enabled: authenticated && mode === 'muted', staleTime: 0 } },
  )
  const query = mode === 'blocked' ? blockedQuery : mutedQuery

  const unblockMutation = useUnblockUser()
  const unmuteMutation = useUnmuteUser()
  const [target, setTarget] = useState<UserSummaryVO | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const pending = unblockMutation.isPending || unmuteMutation.isPending
  const copy = MODE_COPY[mode]
  const ModeIcon = copy.icon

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

  const pageNumbers = useMemo(() => {
    const numbers: number[] = []
    const start = Math.max(1, Math.min(page - 2, totalPages - 4))
    const end = Math.min(totalPages, start + 4)
    for (let current = start; current <= end; current += 1) {
      numbers.push(current)
    }
    return numbers
  }, [page, totalPages])

  const goToPage = (targetPage: number) => {
    const next = Math.min(Math.max(targetPage, 1), totalPages)
    setSearchParams(next === 1 ? {} : { page: String(next) })
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: getListMyBlockedUsersQueryKey() })
    void queryClient.invalidateQueries({ queryKey: getListMyMutedUsersQueryKey() })
    if (target?.id) {
      void queryClient.invalidateQueries({
        queryKey: getGetUserSpaceQueryKey(Number(target.id)),
      })
    }
    void queryClient.invalidateQueries({ queryKey: ['/videos'] })
    void queryClient.invalidateQueries({ queryKey: ['/users'] })
  }

  const runAction = () => {
    const numericId = Number(target?.id)
    if (!Number.isInteger(numericId) || numericId <= 0 || pending) {
      return
    }
    setFeedback(null)
    setError(null)
    const options = {
      onSuccess: () => {
        setFeedback(mode === 'blocked' ? '已解除拉黑' : '已取消屏蔽')
      },
      onError: (mutationError: unknown) => {
        setError(
          mutationError instanceof ApiError ? mutationError.message : '操作失败，请稍后重试',
        )
      },
      onSettled: () => {
        setTarget(null)
        invalidate()
      },
    }
    if (mode === 'blocked') {
      unblockMutation.mutate({ userId: numericId }, options)
    } else {
      unmuteMutation.mutate({ userId: numericId }, options)
    }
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
          <ModeIcon className="size-5" />
          {copy.title}
        </h1>
        <div className="flex items-center gap-2">
          <Button asChild size="sm" variant={mode === 'blocked' ? 'default' : 'outline'}>
            <Link to="/blocked">我的黑名单</Link>
          </Button>
          <Button asChild size="sm" variant={mode === 'muted' ? 'default' : 'outline'}>
            <Link to="/muted">我的屏蔽</Link>
          </Button>
        </div>
      </div>

      <div className="text-xs text-muted-foreground">共 {total} 人</div>

      {feedback ? <p className="text-sm text-muted-foreground">{feedback}</p> : null}
      {error ? <p className="text-sm text-destructive">{error}</p> : null}

      {query.isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>{copy.title}加载失败</AlertTitle>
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
          <AlertTitle>{copy.empty}</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{copy.emptyHint}</span>
            <Button asChild variant="outline" size="sm" className="w-fit">
              <Link to="/">去逛逛</Link>
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!query.isError && users.length > 0 ? (
        <ul className="flex flex-col divide-y divide-border border-y border-border">
          {users.map((item, index) => {
            const targetId = item.id ?? ''
            return (
              <li
                key={targetId || index}
                className="flex flex-wrap items-center gap-3 py-3 sm:flex-nowrap"
              >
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
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  disabled={pending}
                  onClick={() => setTarget(item)}
                >
                  {copy.action}
                </Button>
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

      <AlertDialog
        open={target !== null}
        onOpenChange={(open) => {
          if (!open && !pending) {
            setTarget(null)
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{copy.dialogTitle}</AlertDialogTitle>
            <AlertDialogDescription>
              {copy.dialogDescription}
              {target?.nickname ? `（${target.nickname}）` : ''}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={pending}>取消</AlertDialogCancel>
            <Button type="button" disabled={pending} onClick={runAction}>
              {pending ? '处理中…' : copy.action}
            </Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
