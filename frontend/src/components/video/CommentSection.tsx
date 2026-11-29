import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, MessageSquare, Pencil, Reply, RotateCcw, Trash2 } from 'lucide-react'
import {
  getListCommentsQueryKey,
  useCreateComment,
  useDeleteComment,
  useListComments,
  useUpdateComment,
} from '@/api/generated/comment/comment'
import type { CommentMentionVO } from '@/api/generated/model'
import CommentComposer from '@/components/video/CommentComposer'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import UserAvatar from '@/components/user/UserAvatar'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import {
  buildCommentSegments,
  mentionUserIds,
  type SelectedMention,
} from '@/lib/comment-mentions'
import { formatDateTime } from '@/lib/format'

const PAGE_SIZE = 10
const MAX_LENGTH = 500
const DELETED_AUTHOR = '已注销用户'

interface EditState {
  id: string
  content: string
  mentions: SelectedMention[]
}

function toSelectedMentions(mentions: CommentMentionVO[] | undefined): SelectedMention[] {
  return (mentions ?? [])
    .filter((mention): mention is CommentMentionVO & { userId: string; nickname: string } =>
      Boolean(mention.userId && mention.nickname),
    )
    .map((mention) => ({ id: mention.userId, nickname: mention.nickname }))
}

export default function CommentSection({ videoId }: { videoId: number }) {
  const { status, user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const [page, setPage] = useState(1)
  const [content, setContent] = useState('')
  const [mentions, setMentions] = useState<SelectedMention[]>([])
  const [formError, setFormError] = useState<string | null>(null)
  const [replyTo, setReplyTo] = useState<{ id: string; nickname: string } | null>(null)
  const [editing, setEditing] = useState<EditState | null>(null)
  const locatedRef = useRef(false)
  const [searchParams] = useSearchParams()
  const targetCommentId = searchParams.get('commentId')

  const { data, isPending, isError, error, refetch } = useListComments(videoId, {
    page,
    size: PAGE_SIZE,
  })
  const createComment = useCreateComment()
  const updateComment = useUpdateComment()
  const deleteComment = useDeleteComment()

  const comments = useMemo(() => data?.list ?? [], [data])
  const total = data?.total ?? 0
  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE))
  const targetCommentFound = comments.some((comment) => comment.id === targetCommentId)

  // 从通知跳转时定位目标评论；目标不在当前页时展示提示。
  useEffect(() => {
    if (!targetCommentId || locatedRef.current || isPending) {
      return
    }
    const element = document.getElementById(`comment-${targetCommentId}`)
    if (element) {
      element.scrollIntoView({ behavior: 'smooth', block: 'center' })
      locatedRef.current = true
    }
  }, [targetCommentId, comments, isPending])

  const loginPath = `/login?redirect=${encodeURIComponent(location.pathname + location.search)}`

  const invalidateCurrentPage = () => {
    void queryClient.invalidateQueries({
      queryKey: getListCommentsQueryKey(videoId, { page, size: PAGE_SIZE }),
    })
  }

  const goToPage = (target: number) => {
    setPage(Math.min(Math.max(target, 1), totalPages))
  }

  const handleSubmit = () => {
    const value = content.trim()
    if (!value) {
      setFormError('评论内容不能为空')
      return
    }
    if (value.length > MAX_LENGTH) {
      setFormError('评论内容不能超过 500 个字符')
      return
    }
    if (status === 'ANONYMOUS') {
      navigate(loginPath)
      return
    }
    if (status !== 'AUTHENTICATED') {
      return
    }
    setFormError(null)
    createComment.mutate(
      {
        videoId,
        data: {
          content: value,
          parentId: replyTo ? Number(replyTo.id) : undefined,
          mentionUserIds: mentionUserIds(mentions),
        },
      },
      {
        onSuccess: () => {
          setContent('')
          setMentions([])
          setReplyTo(null)
          setPage(1)
          void queryClient.invalidateQueries({
            queryKey: getListCommentsQueryKey(videoId, { page: 1, size: PAGE_SIZE }),
          })
        },
        onError: (submitError) => {
          if (submitError instanceof ApiError && submitError.code === 40101) {
            setFormError('登录已过期，请重新登录后发表评论')
            navigate(loginPath)
            return
          }
          setFormError(
            submitError instanceof ApiError ? submitError.message : '发表失败，请稍后重试',
          )
        },
      },
    )
  }

  const handleUpdate = () => {
    if (!editing) {
      return
    }
    const value = editing.content.trim()
    if (!value) {
      setFormError('评论内容不能为空')
      return
    }
    if (value.length > MAX_LENGTH) {
      setFormError('评论内容不能超过 500 个字符')
      return
    }
    setFormError(null)
    updateComment.mutate(
      {
        commentId: Number(editing.id),
        data: { content: value, mentionUserIds: mentionUserIds(editing.mentions) },
      },
      {
        onSuccess: () => {
          setEditing(null)
          invalidateCurrentPage()
        },
        onError: (updateError) => {
          if (updateError instanceof ApiError && updateError.code === 40101) {
            setFormError('登录已过期，请重新登录后再编辑')
            navigate(loginPath)
            return
          }
          setFormError(
            updateError instanceof ApiError ? updateError.message : '编辑失败，请稍后重试',
          )
        },
      },
    )
  }

  const handleDelete = (commentId: string | undefined) => {
    if (!commentId || !window.confirm('确定删除这条评论吗？')) {
      return
    }
    setFormError(null)
    deleteComment.mutate(
      { commentId: Number(commentId) },
      {
        onSuccess: () => {
          if (editing?.id === commentId) {
            setEditing(null)
          }
          invalidateCurrentPage()
        },
        onError: (deleteError) => {
          setFormError(
            deleteError instanceof ApiError ? deleteError.message : '删除失败，请稍后重试',
          )
        },
      },
    )
  }

  const startReply = (commentId: string | undefined, nickname: string) => {
    if (!commentId) {
      return
    }
    setReplyTo({ id: commentId, nickname })
    setEditing(null)
    setFormError(null)
  }

  const startEdit = (commentId: string | undefined, commentContent: string | undefined,
                     commentMentions: CommentMentionVO[] | undefined) => {
    if (!commentId) {
      return
    }
    setEditing({
      id: commentId,
      content: commentContent ?? '',
      mentions: toSelectedMentions(commentMentions),
    })
    setReplyTo(null)
    setFormError(null)
  }

  return (
    <section className="space-y-4">
      <div className="flex items-end justify-between border-b border-border pb-2">
        <h2 className="flex items-center gap-2 text-base font-semibold">
          <MessageSquare className="h-4 w-4" />
          评论
        </h2>
        <span className="text-xs text-muted-foreground">共 {total} 条</span>
      </div>

      {status === 'AUTHENTICATED' ? (
        <div className="space-y-2">
          {replyTo ? (
            <div className="flex items-center justify-between border border-border bg-muted/40 px-3 py-1.5 text-xs">
              <span className="truncate">
                回复 <span className="font-medium">@{replyTo.nickname}</span>
              </span>
              <button
                type="button"
                className="shrink-0 text-muted-foreground hover:text-foreground"
                onClick={() => setReplyTo(null)}
              >
                取消回复
              </button>
            </div>
          ) : null}
          <CommentComposer
            value={content}
            mentions={mentions}
            onChange={setContent}
            onMentionsChange={setMentions}
            placeholder={replyTo ? `回复 @${replyTo.nickname}，输入 @ 可提及用户` : '发一条友善的评论，输入 @ 可提及用户'}
            maxLength={MAX_LENGTH}
            disabled={createComment.isPending}
          />
          <div className="flex items-center justify-between">
            <span className="text-xs text-muted-foreground">
              {content.length}/{MAX_LENGTH}
            </span>
            <Button
              type="button"
              size="sm"
              disabled={createComment.isPending}
              onClick={handleSubmit}
            >
              {createComment.isPending ? '发表中…' : replyTo ? '发表回复' : '发表评论'}
            </Button>
          </div>
        </div>
      ) : null}

      {status === 'ANONYMOUS' ? (
        <div className="flex items-center justify-between border border-border p-3">
          <span className="text-sm text-muted-foreground">登录后可以发表评论</span>
          <Button asChild size="sm" variant="outline">
            <Link to={loginPath}>登录 / 注册</Link>
          </Button>
        </div>
      ) : null}

      {status === 'RESTORING' ? (
        <div className="h-24 animate-pulse bg-muted" aria-hidden="true" />
      ) : null}

      {formError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>操作失败</AlertTitle>
          <AlertDescription>{formError}</AlertDescription>
        </Alert>
      ) : null}

      {isPending ? (
        <div className="space-y-3">
          <Skeleton className="h-16 w-full" />
          <Skeleton className="h-16 w-full" />
          <Skeleton className="h-16 w-full" />
        </div>
      ) : null}

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>评论加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw /> 重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isPending && !isError && comments.length === 0 ? (
        <p className="py-6 text-center text-sm text-muted-foreground">
          还没有评论，来抢沙发吧
        </p>
      ) : null}

      {!isPending && !isError && targetCommentId && !targetCommentFound ? (
        <Alert>
          <AlertTitle>未找到目标评论</AlertTitle>
          <AlertDescription>该评论可能已删除，或位于其他分页。</AlertDescription>
        </Alert>
      ) : null}

      {!isPending && !isError && comments.length > 0 ? (
        <ul className="divide-y divide-border border-y border-border">
          {comments.map((comment, index) => {
            const nickname = comment.nickname ?? DELETED_AUTHOR
            const isOwn = user?.id === comment.userId
            const authorId = comment.userId
            const canVisitAuthor = Boolean(authorId) && nickname !== DELETED_AUTHOR
            const isTarget = Boolean(targetCommentId) && comment.id === targetCommentId
            const editingThis = editing?.id === comment.id
            const segments = buildCommentSegments(
              comment.content ?? '',
              toSelectedMentions(comment.mentions),
            )
            return (
              <li
                key={comment.id ?? index}
                id={comment.id ? `comment-${comment.id}` : undefined}
                className={`flex gap-3 py-3 scroll-mt-20 ${isTarget ? 'bg-muted/50' : ''}`}
              >
                {canVisitAuthor ? (
                  <Link to={`/space/${authorId}`} aria-label={`访问 ${nickname} 的主页`}>
                    <UserAvatar nickname={nickname} size="sm" />
                  </Link>
                ) : (
                  <UserAvatar nickname={nickname} size="sm" />
                )}
                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                    {canVisitAuthor ? (
                      <Link
                        to={`/space/${authorId}`}
                        className="text-sm font-medium text-foreground hover:text-primary"
                      >
                        {nickname}
                      </Link>
                    ) : (
                      <span className="text-sm font-medium text-foreground">{nickname}</span>
                    )}
                    {comment.parentId ? (
                      <span className="text-xs text-muted-foreground">
                        回复 @{comment.parentNickname ?? DELETED_AUTHOR}
                      </span>
                    ) : null}
                    <span>{comment.createdAt ? formatDateTime(comment.createdAt) : ''}</span>
                    <div className="ml-auto flex items-center gap-2">
                      {status === 'AUTHENTICATED' ? (
                        <button
                          type="button"
                          className="flex items-center gap-1 text-xs text-muted-foreground hover:text-primary"
                          onClick={() => startReply(comment.id, nickname)}
                        >
                          <Reply className="h-3 w-3" />
                          回复
                        </button>
                      ) : null}
                      {isOwn ? (
                        <button
                          type="button"
                          className="flex items-center gap-1 text-xs text-muted-foreground hover:text-primary"
                          onClick={() =>
                            startEdit(comment.id, comment.content, comment.mentions)
                          }
                        >
                          <Pencil className="h-3 w-3" />
                          编辑
                        </button>
                      ) : null}
                      {isOwn ? (
                        <button
                          type="button"
                          className="flex items-center gap-1 text-xs text-muted-foreground hover:text-destructive"
                          onClick={() => handleDelete(comment.id)}
                        >
                          <Trash2 className="h-3 w-3" />
                          删除
                        </button>
                      ) : null}
                    </div>
                  </div>

                  {editingThis && editing ? (
                    <div className="space-y-2">
                      <CommentComposer
                        value={editing.content}
                        mentions={editing.mentions}
                        onChange={(value) =>
                          setEditing((previous) =>
                            previous ? { ...previous, content: value } : previous,
                          )
                        }
                        onMentionsChange={(nextMentions) =>
                          setEditing((previous) =>
                            previous ? { ...previous, mentions: nextMentions } : previous,
                          )
                        }
                        placeholder="编辑评论，输入 @ 可提及用户"
                        maxLength={MAX_LENGTH}
                        disabled={updateComment.isPending}
                        autoFocus
                      />
                      <div className="flex items-center justify-between">
                        <span className="text-xs text-muted-foreground">
                          {editing.content.length}/{MAX_LENGTH}
                        </span>
                        <div className="flex gap-2">
                          <Button
                            type="button"
                            variant="outline"
                            size="sm"
                            disabled={updateComment.isPending}
                            onClick={() => setEditing(null)}
                          >
                            取消
                          </Button>
                          <Button
                            type="button"
                            size="sm"
                            disabled={updateComment.isPending}
                            onClick={handleUpdate}
                          >
                            {updateComment.isPending ? '保存中…' : '保存'}
                          </Button>
                        </div>
                      </div>
                    </div>
                  ) : (
                    <p className="text-sm leading-relaxed break-words whitespace-pre-line">
                      {segments.map((segment, segmentIndex) =>
                        segment.userId ? (
                          <Link
                            key={segmentIndex}
                            to={`/space/${segment.userId}`}
                            className="text-primary hover:underline"
                          >
                            {segment.text}
                          </Link>
                        ) : (
                          <span key={segmentIndex}>{segment.text}</span>
                        ),
                      )}
                    </p>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
      ) : null}

      {!isPending && !isError && totalPages > 1 ? (
        <div className="flex items-center justify-center gap-3 text-sm">
          <Button
            variant="outline"
            size="sm"
            disabled={page <= 1}
            onClick={() => goToPage(page - 1)}
          >
            上一页
          </Button>
          <span className="text-xs text-muted-foreground">
            {page} / {totalPages}
          </span>
          <Button
            variant="outline"
            size="sm"
            disabled={page >= totalPages}
            onClick={() => goToPage(page + 1)}
          >
            下一页
          </Button>
        </div>
      ) : null}
    </section>
  )
}
