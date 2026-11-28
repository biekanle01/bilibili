export const AVATAR_MAX_BYTES = 5 * 1024 * 1024
export const AVATAR_MIN_DIMENSION = 128
export const AVATAR_MAX_DIMENSION = 8000
export const AVATAR_MAX_OUTPUT_SIZE = 1024
export const AVATAR_ACCEPT = 'image/jpeg,image/png,image/webp'
export const AVATAR_MIME_TYPES = ['image/jpeg', 'image/png', 'image/webp'] as const

/** 自动重试的退避时间（毫秒）：仅网络 / 5xx 使用，最多 2 次。 */
export const UPLOAD_RETRY_DELAYS = [300, 900] as const

export function validateAvatarType(type: string): string | null {
  if (!(AVATAR_MIME_TYPES as readonly string[]).includes(type)) {
    return '仅支持 JPG、PNG、WebP 格式'
  }
  return null
}

export function validateAvatarSize(size: number): string | null {
  if (!Number.isFinite(size) || size <= 0) {
    return '图片文件无效'
  }
  if (size > AVATAR_MAX_BYTES) {
    return '头像不能超过 5 MB'
  }
  return null
}

export function validateAvatarDimensions(width: number, height: number): string | null {
  if (
    !Number.isFinite(width) ||
    !Number.isFinite(height) ||
    width <= 0 ||
    height <= 0 ||
    width < AVATAR_MIN_DIMENSION ||
    height < AVATAR_MIN_DIMENSION ||
    width > AVATAR_MAX_DIMENSION ||
    height > AVATAR_MAX_DIMENSION
  ) {
    return `图片尺寸需在 ${AVATAR_MIN_DIMENSION}×${AVATAR_MIN_DIMENSION} 到 ${AVATAR_MAX_DIMENSION}×${AVATAR_MAX_DIMENSION} 之间`
  }
  return null
}

export function validateAvatarFile(file: { type: string; size: number }): string | null {
  return validateAvatarType(file.type) ?? validateAvatarSize(file.size)
}

export interface UploadErrorLike {
  code?: number
  status?: number
  message?: string
}

export interface UploadFailure {
  message: string
  retriable: boolean
  conflict: boolean
}

function toErrorLike(error: unknown): UploadErrorLike {
  return typeof error === 'object' && error !== null ? (error as UploadErrorLike) : {}
}

/** 413 / 415 / 409 / 401 / 4xx 一律不自动重试。 */
export function isRetriableUploadError(error: unknown): boolean {
  const { code, status } = toErrorLike(error)
  if (typeof status === 'number' && status >= 400 && status < 500) {
    return false
  }
  if (code === -1 || code === 50_000) {
    return true
  }
  return typeof status === 'number' && status >= 500
}

export function getUploadRetryDelay(retryIndex: number): number | null {
  return UPLOAD_RETRY_DELAYS[retryIndex] ?? null
}

export function mapUploadError(error: unknown): UploadFailure {
  const { code, status } = toErrorLike(error)

  if (code === 40_903 || status === 409) {
    return { message: '资料已在其他页面修改，已刷新，请重试', retriable: false, conflict: true }
  }
  if (code === 41_301 || status === 413) {
    return { message: '头像不能超过 5 MB', retriable: false, conflict: false }
  }
  if (code === 41_501 || status === 415) {
    return { message: '仅支持 JPG、PNG、WebP 格式', retriable: false, conflict: false }
  }
  if (code === 40_101 || status === 401) {
    return { message: '登录状态已失效，请重新登录', retriable: false, conflict: false }
  }
  if (code === 40_001 || status === 400) {
    return { message: '上传文件无效，请重新选择', retriable: false, conflict: false }
  }
  if (isRetriableUploadError(error)) {
    return { message: '网络或服务异常，请稍后重试', retriable: true, conflict: false }
  }
  return { message: '上传失败，请稍后重试', retriable: false, conflict: false }
}

export interface PixelCrop {
  x: number
  y: number
  width: number
  height: number
}

function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image()
    image.crossOrigin = 'anonymous'
    image.onload = () => resolve(image)
    image.onerror = () => reject(new Error('图片加载失败'))
    image.src = src
  })
}

function canvasToBlob(canvas: HTMLCanvasElement, type: string, quality: number): Promise<Blob | null> {
  return new Promise((resolve) => {
    canvas.toBlob((blob) => resolve(blob), type, quality)
  })
}

/**
 * 读取本地图片的解码尺寸，用于上传前校验。
 */
export function readImageDimensions(file: Blob): Promise<{ width: number; height: number }> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file)
    const image = new Image()
    image.onload = () => {
      const size = { width: image.naturalWidth, height: image.naturalHeight }
      URL.revokeObjectURL(url)
      resolve(size)
    }
    image.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new Error('图片无法解析'))
    }
    image.src = url
  })
}

/**
 * 按裁剪区域导出图片：最长边不超过 1024，优先 WebP 0.9，失败回退 JPEG 0.9。
 */
export async function exportCroppedAvatar(
  imageUrl: string,
  area: PixelCrop,
  maxSize = AVATAR_MAX_OUTPUT_SIZE,
): Promise<Blob> {
  const image = await loadImage(imageUrl)
  const width = Math.max(1, Math.round(area.width))
  const height = Math.max(1, Math.round(area.height))
  const scale = Math.min(1, maxSize / Math.max(width, height))
  const outputWidth = Math.max(1, Math.round(width * scale))
  const outputHeight = Math.max(1, Math.round(height * scale))

  const canvas = document.createElement('canvas')
  canvas.width = outputWidth
  canvas.height = outputHeight
  const context = canvas.getContext('2d')
  if (!context) {
    throw new Error('图片处理失败')
  }
  context.imageSmoothingEnabled = true
  context.imageSmoothingQuality = 'high'
  context.drawImage(image, area.x, area.y, width, height, 0, 0, outputWidth, outputHeight)

  const webp = await canvasToBlob(canvas, 'image/webp', 0.9)
  if (webp && webp.type === 'image/webp') {
    return webp
  }
  const jpeg = await canvasToBlob(canvas, 'image/jpeg', 0.9)
  if (!jpeg) {
    throw new Error('图片处理失败')
  }
  return jpeg
}

/** 为 multipart 上传补上扩展名，后端仍以魔数校验为准。 */
export function blobToUploadFile(blob: Blob): File {
  const extension = blob.type === 'image/webp' ? 'webp' : 'jpg'
  return new File([blob], `avatar.${extension}`, { type: blob.type })
}
