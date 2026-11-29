import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertCircle, ArrowLeft, MessageSquare, ShieldCheck, Trash2 } from 'lucide-react'
import {
  deleteAdminComment,
  getAdminComment,
  listAdminCommentOperations,
  type AdminCommentContextVO,
} from '@/api/admin-comments'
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
  canDeleteComment,
  commentStatusBadgeVariant,
  commentStatusLabel,
  isValidDeleteReason,
  operationActionLabel,
} from '@/lib/admin-comment-state'
import { formatDateTime } from '@/lib/format'

function ContextCard({
  title,
  comment,
  emptyText,
}: {
  title: string
  comment: AdminCommentContextVO | null
  emptyText?: string
}) {
  if (!comment) {
    return emptyText ? (
      <Card>
        <CardHeader>
          <CardTitle>{title}</CardTitle>
          <CardDescription>{emptyText}</CardDescription>
        </CardHeader>
      </Card>
    ) : null
  }
  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex flex-wrap items-center justify-between gap-2">
          <span>{title}</span>
          <Badge variant={commentStatusBadgeVariant(comment.deleted ? 'DELETED' : 'ACTIVE')}>
            {commentStatusLabel(comment.deleted ? 'DELETED' : 'ACTIVE')}
          </Badge>
        </CardTitle>
        <CardDescription>
          <Link to={`/space/${comment.userId}`} className="hover:text-primary">
            {comment.nickname}
          </Link>
          {` · UID ${comment.userId} · ${formatDateTime(comment.createdAt)}`}
        </CardDescription>
      </CardHeader>
      <CardContent>
        <p className="text-sm break-words">{comment.content}</p>
      </CardContent>
    </Card>
  )
}

export default function AdminCommentDetailPage() {
  const { id } = useParams()
  const commentId = Number(id)
  const validId = Number.isInteger(commentId) && commentId > 0
  const queryClient = useQueryClient()
  const [reason, setReason] = useState('')
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [feedback, setFeedback] = useState<string | null>(null)

  const detailQuery = useQuery({
    queryKey: ['admin-comment', commentId],
    queryFn: () => getAdminComment(commentId),
    enabled: validId,
    staleTime: 15_000,
  })
  const operationsQuery = useQuery({
    queryKey: ['admin-comment-operations', commentId],
    queryFn: () => listAdminCommentOperations(commentId),
    enabled: validId,
    staleTime: 15_000,
  })
  const remove = useMutation({
    mutationFn: (deleteReason: string) => deleteAdminComment(commentId, deleteReason),
    onSuccess: () => {
      setFeedback('评论已删除，操作记录已保存。')
      setConfirmOpen(false)
      setReason('')
      void queryClient.invalidateQueries({ queryKey: ['admin-comment', commentId] })
      void queryClient.invalidateQueries({ queryKey: ['admin-comment-operations', commentId] })
      void queryClient.invalidateQueries({ queryKey: ['admin-comments'] })
    },
    onError: (mutationError) => {
      setFeedback(mutationError instanceof ApiError ? mutationError.message : '删除失败，请稍后重试')
      setConfirmOpen(false)
      void queryClient.invalidateQueries({ queryKey: ['admin-comment', commentId] })
    },
  })

  if (!validId) {
    return (
      <div className="flex flex-col gap-4">
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>评论不存在</AlertTitle>
          <AlertDescription>评论 ID 不合法。</AlertDescription>
        </Alert>
        <Button asChild variant="outline" className="w-fit">
          <Link to="/admin/comments">返回评论列表</Link>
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
          <AlertTitle>评论详情加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>
              {detailQuery.error instanceof ApiError
                ? detailQuery.error.message
                : '网络异常，请稍后重试'}
            </span>
            <div className="flex gap-2">
              <Button variant="outline" size="sm" onClick={() => void detailQuery.refetch()}>
                重试
              </Button>
              <Button asChild variant="outline" size="sm">
                <Link to="/admin/comments">返回列表</Link>
              </Button>
            </div>
          </AlertDescription>
        </Alert>
      </div>
    )
  }

  const comment = detailQuery.data
  const deletable = canDeleteComment(comment.deleted)
  const operations = operationsQuery.data ?? []

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border pb-3">
        <div className="flex flex-col gap-1">
          <h1 className="flex items-center gap-2 text-xl font-semibold">
            <ShieldCheck />
            评论详情 #{comment.id}
          </h1>
          <p className="text-xs text-muted-foreground">
            评论于 {formatDateTime(comment.createdAt)}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Badge variant={commentStatusBadgeVariant(comment.deleted ? 'DELETED' : 'ACTIVE')}>
            {commentStatusLabel(comment.deleted ? 'DELETED' : 'ACTIVE')}
          </Badge>
          <Button asChild variant="outline" size="sm">
            <Link to="/admin/comments">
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
            <CardTitle className="flex items-center gap-2">
              <MessageSquare />
              评论内容
            </CardTitle>
            <CardDescription>#{comment.id}</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3">
            <blockquote className="border-l-2 border-primary bg-muted px-3 py-2 text-sm break-words">
              {comment.content}
            </blockquote>
            <dl className="flex flex-col gap-2 text-sm">
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">评论作者</dt>
                <dd className="text-right">
                  <Link to={`/space/${comment.userId}`} className="hover:text-primary">
                    {comment.nickname}
                  </Link>
                  {`（UID ${comment.userId}）`}
                </dd>
              </div>
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">评论时间</dt>
                <dd>{formatDateTime(comment.createdAt)}</dd>
              </div>
              <div className="flex justify-between gap-3">
                <dt className="text-muted-foreground">父评论</dt>
                <dd>{comment.parent ? `#${comment.parent.id}` : '无（顶层评论）'}</dd>
              </div>
            </dl>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>所属视频</CardTitle>
            <CardDescription>点击可查看视频详情，辅助判断评论上下文</CardDescription>
          </CardHeader>
          <CardContent>
            <Link
              to={`/video/${comment.videoId}`}
              className="text-sm font-medium break-words hover:text-primary"
            >
              {comment.videoTitle ?? `视频 #${comment.videoId}`}
            </Link>
          </CardContent>
        </Card>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <ContextCard title="父评论" comment={comment.parent} emptyText="该评论为顶层评论，没有父评论。" />
        <Card>
          <CardHeader>
            <CardTitle>相关回复（{comment.replies.length}）</CardTitle>
            <CardDescription>最多展示最近 50 条直接回复</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3">
            {comment.replies.length === 0 ? (
              <p className="text-sm text-muted-foreground">暂无回复。</p>
            ) : (
              comment.replies.map((reply) => (
                <div key={reply.id} className="flex flex-col gap-1 border-b border-border pb-2 last:border-b-0">
                  <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
                    <span>
                      <Link to={`/space/${reply.userId}`} className="text-foreground hover:text-primary">
                        {reply.nickname}
                      </Link>
                      {` · UID ${reply.userId}`}
                    </span>
                    <span>{formatDateTime(reply.createdAt)}</span>
                  </div>
                  <p className="text-sm break-words">{reply.content}</p>
                  <Link
                    to={`/admin/comments/${reply.id}`}
                    className="w-fit text-xs text-primary hover:underline"
                  >
                    查看回复 #{reply.id}
                  </Link>
                </div>
              ))
            )}
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>管理员操作</CardTitle>
          <CardDescription>
            {deletable
              ? '删除前请确认评论上下文，删除原因将写入操作记录。'
              : '该评论已删除，不可重复操作。'}
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          {deletable ? (
            <FieldGroup>
              <Field>
                <FieldLabel htmlFor="delete-reason">删除原因</FieldLabel>
                <Textarea
                  id="delete-reason"
                  value={reason}
                  onChange={(event) => setReason(event.target.value)}
                  placeholder="填写违规依据或处理说明（必填）"
                  maxLength={500}
                  rows={3}
                />
                <FieldDescription>{reason.length}/500</FieldDescription>
              </Field>
              <Button
                type="button"
                variant="destructive"
                className="w-fit"
                disabled={!isValidDeleteReason(reason)}
                onClick={() => setConfirmOpen(true)}
              >
                <Trash2 data-icon="inline-start" />
                删除评论
              </Button>
            </FieldGroup>
          ) : null}

          <div className="flex flex-col gap-3">
            <h3 className="text-sm font-medium">操作记录</h3>
            {operationsQuery.isPending ? (
              <Skeleton className="h-16 w-full" />
            ) : operationsQuery.isError ? (
              <Alert variant="destructive">
                <AlertCircle />
                <AlertTitle>操作记录加载失败</AlertTitle>
                <AlertDescription>请稍后重试。</AlertDescription>
              </Alert>
            ) : operations.length === 0 ? (
              <p className="text-sm text-muted-foreground">暂无管理员操作记录。</p>
            ) : (
              <ul className="flex flex-col gap-2 text-sm">
                {operations.map((operation) => (
                  <li key={operation.id} className="border-b border-border pb-2 last:border-b-0">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-medium">{operationActionLabel(operation.action)}</span>
                      <span className="text-xs text-muted-foreground">
                        {formatDateTime(operation.createdAt)}
                      </span>
                    </div>
                    <p className="text-xs text-muted-foreground">
                      操作管理员：{operation.operatorNickname ?? '管理员'}（UID {operation.operatorId}）
                    </p>
                    <p className="break-words">原因：{operation.reason}</p>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </CardContent>
      </Card>

      <AlertDialog
        open={confirmOpen}
        onOpenChange={(open) => {
          if (!open && !remove.isPending) {
            setConfirmOpen(false)
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>确认删除该评论？</AlertDialogTitle>
            <AlertDialogDescription>
              删除后评论将从正常展示中隐藏，并按现有逻辑删除规则保留数据；操作管理员、原因与时间会写入操作记录，该操作不可撤销。
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={remove.isPending}>取消</AlertDialogCancel>
            <AlertDialogAction
              variant="destructive"
              disabled={remove.isPending || !isValidDeleteReason(reason)}
              onClick={(event) => {
                event.preventDefault()
                remove.mutate(reason.trim())
              }}
            >
              {remove.isPending ? '删除中…' : '确认删除'}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
