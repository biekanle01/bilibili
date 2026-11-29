import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import axios from 'axios'
import { AlertCircle, CheckCircle2, Upload } from 'lucide-react'
import { useListVideoCategories } from '@/api/generated/category/category'
import {
  cancelVideoUpload,
  completeVideoUpload,
  initVideoUpload,
} from '@/api/generated/upload/upload'
import { getVideoProcessingStatus } from '@/api/generated/video/video'
import type { UploadCompleteRequest, UploadInitVO } from '@/api/generated/model'
import { uploadDraftVideoCover } from '@/api/video-cover'
import CoverUploadField from '@/components/submission/CoverUploadField'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Progress } from '@/components/ui/progress'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import { favoriteLoginPath } from '@/lib/favorite-state'
import {
  VIDEO_DESCRIPTION_MAX_LENGTH,
  VIDEO_TITLE_MAX_LENGTH,
  formatFileSize,
  validateUploadForm,
  validateVideoFile,
} from '@/lib/upload-validation'

type Phase =
  | 'idle'
  | 'uploading'
  | 'confirming'
  | 'confirmFailed'
  | 'processing'
  | 'processingFailed'
  | 'success'

export default function UploadPage() {
  const { status } = useAuth()
  const navigate = useNavigate()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const fileInputRef = useRef<HTMLInputElement>(null)
  const abortRef = useRef<AbortController | null>(null)
  const uploadIdRef = useRef<string | null>(null)
  const taskActiveRef = useRef(false)
  const stageRef = useRef<'init' | 'upload' | 'confirm'>('init')
  const redirectTimerRef = useRef<number | null>(null)
  const videoIdRef = useRef<string | null>(null)

  const [file, setFile] = useState<File | null>(null)
  const [previewUrl, setPreviewUrl] = useState<string | null>(null)
  const [coverUrl, setCoverUrl] = useState<string | null>(null)
  const [coverPreviewUrl, setCoverPreviewUrl] = useState<string | null>(null)
  const [coverUploading, setCoverUploading] = useState(false)
  const [coverProgress, setCoverProgress] = useState<number | null>(null)
  const [coverError, setCoverError] = useState<string | null>(null)
  const coverObjectUrlRef = useRef<string | null>(null)
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [phase, setPhase] = useState<Phase>('idle')
  const [progress, setProgress] = useState(0)
  const [error, setError] = useState<string | null>(null)

  const { data: categories = [] } = useListVideoCategories({
    query: { enabled: status === 'AUTHENTICATED', staleTime: 5 * 60_000 },
  })

  const busy =
    phase === 'uploading' || phase === 'confirming' || phase === 'processing' || coverUploading

  useEffect(() => {
    if (status !== 'ANONYMOUS') {
      restoringSeenRef.current = true
      return
    }
    if (getToken() && !restoringSeenRef.current) {
      return
    }
    navigate(favoriteLoginPath('/upload', ''), { replace: true })
  }, [status, navigate])

  useEffect(() => {
    if (!file) {
      setPreviewUrl(null)
      return
    }
    const url = URL.createObjectURL(file)
    setPreviewUrl(url)
    return () => URL.revokeObjectURL(url)
  }, [file])

  useEffect(() => {
    if (!busy) {
      return
    }
    const handler = (event: BeforeUnloadEvent) => {
      event.preventDefault()
      event.returnValue = ''
    }
    window.addEventListener('beforeunload', handler)
    return () => window.removeEventListener('beforeunload', handler)
  }, [busy])

  useEffect(
    () => () => {
      if (redirectTimerRef.current !== null) {
        window.clearTimeout(redirectTimerRef.current)
      }
      abortRef.current?.abort()
      if (coverObjectUrlRef.current) {
        URL.revokeObjectURL(coverObjectUrlRef.current)
        coverObjectUrlRef.current = null
      }
      const id = uploadIdRef.current
      if (taskActiveRef.current && id) {
        const token = getToken()
        const base = import.meta.env.VITE_API_BASE_URL ?? '/api'
        void fetch(`${base}/videos/upload/${id}`, {
          method: 'DELETE',
          keepalive: true,
          headers: token ? { Authorization: `Bearer ${token}` } : undefined,
        }).catch(() => undefined)
      }
    },
    [],
  )

  const resetTask = async () => {
    abortRef.current?.abort()
    abortRef.current = null
    const id = uploadIdRef.current
    uploadIdRef.current = null
    taskActiveRef.current = false
    if (id) {
      try {
        await cancelVideoUpload(id)
      } catch {
        // 取消失败不阻断界面重置，后端清理任务会兜底
      }
    }
    setProgress(0)
  }

  const handleSelectFile = async (selected: File | null) => {
    if (busy) {
      return
    }
    await resetTask()
    setError(null)
    setPhase('idle')
    const validation = validateVideoFile(selected)
    if (validation) {
      setFile(null)
      setError(validation)
      if (fileInputRef.current) {
        fileInputRef.current.value = ''
      }
      return
    }
    setFile(selected)
  }

  const clearCoverPreview = () => {
    if (coverObjectUrlRef.current) {
      URL.revokeObjectURL(coverObjectUrlRef.current)
      coverObjectUrlRef.current = null
    }
    setCoverPreviewUrl(null)
  }

  const handleSelectCover = async (selected: File) => {
    if (coverUploading) {
      return
    }
    setCoverError(null)
    clearCoverPreview()
    const url = URL.createObjectURL(selected)
    coverObjectUrlRef.current = url
    setCoverPreviewUrl(url)
    setCoverUrl(null)
    setCoverUploading(true)
    setCoverProgress(0)
    try {
      const result = await uploadDraftVideoCover(selected, {
        onUploadProgress: (event) => {
          if (typeof event.total === 'number' && event.total > 0) {
            setCoverProgress(Math.min(99, Math.round((event.loaded / event.total) * 100)))
          }
        },
      })
      if (!result.coverUrl) {
        throw new ApiError(-1, '封面上传结果异常，请重试')
      }
      setCoverUrl(result.coverUrl)
      setCoverProgress(100)
      clearCoverPreview()
    } catch (requestError) {
      clearCoverPreview()
      setCoverError(
        requestError instanceof ApiError ? requestError.message : '封面上传失败，请稍后重试',
      )
    } finally {
      setCoverUploading(false)
      setCoverProgress(null)
    }
  }

  const handleRemoveCover = () => {
    clearCoverPreview()
    setCoverUrl(null)
    setCoverError(null)
  }

  const handleApiError = (requestError: unknown, fallback: string) => {
    if (requestError instanceof ApiError && requestError.code === 40101) {
      navigate(favoriteLoginPath('/upload', ''), { replace: true })
      return
    }
    setError(requestError instanceof ApiError ? requestError.message : fallback)
  }

  const publish = async (uploadId: string) => {
    setPhase('confirming')
    const payload = {
      uploadId,
      title: title.trim(),
      description: description.trim(),
      categoryId: Number(categoryId),
      ...(coverUrl ? { coverUrl } : {}),
    }
    const result = await completeVideoUpload(payload as UploadCompleteRequest)
    if (!result.videoId) {
      throw new ApiError(-1, '发布结果异常，请重试')
    }
    taskActiveRef.current = false
    uploadIdRef.current = null
    videoIdRef.current = result.videoId
    setProgress(100)
    setPhase('processing')
    await pollProcessing(result.videoId)
  }

  const pollProcessing = async (videoId: string) => {
    const startedAt = Date.now()
    const poll = async (): Promise<void> => {
      try {
        const status = await getVideoProcessingStatus(Number(videoId))
        if (status.status === 'COMPLETED') {
          setPhase('success')
          navigate(`/video/${videoId}`, { replace: true })
          return
        }
        if (status.status === 'FAILED') {
          setPhase('processingFailed')
          setError(status.error ?? '视频处理失败，系统将自动重试')
          return
        }
      } catch (requestError) {
        if (Date.now() - startedAt > 180_000) {
          setPhase('processingFailed')
          handleApiError(requestError, '查询视频处理状态失败')
          return
        }
      }
      if (Date.now() - startedAt > 180_000) {
        setPhase('processingFailed')
        setError('视频处理时间较长，请稍后刷新页面查看结果')
        return
      }
      redirectTimerRef.current = window.setTimeout(() => {
        void poll()
      }, 1500)
    }
    await poll()
  }

  const startUpload = async () => {
    if (coverUploading) {
      setError('封面仍在上传中，请稍候再发布')
      return
    }
    if (busy) {
      return
    }
    const fileError = validateVideoFile(file)
    if (fileError) {
      setError(fileError)
      return
    }
    const formError = validateUploadForm({ title, description, categoryId })
    if (formError) {
      setError(formError)
      return
    }
    setError(null)
    setProgress(0)
    setPhase('uploading')

    let init: UploadInitVO | null = null
    try {
      stageRef.current = 'init'
      init = await initVideoUpload({
        filename: file!.name,
        contentType: 'video/mp4',
        fileSize: file!.size,
      })
      if (!init.uploadId || !init.uploadUrl) {
        throw new ApiError(-1, '上传凭证无效，请重试')
      }
      uploadIdRef.current = init.uploadId
      taskActiveRef.current = true

      const controller = new AbortController()
      abortRef.current = controller
      stageRef.current = 'upload'
      await axios.put(init.uploadUrl, file, {
        headers: init.requiredHeaders as Record<string, string>,
        signal: controller.signal,
        timeout: 0,
        onUploadProgress: (event) => {
          if (event.total) {
            setProgress(Math.min(99, Math.round((event.loaded / event.total) * 100)))
          }
        },
      })
      abortRef.current = null

      stageRef.current = 'confirm'
      await publish(init.uploadId)
    } catch (requestError) {
      if (axios.isCancel(requestError)) {
        return
      }
      if (stageRef.current === 'confirm' && uploadIdRef.current) {
        setPhase('confirmFailed')
      } else {
        await resetTask()
        setPhase('idle')
      }
      handleApiError(requestError, '上传失败，请检查网络后重试')
    }
  }

  const retryPublish = async () => {
    const id = uploadIdRef.current
    if (!id || busy) {
      return
    }
    setError(null)
    try {
      await publish(id)
    } catch (requestError) {
      setPhase('confirmFailed')
      handleApiError(requestError, '发布失败，可重试发布')
    }
  }

  const cancelUpload = async () => {
    await resetTask()
    setPhase('idle')
    setError(null)
    if (fileInputRef.current) {
      fileInputRef.current.value = ''
    }
    setFile(null)
  }

  if (status === 'RESTORING' || status === 'ANONYMOUS') {
    return (
      <div className="mx-auto flex w-full max-w-[900px] flex-col gap-4">
        <Skeleton className="h-7 w-32" />
        <Skeleton className="h-64 w-full" />
      </div>
    )
  }

  return (
    <div className="mx-auto flex w-full max-w-[900px] flex-col gap-5">
      <div className="flex flex-col gap-1 border-b border-border pb-3">
        <h1 className="flex items-center gap-2 text-xl font-semibold">
          <Upload className="size-5" />
          视频投稿
        </h1>
        <span className="text-xs text-muted-foreground">
          仅支持 MP4，文件直传 MinIO，发布后自动跳转视频详情页
        </span>
      </div>

      {error ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>上传未完成</AlertTitle>
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      ) : null}

      {phase === 'success' ? (
        <Alert>
          <CheckCircle2 />
          <AlertTitle>处理完成</AlertTitle>
          <AlertDescription>视频已转码并发布，正在跳转到详情页…</AlertDescription>
        </Alert>
      ) : null}

      {phase === 'processing' ? (
        <Alert>
          <AlertTitle>视频已上传，正在处理</AlertTitle>
          <AlertDescription>后台正在转码并生成封面，完成后会自动跳转到详情页。</AlertDescription>
        </Alert>
      ) : null}

      <Card>
        <CardHeader>
          <CardTitle>视频文件</CardTitle>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          <Input
            ref={fileInputRef}
            type="file"
            accept=".mp4,video/mp4"
            aria-label="选择视频文件"
            disabled={busy || phase === 'success'}
            onChange={(event) => void handleSelectFile(event.target.files?.[0] ?? null)}
          />
          {file ? (
            <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
              <span className="min-w-0 truncate">{file.name}</span>
              <span className="text-muted-foreground">{formatFileSize(file.size)}</span>
            </div>
          ) : (
            <span className="text-xs text-muted-foreground">请选择本地 MP4 视频文件</span>
          )}

          {previewUrl ? (
            <video
              src={previewUrl}
              controls
              preload="metadata"
              className="aspect-video w-full bg-black"
            />
          ) : null}

          {phase === 'uploading' || phase === 'confirming' || progress > 0 ? (
            <div className="flex flex-col gap-1">
              <Progress value={progress} aria-label="上传进度" />
              <span className="text-xs text-muted-foreground">
                {phase === 'processing'
                  ? '视频已上传，正在后台转码并生成封面…'
                  : phase === 'confirming'
                    ? '文件已上传，正在发布视频…'
                    : `上传进度 ${progress}%`}
              </span>
            </div>
          ) : null}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>视频封面</CardTitle>
        </CardHeader>
        <CardContent>
          <CoverUploadField
            coverUrl={coverPreviewUrl ?? coverUrl}
            uploading={coverUploading}
            progress={coverProgress}
            error={coverError}
            disabled={busy || phase === 'success'}
            onSelect={(selected) => void handleSelectCover(selected)}
            onRemove={coverUrl ? handleRemoveCover : undefined}
          />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>视频信息</CardTitle>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          <label className="flex flex-col gap-1.5">
            <span className="text-sm font-medium">标题</span>
            <Input
              value={title}
              maxLength={VIDEO_TITLE_MAX_LENGTH}
              placeholder="请输入视频标题"
              disabled={busy || phase === 'success'}
              onChange={(event) => setTitle(event.target.value)}
            />
            <span className="text-right text-xs text-muted-foreground">
              {Array.from(title).length}/{VIDEO_TITLE_MAX_LENGTH}
            </span>
          </label>

          <label className="flex flex-col gap-1.5">
            <span className="text-sm font-medium">简介</span>
            <textarea
              value={description}
              maxLength={VIDEO_DESCRIPTION_MAX_LENGTH}
              placeholder="介绍一下这个视频（选填）"
              disabled={busy || phase === 'success'}
              className="min-h-24 w-full resize-y border border-input bg-transparent px-3 py-2 text-sm outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-50"
              onChange={(event) => setDescription(event.target.value)}
            />
            <span className="text-right text-xs text-muted-foreground">
              {Array.from(description).length}/{VIDEO_DESCRIPTION_MAX_LENGTH}
            </span>
          </label>

          <div className="flex flex-col gap-1.5">
            <span className="text-sm font-medium">分类</span>
            <Select
              value={categoryId}
              disabled={busy || phase === 'success'}
              onValueChange={setCategoryId}
            >
              <SelectTrigger className="w-full" aria-label="选择视频分类">
                <SelectValue placeholder="请选择视频分类" />
              </SelectTrigger>
              <SelectContent>
                <SelectGroup>
                  {categories.map((category) =>
                    category.id ? (
                      <SelectItem key={category.id} value={category.id}>
                        {category.name ?? '未命名分类'}
                      </SelectItem>
                    ) : null,
                  )}
                </SelectGroup>
              </SelectContent>
            </Select>
          </div>
        </CardContent>
      </Card>

      <div className="flex flex-wrap items-center gap-3">
        <Button
          type="button"
          disabled={busy || phase === 'success' || phase === 'processingFailed'}
          onClick={() => void startUpload()}
        >
          <Upload data-icon="inline-start" />
          {phase === 'uploading'
            ? '上传中…'
            : phase === 'confirming'
              ? '发布中…'
              : phase === 'processing'
                ? '处理中…'
                : '开始上传'}
        </Button>
        {phase === 'confirmFailed' ? (
          <Button type="button" variant="outline" disabled={busy} onClick={() => void retryPublish()}>
            重试发布
          </Button>
        ) : null}
        {phase === 'processingFailed' && videoIdRef.current ? (
          <Button
            type="button"
            variant="outline"
            onClick={() => {
              setError(null)
              setPhase('processing')
              void pollProcessing(videoIdRef.current!)
            }}
          >
            重新查询状态
          </Button>
        ) : null}
        {phase === 'uploading' || phase === 'confirming' || phase === 'confirmFailed' ? (
          <Button type="button" variant="outline" disabled={busy} onClick={() => void cancelUpload()}>
            取消上传
          </Button>
        ) : null}
      </div>
    </div>
  )
}
