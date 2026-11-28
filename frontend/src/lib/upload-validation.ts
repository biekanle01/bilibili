export const VIDEO_TITLE_MAX_LENGTH = 120
export const VIDEO_DESCRIPTION_MAX_LENGTH = 2000

const configuredMaxSize = Number(import.meta.env.VITE_VIDEO_UPLOAD_MAX_SIZE_BYTES)

/**
 * 前端上传大小上限，需与后端 app.upload.max-size-bytes 保持一致。
 */
export const VIDEO_UPLOAD_MAX_SIZE_BYTES =
  Number.isFinite(configuredMaxSize) && configuredMaxSize > 0
    ? configuredMaxSize
    : 100 * 1024 * 1024

export interface VideoFileLike {
  name: string
  type: string
  size: number
}

export interface UploadFormValues {
  title: string
  description: string
  categoryId: string
}

/**
 * 校验视频文件扩展名、MIME 类型与大小；返回 null 表示通过。
 */
export function validateVideoFile(file: VideoFileLike | null | undefined): string | null {
  if (!file) {
    return '请选择视频文件'
  }
  if (!file.name.toLowerCase().endsWith('.mp4')) {
    return '仅支持 MP4 格式的视频文件'
  }
  if (file.type !== 'video/mp4') {
    return '视频 MIME 类型必须为 video/mp4'
  }
  if (file.size <= 0) {
    return '视频文件不能为空'
  }
  if (file.size > VIDEO_UPLOAD_MAX_SIZE_BYTES) {
    return `视频文件不能超过 ${formatFileSize(VIDEO_UPLOAD_MAX_SIZE_BYTES)}`
  }
  return null
}

/**
 * 校验标题、简介与分类；返回 null 表示通过。
 */
export function validateUploadForm(values: UploadFormValues): string | null {
  const title = values.title.trim()
  if (!title) {
    return '请填写视频标题'
  }
  if (Array.from(title).length > VIDEO_TITLE_MAX_LENGTH) {
    return `视频标题不能超过 ${VIDEO_TITLE_MAX_LENGTH} 个字符`
  }
  if (Array.from(values.description.trim()).length > VIDEO_DESCRIPTION_MAX_LENGTH) {
    return `视频简介不能超过 ${VIDEO_DESCRIPTION_MAX_LENGTH} 个字符`
  }
  const categoryId = Number(values.categoryId)
  if (!values.categoryId || !Number.isInteger(categoryId) || categoryId <= 0) {
    return '请选择视频分类'
  }
  return null
}

/**
 * 格式化文件大小，用于展示。
 */
export function formatFileSize(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes < 0) {
    return '0 B'
  }
  if (bytes < 1024) {
    return `${bytes} B`
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`
  }
  if (bytes < 1024 * 1024 * 1024) {
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
  }
  return `${(bytes / (1024 * 1024 * 1024)).toFixed(1)} GB`
}
