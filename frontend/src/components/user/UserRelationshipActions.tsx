import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { Ban, EyeOff } from 'lucide-react'
import {
  getListMyBlockedUsersQueryKey,
  useBlockUser,
  useUnblockUser,
} from '@/api/generated/block/block'
import {
  getListMyMutedUsersQueryKey,
  useMuteUser,
  useUnmuteUser,
} from '@/api/generated/mute/mute'
import { getGetUserSpaceQueryKey } from '@/api/generated/space/space'
import type { SpaceProfileVO } from '@/api/generated/model'
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import { Button } from '@/components/ui/button'
import { ApiError } from '@/lib/axios'
import { applyBlockState, applyMuteState } from '@/lib/user-relationship-state'

type RelationshipAction = 'block' | 'unblock' | 'mute' | 'unmute'

const ACTION_COPY: Record<
  RelationshipAction,
  { title: string; description: string; confirm: string; destructive?: boolean; success: string }
> = {
  block: {
    title: '拉黑该用户？',
    description:
      '拉黑后，双方无法互相关注、评论或发送弹幕，已有关注关系会解除，且解除拉黑后不会自动恢复。',
    confirm: '拉黑',
    destructive: true,
    success: '已拉黑该用户',
  },
  unblock: {
    title: '解除拉黑？',
    description: '解除后恢复正常的互动关系，此前解除的关注关系不会自动恢复。',
    confirm: '解除拉黑',
    success: '已解除拉黑',
  },
  mute: {
    title: '屏蔽该用户？',
    description:
      '屏蔽后，该用户的投稿、评论和弹幕会从你的浏览列表中隐藏，不会影响其他用户，也不会删除对方内容。',
    confirm: '屏蔽',
    success: '已屏蔽该用户',
  },
  unmute: {
    title: '取消屏蔽？',
    description: '取消后，该用户的投稿、评论和弹幕将重新出现在你的浏览列表中。',
    confirm: '取消屏蔽',
    success: '已取消屏蔽',
  },
}

interface UserRelationshipActionsProps {
  targetUserId: string | number
  blocked: boolean
  muted: boolean
  className?: string
}

/**
 * 个人主页的拉黑 / 屏蔽操作：二者独立，操作前二次确认，成功后更新主页缓存与列表。
 */
export default function UserRelationshipActions({
  targetUserId,
  blocked,
  muted,
  className,
}: UserRelationshipActionsProps) {
  const queryClient = useQueryClient()
  const blockMutation = useBlockUser()
  const unblockMutation = useUnblockUser()
  const muteMutation = useMuteUser()
  const unmuteMutation = useUnmuteUser()
  const [confirmAction, setConfirmAction] = useState<RelationshipAction | null>(null)
  const [pendingAction, setPendingAction] = useState<RelationshipAction | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const pending = pendingAction !== null

  const invalidate = () => {
    const numericId = Number(targetUserId)
    void queryClient.invalidateQueries({ queryKey: getGetUserSpaceQueryKey(numericId) })
    void queryClient.invalidateQueries({ queryKey: getListMyBlockedUsersQueryKey() })
    void queryClient.invalidateQueries({ queryKey: getListMyMutedUsersQueryKey() })
  }

  const refreshContent = () => {
    // 视频列表、搜索、评论与弹幕都以 /videos 或 /users 为前缀，统一刷新可见内容。
    void queryClient.invalidateQueries({ queryKey: ['/videos'] })
    void queryClient.invalidateQueries({ queryKey: ['/users'] })
  }

  const runAction = (action: RelationshipAction) => {
    const numericId = Number(targetUserId)
    if (!Number.isInteger(numericId) || numericId <= 0 || pending) {
      return
    }
    const spaceKey = getGetUserSpaceQueryKey(numericId)
    setPendingAction(action)
    setFeedback(null)
    setError(null)

    const options = {
      onSuccess: () => {
        queryClient.setQueryData<SpaceProfileVO>(spaceKey, (current) => {
          if (!current) {
            return current
          }
          if (action === 'block' || action === 'unblock') {
            return applyBlockState(current, action === 'block')
          }
          return applyMuteState(current, action === 'mute')
        })
        setFeedback(ACTION_COPY[action].success)
        refreshContent()
      },
      onError: (mutationError: unknown) => {
        setError(
          mutationError instanceof ApiError ? mutationError.message : '操作失败，请稍后重试',
        )
      },
      onSettled: () => {
        setPendingAction(null)
        setConfirmAction(null)
        invalidate()
      },
    }

    if (action === 'block') {
      blockMutation.mutate({ userId: numericId }, options)
    } else if (action === 'unblock') {
      unblockMutation.mutate({ userId: numericId }, options)
    } else if (action === 'mute') {
      muteMutation.mutate({ userId: numericId }, options)
    } else {
      unmuteMutation.mutate({ userId: numericId }, options)
    }
  }

  const copy = confirmAction ? ACTION_COPY[confirmAction] : null

  return (
    <div className={`flex flex-wrap items-center gap-2 ${className ?? ''}`}>
      <Button
        type="button"
        size="sm"
        variant={blocked ? 'secondary' : 'outline'}
        disabled={pending}
        onClick={() => setConfirmAction(blocked ? 'unblock' : 'block')}
      >
        <Ban data-icon="inline-start" />
        {blocked ? '已拉黑' : '拉黑'}
      </Button>
      <Button
        type="button"
        size="sm"
        variant={muted ? 'secondary' : 'outline'}
        disabled={pending}
        onClick={() => setConfirmAction(muted ? 'unmute' : 'mute')}
      >
        <EyeOff data-icon="inline-start" />
        {muted ? '已屏蔽' : '屏蔽'}
      </Button>
      {feedback ? <span className="text-xs text-muted-foreground">{feedback}</span> : null}
      {error ? <span className="text-xs text-destructive">{error}</span> : null}

      <AlertDialog
        open={confirmAction !== null}
        onOpenChange={(open) => {
          if (!open && !pending) {
            setConfirmAction(null)
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{copy?.title}</AlertDialogTitle>
            <AlertDialogDescription>{copy?.description}</AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={pending}>取消</AlertDialogCancel>
            <Button
              type="button"
              variant={copy?.destructive ? 'destructive' : 'default'}
              disabled={pending}
              onClick={() => {
                if (confirmAction) {
                  runAction(confirmAction)
                }
              }}
            >
              {pending ? '处理中…' : copy?.confirm}
            </Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  )
}
