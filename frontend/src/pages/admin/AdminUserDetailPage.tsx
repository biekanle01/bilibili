import { useMemo, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  AlertCircle,
  ArrowLeft,
  Ban,
  RotateCcw,
  ShieldAlert,
  Undo2,
} from 'lucide-react'
import {
  banAdminUser,
  getAdminUser,
  listAdminUserOperations,
  unbanAdminUser,
} from '@/api/admin-users'
import UserAvatar from '@/components/user/UserAvatar'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Field, FieldDescription, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Skeleton } from '@/components/ui/skeleton'
import { Textarea } from '@/components/ui/textarea'
import {
  ADMIN_USER_OPERATION_PAGE_SIZE,
  MAX_BAN_REASON_LENGTH,
  operationTypeLabel,
  parseUnbanReason,
  userStatusBadgeVariant,
  userStatusLabel,
  validateBanReason,
} from '@/lib/admin-user-state'
import { ApiError } from '@/lib/axios'
import { formatDateTime, formatPlayCount } from '@/lib/format'

/**
 * 管理员用户详情：现有用户资料与统计、封禁/解封操作、操作记录与最近投稿。
 * 只展示现有数据，不展示密码哈希、JWT 等敏感信息。
 */
export default function AdminUserDetailPage() {
  const { id } = useParams()
  const userId = id ?? ''
  const validId = /^\d+$/.test(userId) && Number(userId) > 0
  const queryClient = useQueryClient()

  const [opPage, setOpPage] = useState(1)
  const [banDialogOpen, setBanDialogOpen] = useState(false)
  const [unbanDialogOpen, setUnbanDialogOpen] = useState(false)
  const [banReason, setBanReason] = useState('')
  const [unbanReason, setUnbanReason] = useState('')
  const [reasonError, setReasonError] = useState<string | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)

  const detailQuery = useQuery({
    queryKey: ['admin-user', userId],
    queryFn: () => getAdminUser(userId),
    enabled: validId,
    staleTime: 10_000,
  })
  const operationsQuery = useQuery({
    queryKey: ['admin-user-operations', userId, opPage],
    queryFn: () => listAdminUserOperations(userId, opPage, ADMIN_USER_OPERATION_PAGE_SIZE),
    enabled: validId,
    staleTime: 10_000,
  })

  const banMutation = useMutation({
    mutationFn: (reason: string) => banAdminUser(userId, reason),
    onSuccess: (updated) => {
      queryClient.setQueryData(['admin-user', userId], updated)
      void queryClient.invalidateQueries({ queryKey: ['admin-users'] })
      void queryClient.invalidateQueries({ queryKey: ['admin-user-operations', userId] })
      setFeedback('用户已封禁，封禁操作已记录。')
      setBanDialogOpen(false)
      setBanReason('')
      setReasonError(null)
    },
    onError: (error) => {
      setReasonError(error instanceof ApiError ? error.message : '封禁失败，请稍后重试')
    },
  })

  const unbanMutation = useMutation({
    mutationFn: (reason?: string) => unbanAdminUser(userId, reason),
    onSuccess: (updated) => {
      queryClient.setQueryData(['admin-user', userId], updated)
      void queryClient.invalidateQueries({ queryKey: ['admin-users'] })
      void queryClient.invalidateQueries({ queryKey: ['admin-user-operations', userId] })
      setFeedback('用户已解封，解封操作已记录。')
      setUnbanDialogOpen(false)
      setUnbanReason('')
      setReasonError(null)
    },
    onError: (error) => {
      setReasonError(error instanceof ApiError ? error.message : '解封失败，请稍后重试')
    },
  })

  const totalOperationPages = useMemo(() => {
    const total = operationsQuery.data?.total ?? 0
    return Math.max(1, Math.ceil(total / ADMIN_USER_OPERATION_PAGE_SIZE))
  }, [operationsQuery.data?.total])

  const submitBan = () => {
    const result = validateBanReason(banReason)
    if (!result.ok) {
      setReasonError(result.message)
      return
    }
    setReasonError(null)
    banMutation.mutate(result.value)
  }

  const submitUnban = () => {
    const result = parseUnbanReason(unbanReason)
    if (!result.ok) {
      setReasonError(result.message)
      return
    }
    setReasonError(null)
    unbanMutation.mutate(result.value)
  }

  if (!validId) {
    return (
      <div className="flex flex-col gap-4">
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>用户不存在</AlertTitle>
          <AlertDescription>用户 ID 不合法。</AlertDescription>
        </Alert>
        <Button asChild variant="outline" className="w-fit">
          <Link to="/admin/users">返回用户列表</Link>
        </Button>
      </div>
    )
  }

  if (detailQuery.isPending) {
    return (
      <div className="flex flex-col gap-4">
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-56 w-full" />
      </div>
    )
  }

  if (detailQuery.isError || !detailQuery.data) {
    return (
      <div className="flex flex-col gap-4">
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>用户详情加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>
              {detailQuery.error instanceof ApiError
                ? detailQuery.error.message
                : '网络异常，请稍后重试'}
            </span>
            <div className="flex gap-2">
              <Button variant="outline" size="sm" onClick={() => void detailQuery.refetch()}>
                <RotateCcw data-icon="inline-start" />
                重试
              </Button>
              <Button asChild variant="outline" size="sm">
                <Link to="/admin/users">返回列表</Link>
              </Button>
            </div>
          </AlertDescription>
        </Alert>
      </div>
    )
  }

  const user = detailQuery.data
  const banned = user.status === 'BANNED'
  const protectedAdmin = user.role === 'ADMIN'
  const operations = operationsQuery.data?.list ?? []

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border pb-3">
        <div className="flex items-center gap-3">
          <UserAvatar src={user.avatarUrl} nickname={user.nickname} size="md" />
          <div className="flex min-w-0 flex-col gap-1">
            <h1 className="flex flex-wrap items-center gap-2 text-xl font-semibold">
              {user.nickname}
              <span className="text-sm font-normal text-muted-foreground">#{user.id}</span>
              {protectedAdmin ? <Badge variant="secondary">管理员</Badge> : null}
              <Badge variant={userStatusBadgeVariant(user.status)}>
                {userStatusLabel(user.status)}
              </Badge>
            </h1>
            <p className="text-xs text-muted-foreground">
              @{user.username} · 注册于 {formatDateTime(user.createdAt)}
            </p>
          </div>
        </div>
        <Button asChild variant="outline" size="sm">
          <Link to="/admin/users">
            <ArrowLeft data-icon="inline-start" />
            返回列表
          </Link>
        </Button>
      </div>

      {feedback ? (
        <Alert>
          <AlertTitle>操作结果</AlertTitle>
          <AlertDescription>{feedback}</AlertDescription>
        </Alert>
      ) : null}

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="投稿视频" value={user.videoCount} />
        <StatCard label="评论" value={user.commentCount} />
        <StatCard label="粉丝" value={user.followerCount} />
        <StatCard label="关注" value={user.followingCount} />
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>账号资料</CardTitle>
            <CardDescription>项目现有用户资料字段</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-2 text-sm">
            <InfoRow label="UID" value={`#${user.id}`} />
            <InfoRow label="登录名" value={user.username} />
            <InfoRow label="昵称" value={user.nickname} />
            <InfoRow label="个人简介" value={user.bio || '无'} />
            <InfoRow
              label="角色"
              value={protectedAdmin ? 'ADMIN（受保护）' : 'USER'}
            />
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>账号状态</CardTitle>
            <CardDescription>
              {banned ? '该用户当前处于封禁状态' : '该用户账号状态正常'}
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-4">
            {banned ? (
              <div className="flex flex-col gap-2 text-sm">
                <InfoRow label="封禁原因" value={user.banReason || '未记录'} />
                <InfoRow
                  label="封禁时间"
                  value={user.bannedAt ? formatDateTime(user.bannedAt) : '-'}
                />
                <InfoRow
                  label="操作管理员"
                  value={
                    user.bannedByNickname
                      ? `${user.bannedByNickname}${user.bannedBy ? ` (#${user.bannedBy})` : ''}`
                      : user.bannedBy
                        ? `#${user.bannedBy}`
                        : '-'
                  }
                />
              </div>
            ) : (
              <p className="text-sm text-muted-foreground">
                封禁后该用户将无法调用需要登录的接口，旧登录凭证也会立即失效；其视频、评论、弹幕与收藏保留不变。
              </p>
            )}
            {protectedAdmin ? (
              <Alert>
                <ShieldAlert />
                <AlertTitle>受保护的管理账号</AlertTitle>
                <AlertDescription>不允许通过用户管理封禁管理员账号。</AlertDescription>
              </Alert>
            ) : (
              <div className="flex flex-wrap gap-2">
                {banned ? (
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => {
                      setReasonError(null)
                      setUnbanDialogOpen(true)
                    }}
                  >
                    <Undo2 data-icon="inline-start" />
                    解封用户
                  </Button>
                ) : (
                  <Button
                    type="button"
                    variant="destructive"
                    onClick={() => {
                      setReasonError(null)
                      setBanDialogOpen(true)
                    }}
                  >
                    <Ban data-icon="inline-start" />
                    封禁用户
                  </Button>
                )}
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>最近投稿</CardTitle>
          <CardDescription>最近 {user.recentVideos.length} 条投稿</CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          {user.recentVideos.length === 0 ? (
            <p className="text-sm text-muted-foreground">该用户暂无投稿。</p>
          ) : (
            user.recentVideos.map((video) => (
              <div key={video.id} className="flex items-center gap-3 border-b border-border pb-3 last:border-0 last:pb-0">
                {video.coverUrl ? (
                  <img
                    src={video.coverUrl}
                    alt={video.title}
                    className="aspect-video w-24 shrink-0 object-cover"
                  />
                ) : (
                  <span className="flex aspect-video w-24 shrink-0 items-center justify-center bg-muted text-xs text-muted-foreground">
                    无封面
                  </span>
                )}
                <div className="flex min-w-0 flex-col gap-1">
                  <Link
                    to={`/video/${video.id}`}
                    className="truncate text-sm font-medium hover:text-primary"
                  >
                    {video.title}
                  </Link>
                  <span className="text-xs text-muted-foreground">
                    {formatPlayCount(video.playCount)} 播放 · {video.processingStatus} ·{' '}
                    {formatDateTime(video.createdAt)}
                  </span>
                </div>
              </div>
            ))
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>操作记录</CardTitle>
          <CardDescription>
            共 {operationsQuery.data?.total ?? 0} 条封禁/解封记录
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          {operationsQuery.isPending ? (
            <Skeleton className="h-24 w-full" />
          ) : operations.length === 0 ? (
            <p className="text-sm text-muted-foreground">暂无操作记录。</p>
          ) : (
            operations.map((operation) => (
              <div key={operation.id} className="flex flex-col gap-1 border-b border-border pb-3 last:border-0 last:pb-0">
                <div className="flex flex-wrap items-center gap-2 text-sm">
                  <Badge variant={operation.operationType === 'BAN' ? 'destructive' : 'outline'}>
                    {operationTypeLabel(operation.operationType)}
                  </Badge>
                  <span className="text-muted-foreground">
                    {operation.adminNickname ?? '管理员'}
                    {operation.adminUserId ? ` (#${operation.adminUserId})` : ''}
                  </span>
                  <span className="text-xs text-muted-foreground">
                    {formatDateTime(operation.createdAt)}
                  </span>
                </div>
                <p className="text-sm break-words">
                  原因：{operation.reason || '未填写'}
                </p>
              </div>
            ))
          )}

          {totalOperationPages > 1 ? (
            <div className="flex items-center justify-end gap-2">
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={opPage <= 1 || operationsQuery.isFetching}
                onClick={() => setOpPage((current) => Math.max(1, current - 1))}
              >
                上一页
              </Button>
              <span className="text-xs text-muted-foreground">
                {opPage} / {totalOperationPages}
              </span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={opPage >= totalOperationPages || operationsQuery.isFetching}
                onClick={() => setOpPage((current) => Math.min(totalOperationPages, current + 1))}
              >
                下一页
              </Button>
            </div>
          ) : null}
        </CardContent>
      </Card>

      <AlertDialog
        open={banDialogOpen}
        onOpenChange={(open) => {
          if (!banMutation.isPending) {
            setBanDialogOpen(open)
            if (!open) {
              setReasonError(null)
            }
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>确认封禁「{user.nickname}」？</AlertDialogTitle>
            <AlertDialogDescription>
              封禁后该用户无法继续使用需要登录的功能，旧登录凭证立即失效。其视频、评论、弹幕与收藏不会被删除。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="ban-reason">封禁原因</FieldLabel>
              <Textarea
                id="ban-reason"
                value={banReason}
                onChange={(event) => setBanReason(event.target.value)}
                placeholder="填写违规依据或说明"
                maxLength={MAX_BAN_REASON_LENGTH}
                rows={4}
              />
              <FieldDescription>{banReason.length}/{MAX_BAN_REASON_LENGTH}</FieldDescription>
            </Field>
          </FieldGroup>
          {reasonError ? (
            <p className="text-sm text-destructive" role="alert">
              {reasonError}
            </p>
          ) : null}
          <AlertDialogFooter>
            <AlertDialogCancel disabled={banMutation.isPending}>取消</AlertDialogCancel>
            <AlertDialogAction
              variant="destructive"
              disabled={banMutation.isPending}
              onClick={(event) => {
                event.preventDefault()
                submitBan()
              }}
            >
              {banMutation.isPending ? '提交中…' : '确认封禁'}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>

      <AlertDialog
        open={unbanDialogOpen}
        onOpenChange={(open) => {
          if (!unbanMutation.isPending) {
            setUnbanDialogOpen(open)
            if (!open) {
              setReasonError(null)
            }
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>确认解封「{user.nickname}」？</AlertDialogTitle>
            <AlertDialogDescription>
              解封后该用户可重新登录并使用需要登录的功能，本次操作将写入操作记录。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="unban-reason">解封原因（可选）</FieldLabel>
              <Textarea
                id="unban-reason"
                value={unbanReason}
                onChange={(event) => setUnbanReason(event.target.value)}
                placeholder="例如：申诉通过"
                maxLength={MAX_BAN_REASON_LENGTH}
                rows={3}
              />
              <FieldDescription>{unbanReason.length}/{MAX_BAN_REASON_LENGTH}</FieldDescription>
            </Field>
          </FieldGroup>
          {reasonError ? (
            <p className="text-sm text-destructive" role="alert">
              {reasonError}
            </p>
          ) : null}
          <AlertDialogFooter>
            <AlertDialogCancel disabled={unbanMutation.isPending}>取消</AlertDialogCancel>
            <AlertDialogAction
              disabled={unbanMutation.isPending}
              onClick={(event) => {
                event.preventDefault()
                submitUnban()
              }}
            >
              {unbanMutation.isPending ? '提交中…' : '确认解封'}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}

function StatCard({ label, value }: { label: string; value: number }) {
  return (
    <Card>
      <CardContent className="flex flex-col gap-1">
        <span className="text-xs text-muted-foreground">{label}</span>
        <span className="text-2xl font-semibold">{value}</span>
      </CardContent>
    </Card>
  )
}

function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between gap-3">
      <span className="text-muted-foreground">{label}</span>
      <span className="max-w-72 text-right break-words">{value}</span>
    </div>
  )
}
