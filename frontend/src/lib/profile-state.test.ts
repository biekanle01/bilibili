import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  CHECK_DEBOUNCE_MS,
  SAVE_DEBOUNCE_MS,
  createDebouncer,
  isLatestRequest,
  mapNicknameSaveError,
  nextRequestId,
  nicknameAvailabilityMessage,
  nicknameStatusReducer,
  shouldSaveNickname,
  type NicknameStatus,
} from './profile-state'

describe('nicknameStatusReducer', () => {
  it('IDLE → CHECKING → SAVING → SAVED', () => {
    let status: NicknameStatus = 'IDLE'
    status = nicknameStatusReducer(status, { type: 'CHECK_START' })
    expect(status).toBe('CHECKING')
    status = nicknameStatusReducer(status, { type: 'CHECK_AVAILABLE' })
    expect(status).toBe('IDLE')
    status = nicknameStatusReducer(status, { type: 'SAVE_START' })
    expect(status).toBe('SAVING')
    status = nicknameStatusReducer(status, { type: 'SAVE_SUCCESS' })
    expect(status).toBe('SAVED')
  })

  it('检测失败与保存失败进入 ERROR，可回到 IDLE', () => {
    expect(nicknameStatusReducer('CHECKING', { type: 'CHECK_UNAVAILABLE' })).toBe('ERROR')
    expect(nicknameStatusReducer('SAVING', { type: 'SAVE_FAILED' })).toBe('ERROR')
    expect(nicknameStatusReducer('ERROR', { type: 'RESET' })).toBe('IDLE')
  })

  it('保存中的可用结果不会把状态回退', () => {
    expect(nicknameStatusReducer('SAVING', { type: 'CHECK_AVAILABLE' })).toBe('SAVING')
  })
})

describe('shouldSaveNickname', () => {
  it('规范化后相同不发请求', () => {
    expect(shouldSaveNickname('Alice', ' alice ')).toBe(false)
    expect(shouldSaveNickname('Ａlice', 'alice')).toBe(false)
    expect(shouldSaveNickname('爱 丽丝', '爱  丽丝')).toBe(false)
  })

  it('值变化时需要保存', () => {
    expect(shouldSaveNickname('Alice', 'Bob')).toBe(true)
  })
})

describe('createDebouncer', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('在 400 / 800 ms 后分别执行检测与保存', () => {
    vi.useFakeTimers()
    expect(CHECK_DEBOUNCE_MS).toBe(400)
    expect(SAVE_DEBOUNCE_MS).toBe(800)

    const checkFn = vi.fn()
    const saveFn = vi.fn()
    const check = createDebouncer(CHECK_DEBOUNCE_MS)
    const save = createDebouncer(SAVE_DEBOUNCE_MS)

    check.schedule(checkFn)
    save.schedule(saveFn)
    vi.advanceTimersByTime(399)
    expect(checkFn).not.toHaveBeenCalled()
    expect(saveFn).not.toHaveBeenCalled()
    vi.advanceTimersByTime(1)
    expect(checkFn).toHaveBeenCalledTimes(1)
    vi.advanceTimersByTime(399)
    expect(saveFn).not.toHaveBeenCalled()
    vi.advanceTimersByTime(1)
    expect(saveFn).toHaveBeenCalledTimes(1)
  })

  it('重复调度只执行最后一次', () => {
    vi.useFakeTimers()
    const debouncer = createDebouncer(400)
    const first = vi.fn()
    const second = vi.fn()
    debouncer.schedule(first)
    vi.advanceTimersByTime(200)
    debouncer.schedule(second)
    expect(debouncer.isPending()).toBe(true)
    vi.advanceTimersByTime(400)
    expect(first).not.toHaveBeenCalled()
    expect(second).toHaveBeenCalledTimes(1)
    expect(debouncer.isPending()).toBe(false)
  })

  it('卸载时取消后不再执行', () => {
    vi.useFakeTimers()
    const debouncer = createDebouncer(800)
    const fn = vi.fn()
    debouncer.schedule(fn)
    debouncer.cancel()
    expect(debouncer.isPending()).toBe(false)
    vi.advanceTimersByTime(1000)
    expect(fn).not.toHaveBeenCalled()
  })
})

describe('请求序号防竞态', () => {
  it('只接受最新序号的响应', () => {
    const first = nextRequestId(0)
    const second = nextRequestId(first)
    expect(isLatestRequest(first, second)).toBe(false)
    expect(isLatestRequest(second, second)).toBe(true)
  })
})

describe('错误码到文案映射', () => {
  it('可用性检测原因', () => {
    expect(nicknameAvailabilityMessage('TAKEN')).toBe('昵称已被占用')
    expect(nicknameAvailabilityMessage('SENSITIVE')).toBe('昵称包含敏感词')
    expect(nicknameAvailabilityMessage('INVALID_FORMAT')).toBe('昵称格式不正确')
  })

  it('保存昵称失败', () => {
    expect(mapNicknameSaveError({ code: 40_902, status: 409 })).toEqual({
      message: '昵称已被占用',
      conflict: false,
    })
    expect(mapNicknameSaveError({ code: 40_002, status: 400 })).toEqual({
      message: '昵称包含敏感词',
      conflict: false,
    })
    expect(mapNicknameSaveError({ code: 40_903, status: 409 })).toEqual({
      message: '资料已在其他页面修改，已刷新',
      conflict: true,
    })
    expect(mapNicknameSaveError(new Error('boom')).message).toBe('保存失败，请稍后重试')
  })
})
