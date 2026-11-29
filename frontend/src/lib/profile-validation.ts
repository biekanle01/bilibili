export const NICKNAME_MIN_LENGTH = 2
export const NICKNAME_MAX_LENGTH = 16
/**
 * NFKC 规范化可能把兼容字符展开为多个码点，唯一性字段上限与后端保持一致。
 */
export const NICKNAME_NORMALIZED_MAX_LENGTH = 64

/** 与后端一致：禁止换行、制表符等控制字符。 */
// eslint-disable-next-line no-control-regex
const CONTROL_CHARACTER_PATTERN = /[\u0000-\u001F\u007F]/

export function countCodePoints(value: string): number {
  return Array.from(value).length
}

/** 按 Unicode 码点截断，避免截断代理对（emoji 等）。 */
export function truncateCodePoints(value: string, max = NICKNAME_MAX_LENGTH): string {
  const codePoints = Array.from(value)
  if (codePoints.length <= max) {
    return value
  }
  return codePoints.slice(0, max).join('')
}

/**
 * 唯一化昵称：trim → NFKC → 小写 → 连续空白折叠为单个空格。
 * 仅用于比较 / 唯一性判断，展示与保存仍使用 trim 后的原值。
 */
export function normalizeNickname(value: string): string {
  return value.trim().normalize('NFKC').toLowerCase().replace(/\s+/g, ' ')
}

export interface NicknameValidationResult {
  valid: boolean
  error: string | null
  trimmed: string
  length: number
}

/** 前端即时校验，规则与后端 2–16 码点保持一致。 */
export function validateNicknameInput(value: string): NicknameValidationResult {
  const trimmed = value.trim()
  const length = countCodePoints(trimmed)
  let error: string | null = null

  if (trimmed.length === 0) {
    error = '昵称不能为空'
  } else if (CONTROL_CHARACTER_PATTERN.test(value)) {
    error = '昵称不能包含换行、制表符等控制字符'
  } else if (length < NICKNAME_MIN_LENGTH || length > NICKNAME_MAX_LENGTH) {
    error = `昵称长度需为 ${NICKNAME_MIN_LENGTH}–${NICKNAME_MAX_LENGTH} 个字符`
  } else if (
    countCodePoints(normalizeNickname(trimmed)) > NICKNAME_NORMALIZED_MAX_LENGTH
  ) {
    error = '昵称包含过多可展开字符，请更换昵称'
  }

  return { valid: error === null, error, trimmed, length }
}

export function validateNickname(value: string): string | null {
  return validateNicknameInput(value).error
}
