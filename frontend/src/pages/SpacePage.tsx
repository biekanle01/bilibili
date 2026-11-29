import { useMemo } from 'react'
import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom'
import { AlertCircle, CalendarDays, RotateCcw, UserRound } from 'lucide-react'
import { useListUserVideos, useGetUserSpace } from '@/api/generated/space/space'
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
import UserRelationshipActions from '@/components/user/UserRelationshipActions'
import VideoCard from '@/components/video/VideoCard'
import VideoGridSkeleton from '@/components/video/VideoGridSkeleton'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { formatDateTime } from '@/lib/format'
import { USER_LIST_PAGE_SIZE, parseUserListPage } from '@/lib/user-follow-state'

export default function SpacePage() {
  const { userId } = useParams<{ userId: string }>()
  const location = useLocation()
  const { status } = useAuth()
  const [searchParams, setSearchParams] = useSearchParams()
  const numericId = Number(userId)
  const hasValidId = Number.isInteger(numericId) && numericId > 0
  const page = parseUserListPage(searchParams.get('page'))

  const profileQuery = useGetUserSpace(numericId, {
    query: { enabled: hasValidId, staleTime: 30_000 },
  })
  const videosQuery = useListUserVideos(
    numericId,
    { page, size: USER_LIST_PAGE_SIZE },
    { query: { enabled: hasValidId && profileQuery.isSuccess, staleTime: 30_000 } },
  )

  const profileNotFound =
    !hasValidId ||
    (profileQuery.error instanceof ApiError &&
      (profileQuery.error.code === 40401 || profileQuery.error.status === 404))

  const total = videosQuery.data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / USER_LIST_PAGE_SIZE))
  const videos = videosQuery.data?.list ?? []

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

  if (!hasValidId || profileNotFound) {
    return (
      <div className="flex min-h-[50vh] flex-col items-center justify-center gap-4 text-center">
        <p className="text-lg font-semibold">用户不存在或已注销</p>
        <p className="text-sm text-muted-foreground">请检查链接是否正确。</p>
        <Button asChild>
          <Link to="/">返回首页</Link>
        </Button>
      </div>
    )
  }

  if (profileQuery.isPending) {
    return (
      <div className="flex flex-col gap-6">
        <div className="flex items-center gap-4">
          <Skeleton className="size-24" />
          <div className="flex flex-1 flex-col gap-2">
            <Skeleton className="h-6 w-40" />
            <Skeleton className="h-4 w-64" />
            <Skeleton className="h-4 w-32" />
          </div>
        </div>
        <VideoGridSkeleton />
      </div>
    )
  }

  if (profileQuery.isError || !profileQuery.data) {
    return (
      <Alert variant="destructive">
        <AlertCircle />
        <AlertTitle>个人主页加载失败</AlertTitle>
        <AlertDescription className="flex flex-col gap-3">
          <span>
            {profileQuery.error instanceof ApiError
              ? profileQuery.error.message
              : '网络异常，请稍后重试'}
          </span>
          <Button
            variant="outline"
            size="sm"
            className="w-fit"
            onClick={() => void profileQuery.refetch()}
          >
            <RotateCcw data-icon="inline-start" />
            重试
          </Button>
        </AlertDescription>
      </Alert>
    )
  }

  const profile = profileQuery.data
  const loginPath = `/login?redirect=${encodeURIComponent(location.pathname + location.search)}`
  const followed = profile.followed ?? false
  const blocked = profile.blocked ?? false
  const muted = profile.muted ?? false

  return (
    <div className="flex flex-col gap-6">
      <section className="flex flex-col gap-4 border-b border-border pb-5 sm:flex-row sm:items-start">
        <UserAvatar
          src={profile.avatarUrl}
          nickname={profile.nickname}
          size="lg"
          className="mx-auto sm:mx-0"
        />
        <div className="flex min-w-0 flex-1 flex-col gap-2">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h1 className="flex items-center gap-2 text-xl font-semibold">
              <UserRound className="size-5 text-muted-foreground" />
              {profile.nickname ?? '未命名用户'}
            </h1>
            {profile.self ? (
              <Button asChild variant="outline" size="sm">
                <Link to="/profile">编辑资料</Link>
              </Button>
            ) : status === 'AUTHENTICATED' ? (
              <div className="flex flex-wrap items-center gap-2">
                {!blocked ? (
                  <UserFollowButton targetUserId={numericId} followed={followed} />
                ) : null}
                <UserRelationshipActions
                  targetUserId={numericId}
                  blocked={blocked}
                  muted={muted}
                />
              </div>
            ) : status === 'ANONYMOUS' ? (
              <Button asChild size="sm">
                <Link to={loginPath}>关注</Link>
              </Button>
            ) : null}
          </div>

          <p className="max-w-2xl text-sm leading-relaxed text-muted-foreground">
            {profile.bio?.trim() ? profile.bio : '这个人很懒，还没有填写简介'}
          </p>

          <div className="flex flex-wrap items-center gap-4 text-sm">
            <span className="text-muted-foreground">
              关注 <span className="font-medium text-foreground">{profile.followingCount ?? 0}</span>
            </span>
            <span className="text-muted-foreground">
              粉丝 <span className="font-medium text-foreground">{profile.followerCount ?? 0}</span>
            </span>
            <span className="text-muted-foreground">
              投稿 <span className="font-medium text-foreground">{profile.videoCount ?? 0}</span>
            </span>
            {profile.self ? (
              <span className="flex items-center gap-2 text-xs">
                <Link to="/following" className="text-primary hover:underline">
                  我的关注
                </Link>
                <Link to="/followers" className="text-primary hover:underline">
                  我的粉丝
                </Link>
                <Link to="/blocked" className="text-primary hover:underline">
                  我的黑名单
                </Link>
                <Link to="/muted" className="text-primary hover:underline">
                  我的屏蔽
                </Link>
              </span>
            ) : null}
          </div>

          {blocked ? (
            <Alert>
              <AlertTitle>已拉黑该用户</AlertTitle>
              <AlertDescription>
                拉黑关系限制双方关注、评论与弹幕互动，你仍可以在上方解除拉黑。
              </AlertDescription>
            </Alert>
          ) : null}
          {muted ? (
            <Alert>
              <AlertTitle>已屏蔽该用户</AlertTitle>
              <AlertDescription>
                该用户的投稿、评论和弹幕已从你的浏览列表中隐藏，你仍可以在上方取消屏蔽。
              </AlertDescription>
            </Alert>
          ) : null}

          {profile.createdAt ? (
            <span className="flex items-center gap-1 text-xs text-muted-foreground">
              <CalendarDays className="size-3.5" />
              注册于 {formatDateTime(profile.createdAt)}
            </span>
          ) : null}
        </div>
      </section>

      <section className="flex flex-col gap-4">
        <div className="flex items-end justify-between border-b border-border pb-2">
          <h2 className="text-base font-semibold">投稿</h2>
          <span className="text-xs text-muted-foreground">共 {total} 个视频</span>
        </div>

        {videosQuery.isPending ? <VideoGridSkeleton /> : null}

        {videosQuery.isError ? (
          <Alert variant="destructive">
            <AlertCircle />
            <AlertTitle>投稿加载失败</AlertTitle>
            <AlertDescription className="flex flex-col gap-3">
              <span>
                {videosQuery.error instanceof ApiError
                  ? videosQuery.error.message
                  : '网络异常，请稍后重试'}
              </span>
              <Button
                variant="outline"
                size="sm"
                className="w-fit"
                onClick={() => void videosQuery.refetch()}
              >
                <RotateCcw data-icon="inline-start" />
                重试
              </Button>
            </AlertDescription>
          </Alert>
        ) : null}

        {!videosQuery.isPending && !videosQuery.isError && videos.length === 0 ? (
          <Alert>
            <AlertTitle>{muted ? '已屏蔽该用户' : '还没有投稿'}</AlertTitle>
            <AlertDescription>
              {muted
                ? '取消屏蔽后即可查看该用户的投稿。'
                : '该用户发布视频后会展示在这里。'}
            </AlertDescription>
          </Alert>
        ) : null}

        {!videosQuery.isError && videos.length > 0 ? (
          <div className="grid grid-cols-2 gap-x-4 gap-y-6 lg:grid-cols-4">
            {videos.map((video, index) => (
              <VideoCard key={video.id ?? index} video={video} />
            ))}
          </div>
        ) : null}

        {!videosQuery.isError && totalPages > 1 ? (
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
      </section>
    </div>
  )
}
