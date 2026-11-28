import { normalizeNickname } from './profile-validation'

export const CHECK_DEBOUNCE_MS = 400
export const SAVE_DEBOUNCE_MS = 800

export type NicknameStatus = 'IDLE' | 'CHECKING' | 'SAVING' | 'SAVED' | 'ERROR'

export type NicknameEvent =
  | { type: 'RESET' }
  | { type: 'CHECK_START' }
  | { type: 'CHECK_AVAILABLE' }
  | { type: 'CHECK_UNAVAILABLE' }
  | { type: 'SAVE_START' }
  | { type: 'SAVE_SUCCESS' }
  | { type: 'SAVE_FAILED' }

/**
 * 昵称编辑状态机：IDLE → CHECKING → SAVING → SAVED / ERROR。
 * 保存进行中的检测结果不会把状态回退成 IDLE。
 */
export function nicknameStatusReducer(
  status: NicknameStatus,
  event: NicknameEvent,
): NicknameStatus {
  switch (event.type) {
    case 'RESET':
      return 'IDLE'
    case 'CHECK_START':
      return 'CHECKING'
    case 'CHECK_AVAILABLE':
      return status === 'SAVING' ? status : 'IDLE'
    case 'CHECK_UNAVAILABLE':
      return 'ERROR'
    case 'SAVE_START':
      return 'SAVING'
    case 'SAVE_SUCCESS':
      return 'SAVED'
    case 'SAVE_FAILED':
      return 'ERROR'
    default:
      return status
  }
}

/** 规范化后相同则不发起保存。 */
export function shouldSaveNickname(draft: string, saved: string): boolean {
  return normalizeNickname(draft) !== normalizeNickname(saved)
}

export interface Debouncer {
  schedule: (fn: () => void) => void
  cancel: () => void
  isPending: () => boolean
}

/**
 * 可测试的防抖器：新任务覆盖旧任务，取消后不再执行。
 * 组件卸载时必须调用 cancel。
 */
export function createDebouncer(delayMs: number): Debouncer {
  let timer: ReturnType<typeof setTimeout> | null = null

  return {
    schedule(fn: () => void) {
      if (timer !== null) {
        clearTimeout(timer)
      }
      timer = setTimeout(() => {
        timer = null
        fn()
      }, delayMs)
    },
    cancel() {
      if (timer !== null) {
        clearTimeout(timer)
        timer = null
      }
    },
    isPending() {
      return timer !== null
    },
  }
}

/** 单调递增的请求序号，用于丢弃过期响应。 */
export function nextRequestId(current: number): number {
  return current + 1
}

export function isLatestRequest(requestId: number, latestId: number): boolean {
  return requestId === latestId
}

/** 昵称可用性检测结果到前端固定文案。 */
export function nicknameAvailabilityMessage(reason: string | null): string {
  if (reason === 'TAKEN') {
    return '昵称已被占用'
  }
  if (reason === 'SENSITIVE') {
    return '昵称包含敏感词'
  }
  if (reason === 'INVALID_FORMAT') {
    return '昵称格式不正确'
  }
  return '昵称不可用'
}

export interface NicknameSaveFailure {
  message: string
  conflict: boolean
}

/** 保存昵称失败时的固定文案；版本冲突需要重新拉取资料。 */
export function mapNicknameSaveError(error: unknown): NicknameSaveFailure {
  const like =
    typeof error === 'object' && error !== null
      ? (error as { code?: number; status?: number })
      : {}
  const status = typeof like.status === 'number' ? like.status : undefined

  if (like.code === 40_903) {
    return { message: '资料已在其他页面修改，已刷新', conflict: true }
  }
  if (like.code === 40_902) {
    return { message: '昵称已被占用', conflict: false }
  }
  if (like.code === 40_002) {
    return { message: '昵称包含敏感词', conflict: false }
  }
  if (like.code === 40_001) {
    return { message: '昵称格式不正确', conflict: false }
  }
  if (like.code === 40_101) {
    return { message: '登录状态已失效，请重新登录', conflict: false }
  }
  if (status === 409) {
    return { message: '资料已在其他页面修改，已刷新', conflict: true }
  }
  if (status === 401) {
    return { message: '登录状态已失效，请重新登录', conflict: false }
  }
  return { message: '保存失败，请稍后重试', conflict: false }
}
