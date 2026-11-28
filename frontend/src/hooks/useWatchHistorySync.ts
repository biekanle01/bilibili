import { useCallback, useEffect, useMemo, useRef } from 'react'
import {
  updateWatchHistory,
  useGetMyWatchHistory,
} from '@/api/generated/history/history'
import { useAuth } from '@/contexts/AuthContext'
import {
  createWatchHistorySync,
  type WatchHistorySync,
  type WatchHistorySyncReason,
} from '@/lib/watch-history-sync'
import {
  resolveResumePlan,
  type HistoryQueryStatus,
  type PlayerResumeInfo,
} from '@/lib/watch-history-resume'

export interface WatchHistorySyncControls {
  resume: PlayerResumeInfo
  isLoggedIn: boolean
  markResumeApplied: () => void
  reportProgress: (
    position: number,
    duration: number,
    reason: WatchHistorySyncReason,
  ) => void
}

/**
 * 观看历史数据层：登录用户读取服务端历史恢复进度，并在播放过程中节流同步。
 * 匿名用户不请求服务端接口，继续使用本地进度记忆。
 */
export function useWatchHistorySync(videoId: number): WatchHistorySyncControls {
  const { status } = useAuth()
  const isLoggedIn = status === 'AUTHENTICATED'
  const enabled = isLoggedIn && Number.isInteger(videoId) && videoId > 0

  const historyQuery = useGetMyWatchHistory(videoId, {
    query: {
      enabled,
      staleTime: Number.POSITIVE_INFINITY,
      gcTime: 0,
      refetchOnWindowFocus: false,
      retry: 0,
    },
  })

  const queryStatus: HistoryQueryStatus = !isLoggedIn
    ? 'anonymous'
    : historyQuery.isError
      ? 'error'
      : historyQuery.isSuccess
        ? 'success'
        : 'loading'

  const resume = useMemo(
    () =>
      resolveResumePlan({
        isLoggedIn,
        status: queryStatus,
        history: historyQuery.data ?? null,
      }),
    [historyQuery.data, isLoggedIn, queryStatus],
  )

  const syncRef = useRef<WatchHistorySync | null>(null)
  const appliedRef = useRef(false)

  useEffect(() => {
    appliedRef.current = false
  }, [videoId])

  useEffect(() => {
    if (!enabled) {
      syncRef.current = null
      return
    }
    const sync = createWatchHistorySync({
      send: (payload) => updateWatchHistory(videoId, payload),
    })
    syncRef.current = sync
    return () => {
      // 卸载 / 切换视频时尽力提交最后一次进度，旧实例只写入旧 videoId。
      void sync.flush()
    }
  }, [videoId, enabled])

  const markResumeApplied = useCallback(() => {
    appliedRef.current = true
  }, [])

  const reportProgress = useCallback(
    (position: number, duration: number, reason: WatchHistorySyncReason) => {
      if (!enabled || !appliedRef.current) {
        return
      }
      syncRef.current?.report(position, duration, reason)
    },
    [enabled],
  )

  return { resume, isLoggedIn, markResumeApplied, reportProgress }
}
