import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import {
  AlertCircle,
  ArrowLeft,
  CheckCircle2,
  RotateCcw,
  ShieldCheck,
  XCircle,
} from 'lucide-react'
import {
  getGetAdminDanmakuReportQueryKey,
  getListAdminDanmakuReportsQueryKey,
  useGetAdminDanmakuReport,
  useReviewAdminDanmakuReport,
} from '@/api/generated/admin-danmaku-report/admin-danmaku-report'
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
import { ApiError } from '@/lib/axios'
import {
  buildReviewRequest,
  canReviewReport,
  reportStatusBadgeVariant,
  reportStatusLabel,
  type ReviewResult,
} from '@/lib/admin-report-state'
import { formatDateTime } from '@/lib/format'

export default function AdminDanmakuReportDetailPage() {
  const { id } = useParams()
  const reportId = Number(id)
  const validId = Number.isInteger(reportId) && reportId > 0
  const queryClient = useQueryClient()
  const [note, setNote] = useState('')
  const [pendingAction, setPendingAction] = useState<ReviewResult | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)

  const { data, isPending, isError, error, refetch } = useGetAdminDanmakuReport(reportId, {
    query: { enabled: validId, staleTime: 15_000 },
  })
  const review = useReviewAdminDanmakuReport()

  if (!validId) {
    return (
      <div className="flex flex-col gap-4">
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>举报不存在</AlertTitle>
          <AlertDescription>举报 ID 不合法。</AlertDescription>
        </Alert>
        <Button asChild variant="outline" className="w-fit">
          <Link to="/admin/danmaku-reports">返回举报列表</Link>
        </Button>
      </div>
    )
  }

  if (isPending) {
    return (
      <div className="flex flex-col gap-4">
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-56 w-full" />
      </div>
    )
  }

  if (isError || !data) {
    return (
      <div className="flex flex-col gap-4">
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>举报详情加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <div className="flex gap-2">
              <Button variant="outline" size="sm" onClick={() => void refetch()}>
                <RotateCcw data-icon="inline-start" />
                重试
              </Button>
              <Button asChild variant="outline" size="sm">
                <Link to="/admin/danmaku-reports">返回列表</Link>
              </Button>
            </div>
          </AlertDescription>
        </Alert>
      </div>
    )
  }

  const reviewable = canReviewReport(data.status)

  const submitReview = (result: ReviewResult) => {
    review.mutate(
      { id: reportId, data: buildReviewRequest(result, note) },
      {
        onSuccess: (updated) => {
          queryClient.setQueryData(getGetAdminDanmakuReportQueryKey(reportId), updated)
          void queryClient.invalidateQueries({
            queryKey: getListAdminDanmakuReportsQueryKey(),
          })
          setFeedback(result === 'APPROVED' ? '举报已成立，弹幕已按规范删除。' : '举报已驳回。')
          setPendingAction(null)
          setNote('')
        },
        onError: (mutationError) => {
          setFeedback(
            mutationError instanceof ApiError
              ? mutationError.message
              : '审核失败，请稍后重试',
          )
          setPendingAction(null)
          void queryClient.invalidateQueries({
            queryKey: getGetAdminDanmakuReportQueryKey(reportId),
          })
        },
      },
    )
  }

  const confirmTitle =
    pendingAction === 'APPROVED' ? '确认举报成立？' : '确认驳回该举报？'
  const confirmDescription =
    pendingAction === 'APPROVED'
      ? '确认后将删除被举报弹幕，并记录本次审核；该操作不可撤销。'
      : '驳回后该弹幕保持正常展示，并记录本次审核结果。'

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border pb-3">
        <div className="flex flex-col gap-1">
          <h1 className="flex items-center gap-2 text-xl font-semibold">
            <ShieldCheck />
            举报详情 #{data.id}
          </h1>
          <p className="text-xs text-muted-foreground">
            提交于 {data.createdAt ? formatDateTime(data.createdAt) : '-'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Badge variant={reportStatusBadgeVariant(data.status)}>
            {reportStatusLabel(data.status)}
          </Badge>
          <Button asChild variant="outline" size="sm">
            <Link to="/admin/danmaku-reports">
              <ArrowLeft data-icon="inline-start" />
              返回列表
            </Link>
          </Button>
        </div>
      </div>

      {feedback ? (
        <Alert>
          <AlertTitle>操作结果</AlertTitle>
          <AlertDescription>{feedback}</AlertDescription>
        </Alert>
      ) : null}

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>被举报弹幕</CardTitle>
            <CardDescription>
              {data.danmakuDeleted ? '该弹幕已被删除' : '弹幕当前仍正常展示'}
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3">
            <blockquote className="border-l-2 border-primary bg-muted px-3 py-2 text-sm break-words">
              {data.danmakuContent ?? '弹幕内容不可用'}
            </blockquote>
            <dl className="flex flex-col gap-2 text-sm">
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">举报原因</dt>
                <dd className="text-right">{data.reason}</dd>
              </div>
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">补充说明</dt>
                <dd className="max-w-72 text-right break-words">
                  {data.description || '无'}
                </dd>
              </div>
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">举报人</dt>
                <dd>{data.reporterNickname ?? '已注销用户'}</dd>
              </div>
            </dl>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>所属视频</CardTitle>
            <CardDescription>点击可查看视频详情</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3">
            {data.videoCoverUrl ? (
              <img
                src={data.videoCoverUrl}
                alt={data.videoTitle ?? '视频封面'}
                className="aspect-video w-full object-cover"
              />
            ) : null}
            <Link
              to={data.videoId ? `/video/${data.videoId}` : '#'}
              className="text-sm font-medium hover:text-primary"
            >
              {data.videoTitle ?? '视频不可用'}
            </Link>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>审核信息</CardTitle>
          <CardDescription>
            {reviewable ? '请核对弹幕内容后提交审核结果' : '该举报已完成审核，仅可查看'}
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          {!reviewable ? (
            <dl className="flex flex-col gap-2 text-sm">
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">审核管理员</dt>
                <dd>
                  {data.reviewerNickname ?? '管理员'}
                  {data.reviewerUserId ? ` (#${data.reviewerUserId})` : ''}
                </dd>
              </div>
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">审核时间</dt>
                <dd>{data.reviewedAt ? formatDateTime(data.reviewedAt) : '-'}</dd>
              </div>
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">审核备注</dt>
                <dd className="max-w-72 text-right break-words">{data.reviewNote || '无'}</dd>
              </div>
            </dl>
          ) : (
            <FieldGroup>
              <Field>
                <FieldLabel htmlFor="review-note">审核备注（可选）</FieldLabel>
                <Textarea
                  id="review-note"
                  value={note}
                  onChange={(event) => setNote(event.target.value)}
                  placeholder="填写审核依据或补充说明"
                  maxLength={500}
                  rows={4}
                />
                <FieldDescription>{note.length}/500</FieldDescription>
              </Field>
              <div className="flex flex-col gap-2 sm:flex-row">
                <Button
                  type="button"
                  variant="destructive"
                  disabled={review.isPending}
                  onClick={() => setPendingAction('APPROVED')}
                >
                  <CheckCircle2 data-icon="inline-start" />
                  确认举报成立
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  disabled={review.isPending}
                  onClick={() => setPendingAction('REJECTED')}
                >
                  <XCircle data-icon="inline-start" />
                  驳回举报
                </Button>
              </div>
            </FieldGroup>
          )}
        </CardContent>
      </Card>

      <AlertDialog
        open={pendingAction !== null}
        onOpenChange={(open) => {
          if (!open && !review.isPending) {
            setPendingAction(null)
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{confirmTitle}</AlertDialogTitle>
            <AlertDialogDescription>{confirmDescription}</AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={review.isPending}>取消</AlertDialogCancel>
            <AlertDialogAction
              variant={pendingAction === 'APPROVED' ? 'destructive' : 'default'}
              disabled={review.isPending}
              onClick={(event) => {
                event.preventDefault()
                if (pendingAction) {
                  submitReview(pendingAction)
                }
              }}
            >
              {review.isPending ? '提交中…' : '确认'}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
