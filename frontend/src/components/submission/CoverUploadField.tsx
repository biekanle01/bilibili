import { useRef, useState, type ChangeEvent } from 'react'
import { ImagePlus, Upload, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Progress } from '@/components/ui/progress'
import {
  COVER_ACCEPT,
  validateCoverDimensions,
  validateCoverFile,
} from '@/lib/cover-upload'
import { readImageDimensions } from '@/lib/profile-upload'

interface CoverUploadFieldProps {
  coverUrl: string | null
  uploading?: boolean
  progress?: number | null
  error?: string | null
  disabled?: boolean
  onSelect: (file: File) => void
  onRemove?: () => void
}

/**
 * 封面选择与预览：本地校验格式、大小和尺寸后交给父组件上传。
 */
export default function CoverUploadField({
  coverUrl,
  uploading = false,
  progress = null,
  error = null,
  disabled = false,
  onSelect,
  onRemove,
}: CoverUploadFieldProps) {
  const inputRef = useRef<HTMLInputElement>(null)
  const sequenceRef = useRef(0)
  const [localError, setLocalError] = useState<string | null>(null)

  const handleFileChange = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) {
      return
    }
    setLocalError(null)
    const fileError = validateCoverFile(file)
    if (fileError) {
      setLocalError(fileError)
      return
    }
    sequenceRef.current += 1
    const current = sequenceRef.current
    try {
      const size = await readImageDimensions(file)
      if (current !== sequenceRef.current) {
        return
      }
      const dimensionError = validateCoverDimensions(size.width, size.height)
      if (dimensionError) {
        setLocalError(dimensionError)
        return
      }
    } catch {
      setLocalError('封面图片无法解析，请更换图片')
      return
    }
    onSelect(file)
  }

  const displayError = localError ?? error

  return (
    <div className="flex flex-col gap-3">
      <input
        ref={inputRef}
        type="file"
        accept={COVER_ACCEPT}
        className="hidden"
        disabled={disabled || uploading}
        onChange={(event) => void handleFileChange(event)}
      />

      <div className="relative aspect-video w-full max-w-md overflow-hidden border border-border bg-muted">
        {coverUrl ? (
          <img src={coverUrl} alt="视频封面预览" className="size-full object-cover" />
        ) : (
          <div className="flex size-full flex-col items-center justify-center gap-1 text-muted-foreground">
            <ImagePlus className="size-6" />
            <span className="text-xs">未设置自定义封面，将使用系统自动生成封面</span>
          </div>
        )}
      </div>

      <div className="flex flex-wrap items-center gap-2">
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={disabled || uploading}
          onClick={() => inputRef.current?.click()}
        >
          <Upload data-icon="inline-start" />
          {uploading ? '上传中…' : coverUrl ? '更换封面' : '选择封面'}
        </Button>
        {coverUrl && onRemove ? (
          <Button
            type="button"
            variant="ghost"
            size="sm"
            disabled={disabled || uploading}
            onClick={() => {
              setLocalError(null)
              onRemove()
            }}
          >
            <X data-icon="inline-start" />
            移除
          </Button>
        ) : null}
      </div>

      {uploading && progress !== null ? (
        <div className="flex max-w-md flex-col gap-1">
          <Progress value={progress} aria-label="封面上传进度" />
          <span className="text-xs text-muted-foreground">封面上传中 {progress}%</span>
        </div>
      ) : null}

      {displayError ? <p className="text-xs text-destructive">{displayError}</p> : null}
      <p className="text-xs text-muted-foreground">
        支持 JPG / PNG / WebP，不超过 5 MB，建议使用 16:9 横图；自定义封面优先于自动生成封面。
      </p>
    </div>
  )
}
