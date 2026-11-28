import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import {
  useFollowUser,
  useUnfollowUser,
  getListMyFollowersQueryKey,
  getListMyFollowingQueryKey,
} from '@/api/generated/follow/follow'
import { getGetUserSpaceQueryKey } from '@/api/generated/space/space'
import type { SpaceProfileVO } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { ApiError } from '@/lib/axios'
import { applyFollowState } from '@/lib/user-follow-state'

interface UserFollowButtonProps {
  targetUserId: string | number
  followed: boolean
  size?: 'sm' | 'default'
  className?: string
}

/**
 * 关注/取消关注按钮：乐观更新主页关注状态与粉丝数，失败回滚并提示。
 */
export default function UserFollowButton({
  targetUserId,
  followed,
  size = 'sm',
  className,
}: UserFollowButtonProps) {
  const queryClient = useQueryClient()
  const followMutation = useFollowUser()
  const unfollowMutation = useUnfollowUser()
  const [error, setError] = useState<string | null>(null)
  const pending = followMutation.isPending || unfollowMutation.isPending

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: getGetUserSpaceQueryKey(Number(targetUserId)) })
    void queryClient.invalidateQueries({ queryKey: getListMyFollowingQueryKey() })
    void queryClient.invalidateQueries({ queryKey: getListMyFollowersQueryKey() })
  }

  const handleClick = () => {
    const numericId = Number(targetUserId)
    if (!Number.isInteger(numericId) || numericId <= 0 || pending) {
      return
    }
    const nextFollowed = !followed
    const spaceKey = getGetUserSpaceQueryKey(numericId)
    setError(null)

    const options = {
      onMutate: () => {
        const previous = queryClient.getQueryData<SpaceProfileVO>(spaceKey)
        queryClient.setQueryData<SpaceProfileVO>(spaceKey, (current) =>
          current ? applyFollowState(current, nextFollowed) : current,
        )
        return { previous }
      },
      onError: (mutationError: unknown, _variables: unknown, context: unknown) => {
        const previous = (context as { previous?: SpaceProfileVO } | undefined)?.previous
        if (previous) {
          queryClient.setQueryData(spaceKey, previous)
        }
        setError(
          mutationError instanceof ApiError ? mutationError.message : '操作失败，请稍后重试',
        )
      },
      onSettled: invalidate,
    }

    if (nextFollowed) {
      followMutation.mutate({ userId: numericId }, options)
    } else {
      unfollowMutation.mutate({ userId: numericId }, options)
    }
  }

  return (
    <div className={className}>
      <Button
        type="button"
        size={size}
        variant={followed ? 'secondary' : 'default'}
        disabled={pending}
        aria-pressed={followed}
        onClick={handleClick}
      >
        {pending ? '处理中…' : followed ? '已关注' : '关注'}
      </Button>
      {error ? <p className="mt-1 text-xs text-destructive">{error}</p> : null}
    </div>
  )
}
