import type { QueryClient } from '@tanstack/react-query'
import { getGetVideoQueryKey, getListVideosQueryKey } from '@/api/generated/video/video'
import { getListMySubmissionsQueryKey } from '@/api/generated/submission/submission'
import {
  getGetUserSpaceQueryKey,
  getListUserVideosQueryKey,
} from '@/api/generated/space/space'

/**
 * 投稿编辑或删除后，失效可能展示该视频的列表与详情缓存。
 */
export function invalidateSubmissionQueries(
  queryClient: QueryClient,
  videoId: number,
  userId?: string | null,
): void {
  void queryClient.invalidateQueries({ queryKey: getListMySubmissionsQueryKey() })
  void queryClient.invalidateQueries({ queryKey: getListVideosQueryKey() })
  void queryClient.invalidateQueries({ queryKey: getGetVideoQueryKey(videoId) })
  if (userId) {
    const numericId = Number(userId)
    if (Number.isInteger(numericId) && numericId > 0) {
      void queryClient.invalidateQueries({ queryKey: getListUserVideosQueryKey(numericId) })
      void queryClient.invalidateQueries({ queryKey: getGetUserSpaceQueryKey(numericId) })
    }
  }
}
