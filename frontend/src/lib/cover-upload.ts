export const COVER_MAX_BYTES = 5 * 1024 * 1024
export const COVER_MIN_WIDTH = 160
export const COVER_MIN_HEIGHT = 90
export const COVER_MAX_DIMENSION = 8000
export const COVER_ACCEPT = 'image/jpeg,image/png,image/webp'
export const COVER_MIME_TYPES = ['image/jpeg', 'image/png', 'image/webp'] as const

export function validateCoverType(type: string): string | null {
  if (!(COVER_MIME_TYPES as readonly string[]).includes(type)) {
    return '封面仅支持 JPG、PNG、WebP 格式'
  }
  return null
}

export function validateCoverSize(size: number): string | null {
  if (!Number.isFinite(size) || size <= 0) {
    return '封面文件无效'
  }
  if (size > COVER_MAX_BYTES) {
    return '封面不能超过 5 MB'
  }
  return null
}

export function validateCoverDimensions(width: number, height: number): string | null {
  if (
    !Number.isFinite(width) ||
    !Number.isFinite(height) ||
    width < COVER_MIN_WIDTH ||
    height < COVER_MIN_HEIGHT ||
    width > COVER_MAX_DIMENSION ||
    height > COVER_MAX_DIMENSION
  ) {
    return `封面尺寸需在 ${COVER_MIN_WIDTH}×${COVER_MIN_HEIGHT} 到 ${COVER_MAX_DIMENSION}×${COVER_MAX_DIMENSION} 之间`
  }
  return null
}

/**
 * 校验封面格式与大小；返回 null 表示通过。
 */
export function validateCoverFile(file: { type: string; size: number }): string | null {
  return validateCoverType(file.type) ?? validateCoverSize(file.size)
}
