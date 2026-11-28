import { useState } from 'react'
import Cropper, { type Area } from 'react-easy-crop'
import 'react-easy-crop/react-easy-crop.css'
import { Button } from '@/components/ui/button'
import { exportCroppedAvatar, type PixelCrop } from '@/lib/profile-upload'

const ASPECT_OPTIONS = [
  { label: '1:1', value: 1 },
  { label: '4:3', value: 4 / 3 },
  { label: '3:4', value: 3 / 4 },
] as const

interface AvatarCropDialogProps {
  imageUrl: string
  uploading: boolean
  progress: number | null
  error: string | null
  canRetry: boolean
  onConfirm: (blob: Blob) => void
  onRetry: () => void
  onCancel: () => void
}

export default function AvatarCropDialog({
  imageUrl,
  uploading,
  progress,
  error,
  canRetry,
  onConfirm,
  onRetry,
  onCancel,
}: AvatarCropDialogProps) {
  const [crop, setCrop] = useState({ x: 0, y: 0 })
  const [zoom, setZoom] = useState(1)
  const [aspect, setAspect] = useState<number>(ASPECT_OPTIONS[0].value)
  const [croppedArea, setCroppedArea] = useState<PixelCrop | null>(null)
  const [exporting, setExporting] = useState(false)
  const [exportError, setExportError] = useState<string | null>(null)

  const busy = uploading || exporting

  const handleCropComplete = (_area: Area, areaPixels: Area) => {
    setCroppedArea(areaPixels)
  }

  const handleConfirm = async () => {
    if (!croppedArea || busy) {
      return
    }
    setExporting(true)
    setExportError(null)
    try {
      const blob = await exportCroppedAvatar(imageUrl, croppedArea)
      onConfirm(blob)
    } catch {
      setExportError('图片处理失败，请更换图片')
    } finally {
      setExporting(false)
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4"
      role="dialog"
      aria-modal="true"
      aria-label="头像裁剪"
    >
      <div className="flex w-full max-w-lg flex-col border border-border bg-background">
        <div className="flex items-center justify-between border-b border-border px-4 py-3">
          <p className="text-sm font-medium">裁剪头像</p>
          <button
            type="button"
            className="text-sm text-muted-foreground hover:text-foreground disabled:opacity-50"
            onClick={onCancel}
            disabled={busy}
          >
            关闭
          </button>
        </div>

        <div className="relative h-64 w-full bg-black sm:h-80">
          <Cropper
            image={imageUrl}
            crop={crop}
            zoom={zoom}
            aspect={aspect}
            minZoom={1}
            maxZoom={3}
            objectFit="contain"
            showGrid
            onCropChange={setCrop}
            onZoomChange={setZoom}
            onCropComplete={handleCropComplete}
          />
        </div>

        <div className="space-y-4 px-4 py-4">
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">比例</span>
            {ASPECT_OPTIONS.map((option) => (
              <button
                key={option.label}
                type="button"
                className={
                  aspect === option.value
                    ? 'h-10 border border-primary bg-primary px-3 text-xs text-primary-foreground md:h-8'
                    : 'h-10 border border-border bg-background px-3 text-xs hover:bg-muted md:h-8'
                }
                onClick={() => setAspect(option.value)}
                disabled={busy}
              >
                {option.label}
              </button>
            ))}
          </div>

          <label className="flex items-center gap-3 text-xs text-muted-foreground">
            <span className="shrink-0">缩放</span>
            <input
              type="range"
              min={1}
              max={3}
              step={0.01}
              value={zoom}
              className="h-1 w-full accent-primary"
              onChange={(event) => setZoom(Number(event.target.value))}
              disabled={busy}
            />
            <span className="w-10 text-right tabular-nums">{zoom.toFixed(1)}×</span>
          </label>

          {uploading ? (
            <div className="space-y-1">
              <div className="h-1 w-full bg-muted">
                <div
                  className="h-1 bg-primary transition-[width]"
                  style={{ width: `${progress ?? 0}%` }}
                />
              </div>
              <p className="text-xs text-muted-foreground">上传中 {progress ?? 0}%</p>
            </div>
          ) : null}

          {exportError ?? error ? (
            <p className="text-xs text-destructive">{exportError ?? error}</p>
          ) : null}
        </div>

        <div className="flex flex-wrap items-center justify-end gap-2 border-t border-border px-4 py-3">
          <Button
            variant="outline"
            size="lg"
            className="h-11 md:h-9"
            onClick={onCancel}
            disabled={busy}
          >
            取消
          </Button>
          {error && canRetry && !uploading ? (
            <Button size="lg" className="h-11 md:h-9" onClick={onRetry}>
              重试上传
            </Button>
          ) : (
            <Button
              size="lg"
              className="h-11 md:h-9"
              onClick={() => void handleConfirm()}
              disabled={busy || !croppedArea}
            >
              {uploading ? '上传中…' : exporting ? '处理中…' : '确认裁剪并上传'}
            </Button>
          )}
        </div>
      </div>
    </div>
  )
}
