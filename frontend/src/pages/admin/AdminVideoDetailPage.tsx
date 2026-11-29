import { useMemo, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  AlertCircle,
  ArrowLeft,
  Ban,
  ExternalLink,
  RotateCcw,
  Undo2,
} from 'lucide-react'
import {
  getAdminVideo,
  listAdminVideoOperations,
  restoreAdminVideo,
  takedownAdminVideo,
} from '@/api/admin-videos'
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
  ADMIN_VIDEO_OPERATION_PAGE_SIZE,
  MAX_VIDEO_TAKEDOWN_REASON_LENGTH,
  operationTypeLabel,
  parseRestoreReason,
  processingStatusLabel,
  reviewStatusBadgeVariant,
  reviewStatusLabel,
  validateTakedownReason,
  visibilityStatusBadgeVariant,
  visibilityStatusLabel,
} from '@/lib/admin-video-state'
import { ApiError } from '@/lib/axios'
import { formatDateTime, formatDuration, formatPlayCount } from '@/lib/format'

/**
 * 管理员视频详情：现有视频资料、互动统计、处理与审核状态、下架/恢复操作与操作记录。
 * 播放能力复用现有公开播放地址与清晰度版本，不重复实现播放器。
 */
export default function AdminVideoDetailPage() {
  const { id } = useParams()
  const videoId = id ?? ''
  const validId = /^\d+$/.test(videoId) && Number(videoId) > 0
  const queryClient = useQueryClient()

  const [opPage, setOpPage] = useState(1)
  const [takedownDialogOpen, setTakedownDialogOpen] = useState(false)
  const [restoreDialogOpen, setRestoreDialogOpen] = useState(false)
  const [takedownReason, setTakedownReason] = useState('')
  const [restoreReason, setRestoreReason] = useState('')
  const [reasonError, setReasonError] = useState<string | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)

  const detailQuery = useQuery({
    queryKey: ['admin-video', videoId],
    queryFn: () => getAdminVideo(videoId),
    enabled: validId,
    staleTime: 10_000,
  })
  const operationsQuery = useQuery({
    queryKey: ['admin-video-operations', videoId, opPage],
    queryFn: () => listAdminVideoOperations(videoId, opPage, ADMIN_VIDEO_OPERATION_PAGE_SIZE),
    enabled: validId,
    staleTime: 10_000,
  })

  const takedownMutation = useMutation({
    mutationFn: (reason: string) => takedownAdminVideo(videoId, reason),
    onSuccess: (updated) => {
      queryClient.setQueryData(['admin-video', videoId], updated)
      void queryClient.invalidateQueries({ queryKey: ['admin-videos'] })
      void queryClient.invalidateQueries({ queryKey: ['admin-video-operations', videoId] })
      setFeedback('视频已下架，下架操作已记录。普通用户将无法通过详情、播放与搜索访问该视频。')
      setTakedownDialogOpen(false)
      setTakedownReason('')
      setReasonError(null)
    },
    onError: (error) => {
      setReasonError(error instanceof ApiError ? error.message : '下架失败，请稍后重试')
    },
  })

  const restoreMutation = useMutation({
    mutationFn: (reason?: string) => restoreAdminVideo(videoId, reason),
    onSuccess: (updated) => {
      queryClient.setQueryData(['admin-video', videoId], updated)
      void queryClient.invalidateQueries({ queryKey: ['admin-videos'] })
      void queryClient.invalidateQueries({ queryKey: ['admin-video-operations', videoId] })
      setFeedback('视频已恢复，恢复操作已记录。是否可播放仍取决于原有处理状态。')
      setRestoreDialogOpen(false)
      setRestoreReason('')
      setReasonError(null)
    },
    onError: (error) => {
      setReasonError(error instanceof ApiError ? error.message : '恢复失败，请稍后重试')
    },
  })

  const totalOperationPages = useMemo(() => {
    const total = operationsQuery.data?.total ?? 0
    return Math.max(1, Math.ceil(total / ADMIN_VIDEO_OPERATION_PAGE_SIZE))
  }, [operationsQuery.data?.total])

  const submitTakedown = () => {
    const result = validateTakedownReason(takedownReason)
    if (!result.ok) {
      setReasonError(result.message)
      return
    }
    setReasonError(null)
    takedownMutation.mutate(result.value)
  }

  const submitRestore = () => {
    const result = parseRestoreReason(restoreReason)
    if (!result.ok) {
      setReasonError(result.message)
      return
    }
    setReasonError(null)
    restoreMutation.mutate(result.value)
  }

  if (!validId) {
    return (
      <div className="flex flex-col gap-4">
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>视频不存在</AlertTitle>
          <AlertDescription>视频 ID 不合法。</AlertDescription>
        </Alert>
        <Button asChild variant="outline" className="w-fit">
          <Link to="/admin/videos">返回视频列表</Link>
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
          <AlertTitle>视频详情加载失败</AlertTitle>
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
                <Link to="/admin/videos">返回列表</Link>
              </Button>
            </div>
          </AlertDescription>
        </Alert>
      </div>
    )
  }

  const video = detailQuery.data
  const hidden = video.visibilityStatus === 'HIDDEN'
  const playable =
    video.processingStatus === 'COMPLETED' && video.reviewStatus === 'APPROVED' && !hidden
  const operations = operationsQuery.data?.list ?? []

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border pb-3">
        <div className="flex min-w-0 items-center gap-3">
          {video.coverUrl ? (
            <img
              src={video.coverUrl}
              alt={video.title}
              className="aspect-video w-28 shrink-0 object-cover"
            />
          ) : (
            <span className="flex aspect-video w-28 shrink-0 items-center justify-center bg-muted text-xs text-muted-foreground">
              无封面
            </span>
          )}
          <div className="flex min-w-0 flex-col gap-1">
            <h1 className="flex flex-wrap items-center gap-2 text-xl font-semibold">
              <span className="break-words">{video.title}</span>
              <span className="text-sm font-normal text-muted-foreground">#{video.id}</span>
            </h1>
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant={reviewStatusBadgeVariant(video.reviewStatus)}>
                {reviewStatusLabel(video.reviewStatus)}
              </Badge>
              <Badge variant={visibilityStatusBadgeVariant(video.visibilityStatus)}>
                {visibilityStatusLabel(video.visibilityStatus)}
              </Badge>
              <span className="text-xs text-muted-foreground">
                {processingStatusLabel(video.processingStatus)}
              </span>
            </div>
            <p className="text-xs text-muted-foreground">
              投稿于 {formatDateTime(video.createdAt)}
            </p>
          </div>
        </div>
        <Button asChild variant="outline" size="sm">
          <Link to="/admin/videos">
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
        <StatCard label="播放量" value={formatPlayCount(video.playCount)} />
        <StatCard label="点赞量" value={String(video.likeCount)} />
        <StatCard label="收藏量" value={String(video.favoriteCount)} />
        <StatCard
          label="时长"
          value={video.durationSec ? formatDuration(video.durationSec) : '-'}
        />
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>视频资料</CardTitle>
            <CardDescription>现有视频详情字段</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-2 text-sm">
            <InfoRow label="视频 ID" value={`#${video.id}`} />
            <InfoRow label="分类" value={video.categoryName ?? '未分类'} />
            <InfoRow label="时长" value={video.durationSec ? formatDuration(video.durationSec) : '-'} />
            <div className="flex flex-col gap-1 border-t border-border pt-2">
              <span className="text-muted-foreground">简介</span>
              <p className="break-words whitespace-pre-wrap">
                {video.description?.trim() || '无简介'}
              </p>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>投稿用户</CardTitle>
            <CardDescription>视频归属账号</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3 text-sm">
            <div className="flex items-center gap-2">
              <UserAvatar
                src={video.uploaderAvatarUrl}
                nickname={video.uploaderNickname ?? '用户'}
                size="sm"
              />
              <div className="flex min-w-0 flex-col">
                <span className="truncate font-medium">{video.uploaderNickname ?? '未知用户'}</span>
                <span className="truncate text-xs text-muted-foreground">
                  {video.uploaderUsername ? `@${video.uploaderUsername}` : '账号信息不可用'}
                </span>
              </div>
            </div>
            <InfoRow label="UID" value={video.userId ?? '-'} />
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>状态</CardTitle>
            <CardDescription>审核、处理与可见状态相互独立</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-2 text-sm">
            <InfoRow label="审核状态" value={reviewStatusLabel(video.reviewStatus)} />
            <InfoRow label="处理状态" value={processingStatusLabel(video.processingStatus)} />
            <InfoRow label="可见状态" value={visibilityStatusLabel(video.visibilityStatus)} />
            {video.processingError ? (
              <InfoRow label="处理失败原因" value={video.processingError} />
            ) : null}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>预览</CardTitle>
            <CardDescription>复用现有播放地址，不重复实现播放器</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-2 text-sm">
            {video.videoUrl ? (
              <Button asChild variant="outline" size="sm" className="w-fit">
                <a href={video.videoUrl} target="_blank" rel="noreferrer">
                  <ExternalLink data-icon="inline-start" />
                  打开播放地址
                </a>
              </Button>
            ) : (
              <p className="text-muted-foreground">暂无可用播放地址。</p>
            )}
            {playable ? (
              <Button asChild variant="ghost" size="sm" className="w-fit">
                <Link to={`/video/${video.id}`}>查看前台详情页</Link>
              </Button>
            ) : (
              <p className="text-xs text-muted-foreground">
                该视频当前不满足前台可访问条件（需处理完成、审核通过且未下架）。
              </p>
            )}
            {video.qualities.length > 0 ? (
              <div className="flex flex-wrap gap-2 border-t border-border pt-2">
                {video.qualities.map((quality) => (
                  <Badge key={quality.label} variant="outline">
                    {quality.label}
                  </Badge>
                ))}
              </div>
            ) : null}
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>视频管理</CardTitle>
          <CardDescription>
            下架只限制访问，不删除原始视频文件；恢复不会改变处理状态。
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-wrap gap-2">
          {hidden ? (
            <Button
              type="button"
              variant="outline"
              onClick={() => {
                setReasonError(null)
                setRestoreDialogOpen(true)
              }}
            >
              <Undo2 data-icon="inline-start" />
              恢复视频
            </Button>
          ) : (
            <Button
              type="button"
              variant="destructive"
              onClick={() => {
                setReasonError(null)
                setTakedownDialogOpen(true)
              }}
            >
              <Ban data-icon="inline-start" />
              下架视频
            </Button>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>操作记录</CardTitle>
          <CardDescription>
            共 {operationsQuery.data?.total ?? 0} 条下架/恢复记录
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          {operationsQuery.isPending ? (
            <Skeleton className="h-24 w-full" />
          ) : operations.length === 0 ? (
            <p className="text-sm text-muted-foreground">暂无操作记录。</p>
          ) : (
            operations.map((operation) => (
              <div
                key={operation.id}
                className="flex flex-col gap-1 border-b border-border pb-3 last:border-0 last:pb-0"
              >
                <div className="flex flex-wrap items-center gap-2 text-sm">
                  <Badge variant={operation.operationType === 'TAKEDOWN' ? 'destructive' : 'outline'}>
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
                <p className="text-sm break-words">原因：{operation.reason || '未填写'}</p>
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
        open={takedownDialogOpen}
        onOpenChange={(open) => {
          if (!takedownMutation.isPending) {
            setTakedownDialogOpen(open)
            if (!open) {
              setReasonError(null)
            }
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>确认下架「{video.title}」？</AlertDialogTitle>
            <AlertDialogDescription>
              下架后普通用户将无法通过视频详情、播放与搜索访问该视频。原始视频文件与业务数据不会被删除，操作管理员与时间会写入操作记录。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="takedown-reason">下架原因</FieldLabel>
              <Textarea
                id="takedown-reason"
                value={takedownReason}
                onChange={(event) => setTakedownReason(event.target.value)}
                placeholder="填写违规依据或说明"
                maxLength={MAX_VIDEO_TAKEDOWN_REASON_LENGTH}
                rows={4}
              />
              <FieldDescription>
                {takedownReason.length}/{MAX_VIDEO_TAKEDOWN_REASON_LENGTH}
              </FieldDescription>
            </Field>
          </FieldGroup>
          {reasonError ? (
            <p className="text-sm text-destructive" role="alert">
              {reasonError}
            </p>
          ) : null}
          <AlertDialogFooter>
            <AlertDialogCancel disabled={takedownMutation.isPending}>取消</AlertDialogCancel>
            <AlertDialogAction
              variant="destructive"
              disabled={takedownMutation.isPending}
              onClick={(event) => {
                event.preventDefault()
                submitTakedown()
              }}
            >
              {takedownMutation.isPending ? '提交中…' : '确认下架'}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>

      <AlertDialog
        open={restoreDialogOpen}
        onOpenChange={(open) => {
          if (!restoreMutation.isPending) {
            setRestoreDialogOpen(open)
            if (!open) {
              setReasonError(null)
            }
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>确认恢复「{video.title}」？</AlertDialogTitle>
            <AlertDialogDescription>
              恢复后视频重新对普通用户可见，是否可正常播放仍由原有处理状态与审核状态决定，本次操作将写入操作记录。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="restore-reason">恢复原因（可选）</FieldLabel>
              <Textarea
                id="restore-reason"
                value={restoreReason}
                onChange={(event) => setRestoreReason(event.target.value)}
                placeholder="例如：申诉通过"
                maxLength={MAX_VIDEO_TAKEDOWN_REASON_LENGTH}
                rows={3}
              />
              <FieldDescription>
                {restoreReason.length}/{MAX_VIDEO_TAKEDOWN_REASON_LENGTH}
              </FieldDescription>
            </Field>
          </FieldGroup>
          {reasonError ? (
            <p className="text-sm text-destructive" role="alert">
              {reasonError}
            </p>
          ) : null}
          <AlertDialogFooter>
            <AlertDialogCancel disabled={restoreMutation.isPending}>取消</AlertDialogCancel>
            <AlertDialogAction
              disabled={restoreMutation.isPending}
              onClick={(event) => {
                event.preventDefault()
                submitRestore()
              }}
            >
              {restoreMutation.isPending ? '提交中…' : '确认恢复'}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}

function StatCard({ label, value }: { label: string; value: string }) {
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
