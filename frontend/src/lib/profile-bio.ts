import { countCodePoints } from './profile-validation'

export const BIO_MAX_LENGTH = 200

export interface BioValidationResult {
  valid: boolean
  error: string | null
  /** trim 后的值；空字符串表示清空简介。 */
  trimmed: string
  length: number
}

/** 前端即时校验，规则与后端 200 码点上限保持一致；空简介允许。 */
export function validateBioInput(value: string): BioValidationResult {
  const trimmed = value.trim()
  const length = countCodePoints(trimmed)
  const error = length > BIO_MAX_LENGTH ? `个人简介不能超过 ${BIO_MAX_LENGTH} 个字符` : null
  return { valid: error === null, error, trimmed, length }
}

/** 与已保存值比较（忽略首尾空白），相同则不发起请求。 */
export function shouldSaveBio(draft: string, saved: string | null): boolean {
  return draft.trim() !== (saved ?? '').trim()
}

export interface BioSaveFailure {
  message: string
  conflict: boolean
}

/** 保存简介失败时的固定文案；版本冲突需要重新拉取资料。 */
export function mapBioSaveError(error: unknown): BioSaveFailure {
  const like =
    typeof error === 'object' && error !== null
      ? (error as { code?: number; status?: number })
      : {}
  const status = typeof like.status === 'number' ? like.status : undefined

  if (like.code === 40_903) {
    return { message: '资料已在其他页面修改，请刷新后重试', conflict: true }
  }
  if (like.code === 40_101) {
    return { message: '登录状态已失效，请重新登录', conflict: false }
  }
  if (like.code === 40_001) {
    return { message: '个人简介不能超过 200 个字符', conflict: false }
  }
  if (status === 409) {
    return { message: '资料已在其他页面修改，请刷新后重试', conflict: true }
  }
  if (status === 401) {
    return { message: '登录状态已失效，请重新登录', conflict: false }
  }
  return { message: '保存失败，请稍后重试', conflict: false }
}
