import { useCallback, useEffect, useRef, useState, type ChangeEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { Upload } from 'lucide-react'
import {
  getGetUserProfileQueryKey,
  getUserProfile,
  uploadAvatar,
} from '@/api/generated/profile/profile'
import type { UserProfileVO } from '@/api/generated/model'
import AvatarCropDialog from '@/components/profile/AvatarCropDialog'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import {
  AVATAR_ACCEPT,
  blobToUploadFile,
  getUploadRetryDelay,
  mapUploadError,
  readImageDimensions,
  validateAvatarDimensions,
  validateAvatarFile,
  type UploadFailure,
} from '@/lib/profile-upload'
import { safeUrl } from '@/lib/safe-url'

const sleep = (ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms))

export default function AvatarCard({
  profile,
  editable,
}: {
  profile: UserProfileVO
  editable: boolean
}) {
  const { updateUser } = useAuth()
  const queryClient = useQueryClient()
  const inputRef = useRef<HTMLInputElement>(null)
  const versionRef = useRef(profile.version)
  const uploadingRef = useRef(false)
  const mountedRef = useRef(true)
  const objectUrlRef = useRef<string | null>(null)
  const fileSequenceRef = useRef(0)

  const [cropUrl, setCropUrl] = useState<string | null>(null)
  const [pendingBlob, setPendingBlob] = useState<Blob | null>(null)
  const [uploading, setUploading] = useState(false)
  const [progress, setProgress] = useState<number | null>(null)
  const [failure, setFailure] = useState<UploadFailure | null>(null)
  const [localError, setLocalError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  useEffect(() => {
    versionRef.current = profile.version
  }, [profile.version])

  const closeCrop = useCallback(() => {
    if (objectUrlRef.current) {
      URL.revokeObjectURL(objectUrlRef.current)
      objectUrlRef.current = null
    }
    setCropUrl(null)
  }, [])

  useEffect(() => {
    mountedRef.current = true
    return () => {
      mountedRef.current = false
      if (objectUrlRef.current) {
        URL.revokeObjectURL(objectUrlRef.current)
        objectUrlRef.current = null
      }
    }
  }, [])

  const refreshProfile = useCallback(async (): Promise<UserProfileVO | null> => {
    try {
      const fresh = await getUserProfile()
      versionRef.current = fresh.version
      queryClient.setQueryData(getGetUserProfileQueryKey(), fresh)
      updateUser({ nickname: fresh.nickname, avatarUrl: fresh.avatarUrl })
      return fresh
    } catch {
      return null
    }
  }, [queryClient, updateUser])

  const uploadBlob = useCallback(
    async (blob: Blob) => {
      if (uploadingRef.current) {
        return
      }
      uploadingRef.current = true
      setUploading(true)
      setFailure(null)
      setLocalError(null)
      setNotice(null)
      setProgress(0)

      let retries = 0
      try {
        for (;;) {
          try {
            const result = await uploadAvatar(
              { file: blobToUploadFile(blob) },
              { version: versionRef.current },
              {
                onUploadProgress: (event) => {
                  if (typeof event.total === 'number' && event.total > 0) {
                    const percent = Math.round((event.loaded / event.total) * 100)
                    setProgress(Math.min(100, Math.max(0, percent)))
                  }
                },
              },
            )
            if (!mountedRef.current) {
              return
            }
            const extended = result as typeof result & {
              pendingAvatarUrl?: string | null
              reviewStatus?: string
            }
            versionRef.current = result.version
            setProgress(100)
            if (extended.reviewStatus === 'APPROVED' || extended.reviewStatus === undefined) {
              queryClient.setQueryData<UserProfileVO>(getGetUserProfileQueryKey(), (old) =>
                old
                  ? {
                      ...old,
                      avatarUrl: result.avatarUrl,
                      version: result.version,
                      updatedAt: result.updatedAt,
                    }
                  : old,
              )
              updateUser({ avatarUrl: result.avatarUrl })
              setNotice('头像已更新')
            } else if (extended.reviewStatus === 'REJECTED') {
              setNotice('头像未通过审核，原有头像保持不变')
            } else {
              queryClient.setQueryData<UserProfileVO>(getGetUserProfileQueryKey(), (old) =>
                old ? { ...old, version: result.version, updatedAt: result.updatedAt } : old,
              )
              setNotice('头像已提交审核，审核通过后自动生效')
            }
            void queryClient.invalidateQueries({ queryKey: ['avatar-history'] })
            setPendingBlob(null)
            closeCrop()
            return
          } catch (error) {
            const mapped = mapUploadError(error)
            if (mapped.conflict) {
              const fresh = await refreshProfile()
              if (fresh && mountedRef.current) {
                setNotice('资料已在其他页面修改，已刷新')
              }
            }
            const delay = mapped.retriable ? getUploadRetryDelay(retries) : null
            if (delay !== null) {
              retries += 1
              setProgress(0)
              await sleep(delay)
              continue
            }
            if (!mountedRef.current) {
              return
            }
            setFailure(mapped)
            setProgress(null)
            return
          }
        }
      } finally {
        uploadingRef.current = false
        if (mountedRef.current) {
          setUploading(false)
        }
      }
    },
    [closeCrop, queryClient, refreshProfile, updateUser],
  )

  const handleFileChange = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) {
      return
    }

    setFailure(null)
    setLocalError(null)
    setNotice(null)
    setProgress(null)

    const fileError = validateAvatarFile(file)
    if (fileError) {
      setLocalError(fileError)
      return
    }

    const sequence = fileSequenceRef.current + 1
    fileSequenceRef.current = sequence
    try {
      const size = await readImageDimensions(file)
      if (fileSequenceRef.current !== sequence) {
        return
      }
      const dimensionError = validateAvatarDimensions(size.width, size.height)
      if (dimensionError) {
        setLocalError(dimensionError)
        return
      }
    } catch {
      if (fileSequenceRef.current === sequence) {
        setLocalError('图片无法解析，请更换图片')
      }
      return
    }

    if (objectUrlRef.current) {
      URL.revokeObjectURL(objectUrlRef.current)
    }
    const url = URL.createObjectURL(file)
    objectUrlRef.current = url
    setPendingBlob(null)
    setCropUrl(url)
  }

  const handleConfirm = (blob: Blob) => {
    setPendingBlob(blob)
    void uploadBlob(blob)
  }

  const retryUpload = () => {
    if (pendingBlob) {
      void uploadBlob(pendingBlob)
    }
  }

  const initial = Array.from(profile.nickname)[0]?.toUpperCase() ?? ''

  return (
    <div className="border border-border p-4">
      <div className="mx-auto w-full max-w-[280px]">
        <div className="aspect-square w-full overflow-hidden border border-border bg-muted">
          {safeUrl(profile.avatarUrl) ? (
            <img
              src={safeUrl(profile.avatarUrl)}
              alt={profile.nickname}
              className="h-full w-full object-cover"
            />
          ) : (
            <div className="flex h-full w-full items-center justify-center bg-secondary text-5xl font-semibold text-secondary-foreground">
              {initial}
            </div>
          )}
        </div>

        {editable ? (
          <>
            <input
              ref={inputRef}
              type="file"
              accept={AVATAR_ACCEPT}
              className="hidden"
              onChange={(event) => void handleFileChange(event)}
            />
            <Button
              variant="outline"
              size="lg"
              className="mt-4 h-11 w-full md:h-9"
              onClick={() => inputRef.current?.click()}
              disabled={uploading}
            >
              <Upload />
              {uploading ? '上传中…' : '更换头像'}
            </Button>

            <p className="mt-2 text-xs leading-relaxed text-muted-foreground">
              支持 JPG / PNG / WebP，不超过 5 MB，尺寸 128×128 – 8000×8000 px。
            </p>

            {uploading && progress !== null ? (
              <div className="mt-3 space-y-1">
                <div className="h-1 w-full bg-muted">
                  <div
                    className="h-1 bg-primary transition-[width]"
                    style={{ width: `${progress}%` }}
                  />
                </div>
                <p className="text-xs text-muted-foreground">上传中 {progress}%</p>
              </div>
            ) : null}

            {localError ? <p className="mt-2 text-xs text-destructive">{localError}</p> : null}
            {failure ? <p className="mt-2 text-xs text-destructive">{failure.message}</p> : null}
            {notice ? <p className="mt-2 text-xs text-muted-foreground">{notice}</p> : null}

            {!cropUrl && failure && pendingBlob ? (
              <Button variant="outline" size="lg" className="mt-3 w-full" onClick={retryUpload}>
                重试上传
              </Button>
            ) : null}
          </>
        ) : null}
      </div>

      {cropUrl ? (
        <AvatarCropDialog
          imageUrl={cropUrl}
          uploading={uploading}
          progress={progress}
          error={failure?.message ?? null}
          canRetry={pendingBlob !== null}
          onConfirm={handleConfirm}
          onRetry={retryUpload}
          onCancel={closeCrop}
        />
      ) : null}
    </div>
  )
}
