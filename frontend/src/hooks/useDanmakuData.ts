import { useCallback, useEffect, useMemo, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import {
  getListDanmakuQueryKey,
  useCreateDanmaku,
  useDeleteDanmaku,
  useListDanmaku,
  useReportDanmaku,
} from '@/api/generated/danmaku/danmaku'
import type {
  CreateDanmakuRequest,
  DanmakuSegmentVO,
  DanmakuVO,
  ReportDanmakuRequest,
} from '@/api/generated/model'
import { mergeDanmakuSegments, sortDanmaku } from '@/lib/danmaku-convert'
import {
  DANMAKU_QUERY_LIMIT,
  DANMAKU_WINDOW_MS,
} from '@/lib/danmaku-settings'

interface DanmakuData {
  comments: DanmakuVO[]
  currentTimeSec: number
  isSending: boolean
  isDeleting: boolean
  isLoading: boolean
  isError: boolean
  sendDanmaku: (payload: CreateDanmakuRequest) => Promise<DanmakuVO>
  deleteDanmaku: (danmakuId: string) => Promise<void>
  reportDanmaku: (danmakuId: string, payload: ReportDanmakuRequest) => Promise<void>
}

/**
 * 弹幕数据层：30 秒窗口查询、下一窗口预取、发送/删除后的局部缓存更新。
 */
export function useDanmakuData(videoId: number, video: HTMLVideoElement | null): DanmakuData {
  const queryClient = useQueryClient()
  const [windowStart, setWindowStart] = useState(0)
  const [currentTimeSec, setCurrentTimeSec] = useState(0)

  useEffect(() => {
    setWindowStart(0)
    setCurrentTimeSec(0)
    if (!video) {
      return
    }

    const update = () => {
      const seconds = Number.isFinite(video.currentTime) ? Math.max(0, video.currentTime) : 0
      setCurrentTimeSec((previous) => (Math.floor(previous) === Math.floor(seconds) ? previous : seconds))
      const nextWindow = Math.floor((seconds * 1000) / DANMAKU_WINDOW_MS) * DANMAKU_WINDOW_MS
      setWindowStart((previous) => (previous === nextWindow ? previous : nextWindow))
    }

    video.addEventListener('timeupdate', update)
    video.addEventListener('seeked', update)
    video.addEventListener('loadedmetadata', update)
    update()
    return () => {
      video.removeEventListener('timeupdate', update)
      video.removeEventListener('seeked', update)
      video.removeEventListener('loadedmetadata', update)
    }
  }, [video, videoId])

  const queryOptions = {
    query: {
      enabled: Boolean(video),
      staleTime: 5 * 60_000,
      gcTime: 5 * 60_000,
    },
  }
  const currentQuery = useListDanmaku(
    videoId,
    {
      fromMs: windowStart,
      toMs: windowStart + DANMAKU_WINDOW_MS,
      limit: DANMAKU_QUERY_LIMIT,
    },
    queryOptions,
  )
  const nextQuery = useListDanmaku(
    videoId,
    {
      fromMs: windowStart + DANMAKU_WINDOW_MS,
      toMs: windowStart + DANMAKU_WINDOW_MS * 2,
      limit: DANMAKU_QUERY_LIMIT,
    },
    queryOptions,
  )

  const comments = useMemo(
    () => mergeDanmakuSegments(currentQuery.data?.list, nextQuery.data?.list),
    [currentQuery.data, nextQuery.data],
  )

  const createMutation = useCreateDanmaku()
  const deleteMutation = useDeleteDanmaku()
  const reportMutation = useReportDanmaku()

  const sendDanmaku = useCallback(
    async (payload: CreateDanmakuRequest) => {
      const created = await createMutation.mutateAsync({ videoId, data: payload })
      if (created.id) {
        const windowOfComment =
          Math.floor((created.timeOffsetMs ?? 0) / DANMAKU_WINDOW_MS) * DANMAKU_WINDOW_MS
        const key = getListDanmakuQueryKey(videoId, {
          fromMs: windowOfComment,
          toMs: windowOfComment + DANMAKU_WINDOW_MS,
          limit: DANMAKU_QUERY_LIMIT,
        })
        queryClient.setQueryData<DanmakuSegmentVO>(key, (previous) => {
          if (!previous) {
            return previous
          }
          const list = previous.list ?? []
          if (list.some((item) => item.id === created.id)) {
            return previous
          }
          return { ...previous, list: sortDanmaku([...list, created]) }
        })
      }
      return created
    },
    [createMutation, queryClient, videoId],
  )

  const deleteDanmaku = useCallback(
    async (danmakuId: string) => {
      await deleteMutation.mutateAsync({ danmakuId: Number(danmakuId) })
      queryClient.setQueriesData<DanmakuSegmentVO>(
        { queryKey: getListDanmakuQueryKey(videoId) },
        (previous) =>
          previous
            ? { ...previous, list: (previous.list ?? []).filter((item) => item.id !== danmakuId) }
            : previous,
      )
    },
    [deleteMutation, queryClient, videoId],
  )

  const reportDanmaku = useCallback(
    async (danmakuId: string, payload: ReportDanmakuRequest) => {
      await reportMutation.mutateAsync({ danmakuId: Number(danmakuId), data: payload })
    },
    [reportMutation],
  )

  return {
    comments,
    currentTimeSec,
    isSending: createMutation.isPending,
    isDeleting: deleteMutation.isPending,
    isLoading: currentQuery.isPending,
    isError: currentQuery.isError || nextQuery.isError,
    sendDanmaku,
    deleteDanmaku,
    reportDanmaku,
  }
}
