import { useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle, CheckCircle2, Scissors } from 'lucide-react'
import { useGetVideo } from '@/api/generated/video/video'
import { getListMySubmissionsQueryKey } from '@/api/generated/submission/submission'
import type { PageResultVideoManagementVO, VideoManagementVO } from '@/api/generated/model'
import { extractVideoCoverFrame, replaceVideoCover } from '@/api/video-cover'
import CoverUploadField from '@/components/submission/CoverUploadField'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Slider } from '@/components/ui/slider'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { updateSubmissionInPage } from '@/lib/submission-cache'
import { invalidateSubmissionQueries } from '@/lib/submission-invalidation'

interface SubmissionCoverDialogProps {
  submission: VideoManagementVO
  open: boolean
  onOpenChange: (open: boolean) => void
  onSaved: (message: string) => void
}

/**
 * 已投稿视频的封面修改：上传新图片或从视频截取画面，保存后同步列表与详情缓存。
 */
export default function SubmissionCoverDialog({
  submission,
  open,
  onOpenChange,
  onSaved,
}: SubmissionCoverDialogProps) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const objectUrlRef = useRef<string | null>(null)
  const [coverUrl, setCoverUrl] = useState<string | null>(submission.coverUrl ?? null)
  const [previewUrl, setPreviewUrl] = useState<string | null>(null)
  const [uploading, setUploading] = useState(false)
  const [progress, setProgress] = useState<number | null>(null)
  const [extracting, setExtracting] = useState(false)
  const [timeSec, setTimeSec] = useState(0)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  const videoId = Number(submission.id)
  const completed = submission.processingStatus === 'COMPLETED'
  const detailQuery = useGetVideo(videoId, { query: { enabled: open && completed } })
  const videoUrl = detailQuery.data?.videoUrl
  const duration = detailQuery.data?.durationSec ?? submission.durationSec ?? 0
  const busy = uploading || extracting

  const clearPreview = () => {
    if (objectUrlRef.current) {
      URL.revokeObjectURL(objectUrlRef.current)
      objectUrlRef.current = null
    }
    setPreviewUrl(null)
  }

  const applyResult = (updated: VideoManagementVO) => {
    setCoverUrl(updated.coverUrl ?? null)
    clearPreview()
    queryClient.setQueriesData<PageResultVideoManagementVO>(
      { queryKey: getListMySubmissionsQueryKey() },
      (page) => updateSubmissionInPage(page, updated),
    )
    invalidateSubmissionQueries(queryClient, videoId, user?.id)
    setNotice('封面已更新')
    onSaved('封面已更新')
  }

  const handleSelect = async (file: File) => {
    if (busy) {
      return
    }
    setError(null)
    setNotice(null)
    clearPreview()
    const url = URL.createObjectURL(file)
    objectUrlRef.current = url
    setPreviewUrl(url)
    setUploading(true)
    setProgress(0)
    try {
      const updated = await replaceVideoCover(videoId, file, {
        onUploadProgress: (event) => {
          if (typeof event.total === 'number' && event.total > 0) {
            setProgress(Math.min(99, Math.round((event.loaded / event.total) * 100)))
          }
        },
      })
      setProgress(100)
      applyResult(updated)
    } catch (requestError) {
      clearPreview()
      setError(
        requestError instanceof ApiError ? requestError.message : '封面替换失败，请稍后重试',
      )
    } finally {
      setUploading(false)
      setProgress(null)
    }
  }

  const handleExtract = async () => {
    if (busy) {
      return
    }
    setError(null)
    setNotice(null)
    setExtracting(true)
    try {
      const updated = await extractVideoCoverFrame(videoId, Math.max(0, Math.round(timeSec)))
      applyResult(updated)
    } catch (requestError) {
      setError(
        requestError instanceof ApiError ? requestError.message : '封面截取失败，请稍后重试',
      )
    } finally {
      setExtracting(false)
    }
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!next) {
          clearPreview()
        }
        onOpenChange(next)
      }}
    >
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-[560px]">
        <DialogHeader>
          <DialogTitle>修改视频封面</DialogTitle>
          <DialogDescription>
            上传新图片或从视频中截取画面，只更新封面，不影响视频本身与投稿信息。
          </DialogDescription>
        </DialogHeader>

        <div className="flex flex-col gap-4">
          {notice ? (
            <Alert>
              <CheckCircle2 />
              <AlertTitle>{notice}</AlertTitle>
            </Alert>
          ) : null}

          {error ? (
            <Alert variant="destructive">
              <AlertCircle />
              <AlertTitle>封面更新失败</AlertTitle>
              <AlertDescription>{error}</AlertDescription>
            </Alert>
          ) : null}

          <CoverUploadField
            coverUrl={previewUrl ?? coverUrl}
            uploading={uploading}
            progress={progress}
            error={null}
            disabled={busy}
            onSelect={(file) => void handleSelect(file)}
          />

          {completed && videoUrl && duration > 0 ? (
            <div className="flex flex-col gap-3 border-t border-border pt-4">
              <div className="flex items-center gap-2 text-sm font-medium">
                <Scissors className="size-4" />
                从视频截取
              </div>
              <video
                src={videoUrl}
                controls
                preload="metadata"
                className="aspect-video w-full bg-black"
              />
              <div className="flex flex-col gap-1">
                <Slider
                  value={[Math.min(timeSec, duration)]}
                  min={0}
                  max={Math.max(1, duration)}
                  step={1}
                  disabled={busy}
                  aria-label="选择截取时间点"
                  onValueChange={(values) => setTimeSec(values[0] ?? 0)}
                />
                <span className="text-xs text-muted-foreground">
                  截取时间点：{Math.min(timeSec, duration)} 秒 / 共 {duration} 秒
                </span>
              </div>
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="w-fit"
                disabled={busy}
                onClick={() => void handleExtract()}
              >
                <Scissors data-icon="inline-start" />
                {extracting ? '截取中…' : '截取当前画面作为封面'}
              </Button>
            </div>
          ) : null}
        </div>

        <DialogFooter>
          <Button type="button" variant="outline" disabled={busy} onClick={() => onOpenChange(false)}>
            关闭
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
