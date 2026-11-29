import { useQuery } from '@tanstack/react-query'
import {
  AlertCircle,
  Film,
  MessageSquare,
  MessagesSquare,
  RotateCcw,
  UserPlus,
  Users,
  Video,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import { getAdminDashboard, type AdminDashboardStats } from '@/api/admin-dashboard'
import AdminPageHeader from '@/components/admin/AdminPageHeader'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { ApiError } from '@/lib/axios'
import { formatDateTime } from '@/lib/format'

const numberFormatter = new Intl.NumberFormat('zh-CN')

function formatCount(value: number): string {
  return numberFormatter.format(Number.isFinite(value) ? value : 0)
}

const STAT_CARDS = [
  { key: 'totalUsers', label: '全站用户', hint: '未删除用户总数', icon: Users },
  { key: 'totalVideos', label: '全站视频', hint: '未删除视频总数', icon: Video },
  { key: 'todayNewUsers', label: '今日新增用户', hint: '按北京时间自然日统计', icon: UserPlus },
  { key: 'todayNewVideos', label: '今日新增视频', hint: '按北京时间自然日统计', icon: Film },
  { key: 'totalComments', label: '全站评论', hint: '未删除评论总数', icon: MessageSquare },
  { key: 'totalDanmaku', label: '全站弹幕', hint: '未删除弹幕总数', icon: MessagesSquare },
] as const satisfies ReadonlyArray<{
  key: keyof AdminDashboardStats
  label: string
  hint: string
  icon: typeof Users
}>

function processingStatusLabel(status: string): string {
  const labels: Record<string, string> = {
    COMPLETED: '已发布',
    PROCESSING: '处理中',
    PENDING: '待处理',
    FAILED: '处理失败',
  }
  return labels[status] ?? status
}

function processingStatusVariant(status: string): 'secondary' | 'outline' | 'destructive' {
  if (status === 'COMPLETED') {
    return 'secondary'
  }
  if (status === 'FAILED') {
    return 'destructive'
  }
  return 'outline'
}

export default function AdminDashboardPage() {
  const { data, isPending, isError, error, refetch, isFetching } = useQuery({
    queryKey: ['admin-dashboard'],
    queryFn: getAdminDashboard,
    staleTime: 30_000,
  })

  if (isPending) {
    return (
      <div className="flex flex-col gap-5">
        <Skeleton className="h-12 w-full" />
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }).map((_, index) => (
            <Skeleton key={index} className="h-28 w-full" />
          ))}
        </div>
        <div className="grid gap-4 lg:grid-cols-2">
          <Skeleton className="h-72 w-full" />
          <Skeleton className="h-72 w-full" />
        </div>
      </div>
    )
  }

  if (isError) {
    return (
      <div className="flex flex-col gap-5">
        <AdminPageHeader title="管理首页" description="全站核心数据概览与最近动态" />
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>管理数据加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      </div>
    )
  }

  if (!data) {
    return null
  }

  const recentUsers = data.recentUsers
  const recentVideos = data.recentVideos

  return (
    <div className="flex flex-col gap-5">
      <AdminPageHeader
        title="管理首页"
        description={`统计日期 ${data.today}（Asia/Shanghai）`}
        actions={
          <Button variant="outline" size="sm" onClick={() => void refetch()} disabled={isFetching}>
            <RotateCcw data-icon="inline-start" />
            {isFetching ? '刷新中' : '刷新数据'}
          </Button>
        }
      />

      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3" aria-label="全站核心统计">
        {STAT_CARDS.map((card) => (
          <Card key={card.key}>
            <CardHeader className="flex flex-row items-center justify-between gap-2">
              <CardTitle className="text-sm font-medium text-muted-foreground">
                {card.label}
              </CardTitle>
              <card.icon className="size-4 text-muted-foreground" aria-hidden="true" />
            </CardHeader>
            <CardContent className="flex flex-col gap-1">
              <p className="text-2xl font-semibold tabular-nums">{formatCount(data.stats[card.key])}</p>
              <p className="text-xs text-muted-foreground">{card.hint}</p>
            </CardContent>
          </Card>
        ))}
      </section>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>最近注册用户</CardTitle>
          </CardHeader>
          <CardContent>
            {recentUsers.length === 0 ? (
              <Alert>
                <AlertTitle>暂无用户数据</AlertTitle>
                <AlertDescription>当前数据库中还没有未删除的用户。</AlertDescription>
              </Alert>
            ) : (
              <ul className="flex flex-col gap-3">
                {recentUsers.map((user) => (
                  <li key={user.id} className="flex items-center gap-3">
                    {user.avatarUrl ? (
                      <img
                        src={user.avatarUrl}
                        alt={user.nickname}
                        className="size-9 shrink-0 object-cover"
                      />
                    ) : (
                      <span className="flex size-9 shrink-0 items-center justify-center bg-secondary text-sm font-semibold text-secondary-foreground">
                        {Array.from(user.nickname)[0]?.toUpperCase() ?? ''}
                      </span>
                    )}
                    <div className="flex min-w-0 flex-1 flex-col">
                      <Link
                        to={`/space/${user.id}`}
                        className="truncate text-sm font-medium hover:underline"
                      >
                        {user.nickname}
                      </Link>
                      <span className="truncate text-xs text-muted-foreground">
                        @{user.username}
                      </span>
                    </div>
                    <span className="shrink-0 text-xs text-muted-foreground">
                      {formatDateTime(user.createdAt)}
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>最近投稿视频</CardTitle>
          </CardHeader>
          <CardContent>
            {recentVideos.length === 0 ? (
              <Alert>
                <AlertTitle>暂无投稿数据</AlertTitle>
                <AlertDescription>当前数据库中还没有未删除的视频。</AlertDescription>
              </Alert>
            ) : (
              <ul className="flex flex-col gap-3">
                {recentVideos.map((video) => (
                  <li key={video.id} className="flex items-center gap-3">
                    {video.coverUrl ? (
                      <img
                        src={video.coverUrl}
                        alt={video.title}
                        className="h-9 w-16 shrink-0 object-cover"
                      />
                    ) : (
                      <span className="flex h-9 w-16 shrink-0 items-center justify-center bg-muted text-muted-foreground">
                        <Film className="size-4" aria-hidden="true" />
                      </span>
                    )}
                    <div className="flex min-w-0 flex-1 flex-col">
                      <Link
                        to={`/video/${video.id}`}
                        className="truncate text-sm font-medium hover:underline"
                      >
                        {video.title}
                      </Link>
                      <span className="truncate text-xs text-muted-foreground">
                        {video.uploaderNickname ?? '未知投稿人'} ·{' '}
                        {formatDateTime(video.createdAt)}
                      </span>
                    </div>
                    <Badge variant={processingStatusVariant(video.processingStatus)}>
                      {processingStatusLabel(video.processingStatus)}
                    </Badge>
                  </li>
                ))}
              </ul>
            )}
          </CardContent>
        </Card>
      </div>
    </div>
  )
}
