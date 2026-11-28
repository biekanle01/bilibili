import { describe, expect, it } from 'vitest'
import { ApiError } from './axios'
import {
  AVATAR_MAX_BYTES,
  UPLOAD_RETRY_DELAYS,
  getUploadRetryDelay,
  isRetriableUploadError,
  mapUploadError,
  validateAvatarDimensions,
  validateAvatarFile,
  validateAvatarSize,
  validateAvatarType,
} from './profile-upload'

describe('头像本地校验', () => {
  it('MIME 只接受 JPG / PNG / WebP', () => {
    expect(validateAvatarType('image/jpeg')).toBeNull()
    expect(validateAvatarType('image/png')).toBeNull()
    expect(validateAvatarType('image/webp')).toBeNull()
    expect(validateAvatarType('image/gif')).not.toBeNull()
    expect(validateAvatarType('image/svg+xml')).not.toBeNull()
  })

  it('大小上限为 5 MB，空文件无效', () => {
    expect(validateAvatarSize(AVATAR_MAX_BYTES)).toBeNull()
    expect(validateAvatarSize(AVATAR_MAX_BYTES + 1)).toBe('头像不能超过 5 MB')
    expect(validateAvatarSize(0)).toBe('图片文件无效')
  })

  it('尺寸范围 128×128 – 8000×8000', () => {
    expect(validateAvatarDimensions(128, 128)).toBeNull()
    expect(validateAvatarDimensions(8000, 8000)).toBeNull()
    expect(validateAvatarDimensions(127, 128)).not.toBeNull()
    expect(validateAvatarDimensions(128, 8001)).not.toBeNull()
  })

  it('组合校验优先返回类型错误', () => {
    expect(validateAvatarFile({ type: 'image/gif', size: AVATAR_MAX_BYTES + 1 })).toContain('JPG')
    expect(validateAvatarFile({ type: 'image/png', size: AVATAR_MAX_BYTES + 1 })).toContain('5 MB')
  })
})

describe('上传重试策略', () => {
  it('只有网络错误与 5xx 自动重试', () => {
    expect(isRetriableUploadError(new ApiError(-1, '网络异常'))).toBe(true)
    expect(isRetriableUploadError(new ApiError(50_000, '服务异常', 500))).toBe(true)
    expect(isRetriableUploadError({ status: 503 })).toBe(true)
  })

  it('413 / 415 / 409 / 401 不重试', () => {
    expect(isRetriableUploadError(new ApiError(41_301, '超限', 413))).toBe(false)
    expect(isRetriableUploadError(new ApiError(41_501, '类型错误', 415))).toBe(false)
    expect(isRetriableUploadError(new ApiError(40_903, '版本冲突', 409))).toBe(false)
    expect(isRetriableUploadError(new ApiError(40_101, '未登录', 401))).toBe(false)
  })

  it('最多重试 2 次，退避 300 / 900 ms', () => {
    expect(UPLOAD_RETRY_DELAYS).toEqual([300, 900])
    expect(getUploadRetryDelay(0)).toBe(300)
    expect(getUploadRetryDelay(1)).toBe(900)
    expect(getUploadRetryDelay(2)).toBeNull()
  })
})

describe('上传错误码映射', () => {
  it('映射固定文案与可重试性', () => {
    expect(mapUploadError(new ApiError(41_301, '', 413))).toMatchObject({
      retriable: false,
    })
    expect(mapUploadError(new ApiError(41_301, '', 413)).message).toContain('5 MB')
    expect(mapUploadError(new ApiError(41_501, '', 415)).message).toContain('WebP')
    expect(mapUploadError(new ApiError(40_903, '', 409))).toMatchObject({
      conflict: true,
      retriable: false,
    })
    expect(mapUploadError(new ApiError(40_001, '', 400)).retriable).toBe(false)
    expect(mapUploadError(new ApiError(40_101, '', 401)).message).toContain('登录')
    expect(mapUploadError(new ApiError(50_000, '', 500)).retriable).toBe(true)
    expect(mapUploadError(new ApiError(-1, '网络异常')).retriable).toBe(true)
  })
})
