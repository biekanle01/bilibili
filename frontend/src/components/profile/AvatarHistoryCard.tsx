import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertCircle, Check, Trash2, Undo2 } from 'lucide-react'
import { getGetUserProfileQueryKey, getUserProfile } from '@/api/generated/profile/profile'
import type { UserProfileVO } from '@/api/generated/model'
import {
  deleteAvatarHistory,
  listAvatarHistory,
  restoreAvatar,
  type AvatarHistoryVO,
} from '@/lib/account-api'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { formatDateTime } from '@/lib/format'
import { safeUrl } from '@/lib/safe-url'

const HISTORY_QUERY_KEY = ['avatar-history'] as const

const STATUS_LABEL: Record<string, string> = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已拒绝',
}

const STATUS_VARIANT: Record<string, 'secondary' | 'default' | 'destructive'> = {
  PENDING: 'secondary',
  APPROVED: 'default',
  REJECTED: 'destructive',
}

/**
 * 头像历史：查看、恢复已通过审核的历史头像、删除不再需要的记录。
 */
export default function AvatarHistoryCard({
  profile,
  editable,
}: {
  profile: UserProfileVO
  editable: boolean
}) {
  const { updateUser } = useAuth()
  const queryClient = useQueryClient()
  const history = useQuery({
    queryKey: HISTORY_QUERY_KEY,
    queryFn: listAvatarHistory,
  })

  const syncProfile = async () => {
    const fresh = await getUserProfile()
    queryClient.setQueryData<UserProfileVO>(getGetUserProfileQueryKey(), fresh)
    updateUser({ avatarUrl: fresh.avatarUrl, nickname: fresh.nickname })
    return fresh
  }

  const restore = useMutation({
    mutationFn: (item: AvatarHistoryVO) => restoreAvatar(item.id, profile.version),
    onSuccess: async () => {
      await Promise.all([
        syncProfile(),
        queryClient.invalidateQueries({ queryKey: HISTORY_QUERY_KEY }),
      ])
    },
    onError: async (error) => {
      if (error instanceof ApiError && error.code === 40903) {
        await Promise.all([
          syncProfile(),
          queryClient.invalidateQueries({ queryKey: HISTORY_QUERY_KEY }),
        ])
      }
    },
  })

  const remove = useMutation({
    mutationFn: (item: AvatarHistoryVO) => deleteAvatarHistory(item.id),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: HISTORY_QUERY_KEY }),
  })

  const mutationError = restore.error ?? remove.error

  return (
    <section className="border border-border p-4 md:p-6">
      <h2 className="text-base font-medium">头像历史</h2>
      <p className="mt-1 text-xs text-muted-foreground">
        新上传头像需审核通过后才会成为公开头像；历史头像可恢复或删除。
      </p>

      {mutationError ? (
        <div className="mt-3">
          <Alert variant="destructive">
            <AlertCircle />
            <AlertTitle>操作失败</AlertTitle>
            <AlertDescription>
              {mutationError instanceof ApiError ? mutationError.message : '网络异常，请稍后重试'}
            </AlertDescription>
          </Alert>
        </div>
      ) : null}

      {history.isPending ? (
        <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
          <Skeleton className="aspect-square w-full" />
          <Skeleton className="aspect-square w-full" />
        </div>
      ) : history.isError ? (
        <p className="mt-4 text-sm text-muted-foreground">头像历史加载失败，请稍后重试。</p>
      ) : (history.data ?? []).length === 0 ? (
        <p className="mt-4 text-sm text-muted-foreground">暂无头像历史。</p>
      ) : (
        <ul className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
          {(history.data ?? []).map((item) => {
            const imageUrl = safeUrl(item.avatarUrl)
            const approved = item.reviewStatus === 'APPROVED'
            return (
              <li key={item.id} className="border border-border">
                <div className="relative aspect-square bg-muted">
                  {imageUrl ? (
                    <img
                      src={imageUrl}
                      alt={`头像历史 ${item.id}`}
                      className="size-full object-cover"
                      loading="lazy"
                    />
                  ) : (
                    <div className="flex size-full items-center justify-center text-xs text-muted-foreground">
                      无法预览
                    </div>
                  )}
                  {item.current ? (
                    <Badge className="absolute top-1 left-1" variant="secondary">
                      <Check data-icon="inline-start" /> 当前
                    </Badge>
                  ) : null}
                </div>
                <div className="flex flex-col gap-2 p-2">
                  <div className="flex flex-wrap items-center justify-between gap-1">
                    <Badge variant={STATUS_VARIANT[item.reviewStatus] ?? 'secondary'}>
                      {STATUS_LABEL[item.reviewStatus] ?? item.reviewStatus}
                    </Badge>
                    <span className="text-[11px] text-muted-foreground">
                      {formatDateTime(item.createdAt)}
                    </span>
                  </div>
                  {item.reviewNote ? (
                    <p className="text-[11px] text-muted-foreground">{item.reviewNote}</p>
                  ) : null}
                  {editable ? (
                    <div className="flex gap-2">
                      {!item.current && approved ? (
                        <Button
                          variant="outline"
                          size="sm"
                          className="flex-1"
                          disabled={restore.isPending}
                          onClick={() => restore.mutate(item)}
                        >
                          <Undo2 data-icon="inline-start" /> 恢复
                        </Button>
                      ) : null}
                      {!item.current ? (
                        <Button
                          variant="outline"
                          size="sm"
                          className="flex-1"
                          disabled={remove.isPending}
                          onClick={() => remove.mutate(item)}
                        >
                          <Trash2 data-icon="inline-start" /> 删除
                        </Button>
                      ) : null}
                    </div>
                  ) : null}
                </div>
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}
