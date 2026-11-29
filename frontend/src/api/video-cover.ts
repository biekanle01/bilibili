import type { AxiosRequestConfig } from 'axios'
import type { VideoManagementVO } from '@/api/generated/model'
import { apiMutator } from '@/lib/axios'

export interface CoverUploadResult {
  coverUrl: string
}

function toFormData(file: File): FormData {
  const formData = new FormData()
  formData.append('file', file)
  return formData
}

/**
 * 投稿前上传自定义封面，返回可随发布请求提交的封面地址。
 */
export const uploadDraftVideoCover = (
  file: File,
  options?: AxiosRequestConfig,
): Promise<CoverUploadResult> =>
  apiMutator<CoverUploadResult>(
    {
      url: '/videos/cover',
      method: 'POST',
      headers: { 'Content-Type': 'multipart/form-data' },
      data: toFormData(file),
    },
    options,
  )

/**
 * 替换已有投稿的封面，仅视频投稿者可调用。
 */
export const replaceVideoCover = (
  videoId: number | string,
  file: File,
  options?: AxiosRequestConfig,
): Promise<VideoManagementVO> =>
  apiMutator<VideoManagementVO>(
    {
      url: `/videos/${videoId}/cover`,
      method: 'PUT',
      headers: { 'Content-Type': 'multipart/form-data' },
      data: toFormData(file),
    },
    options,
  )

/**
 * 从视频指定时间点截取画面作为封面。
 */
export const extractVideoCoverFrame = (
  videoId: number | string,
  timeSec: number,
): Promise<VideoManagementVO> =>
  apiMutator<VideoManagementVO>({
    url: `/videos/${videoId}/cover/frame`,
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    data: { timeSec },
  })
