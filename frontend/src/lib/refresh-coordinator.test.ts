import { describe, expect, it, vi } from 'vitest'
import { createRefreshCoordinator } from './refresh-coordinator'

describe('refresh-coordinator', () => {
  it('并发刷新共享同一个请求', async () => {
    let resolveRefresh: (value: string) => void = () => undefined
    const refreshFn = vi.fn(
      () =>
        new Promise<string>((resolve) => {
          resolveRefresh = resolve
        }),
    )
    const coordinator = createRefreshCoordinator(refreshFn)

    const first = coordinator.refresh()
    const second = coordinator.refresh()
    const third = coordinator.refresh()

    expect(refreshFn).toHaveBeenCalledTimes(1)
    expect(coordinator.isRefreshing()).toBe(true)

    resolveRefresh('new-token')
    await expect(Promise.all([first, second, third])).resolves.toEqual([
      'new-token',
      'new-token',
      'new-token',
    ])
    expect(coordinator.isRefreshing()).toBe(false)
  })

  it('刷新完成后可再次发起新的刷新', async () => {
    const refreshFn = vi.fn().mockResolvedValueOnce('first').mockResolvedValueOnce('second')
    const coordinator = createRefreshCoordinator(refreshFn)

    await expect(coordinator.refresh()).resolves.toBe('first')
    await expect(coordinator.refresh()).resolves.toBe('second')
    expect(refreshFn).toHaveBeenCalledTimes(2)
  })

  it('刷新失败后重置在途状态，允许后续重试', async () => {
    const refreshFn = vi.fn().mockRejectedValueOnce(new Error('expired')).mockResolvedValueOnce('ok')
    const coordinator = createRefreshCoordinator(refreshFn)

    await expect(coordinator.refresh()).rejects.toThrow('expired')
    expect(coordinator.isRefreshing()).toBe(false)
    await expect(coordinator.refresh()).resolves.toBe('ok')
  })
})
