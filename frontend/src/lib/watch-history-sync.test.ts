import { describe, expect, it, vi } from 'vitest'
import {
  WATCH_HISTORY_SYNC_INTERVAL_MS,
  createWatchHistorySync,
  type WatchHistoryProgressPayload,
} from './watch-history-sync'

interface Deferred {
  payload: WatchHistoryProgressPayload
  resolve: () => void
}

function createDeferredSender() {
  const calls: Deferred[] = []
  const send = vi.fn(
    (payload: WatchHistoryProgressPayload) =>
      new Promise<unknown>((resolve) => {
        calls.push({ payload, resolve: () => resolve(undefined) })
      }),
  )
  return { send, calls }
}

describe('watch history sync', () => {
  it('throttles timeupdate ticks and flushes on pause', async () => {
    let now = 1_000
    const send = vi.fn().mockResolvedValue(undefined)
    const sync = createWatchHistorySync({ send, now: () => now })

    sync.report(10, 100, 'tick')
    await sync.flush()
    expect(send).toHaveBeenCalledTimes(1)
    expect(send).toHaveBeenLastCalledWith({ progressSeconds: 10, durationSeconds: 100 })

    now += 1_000
    sync.report(15, 100, 'tick')
    await sync.flush()
    expect(send).toHaveBeenCalledTimes(1)

    now += WATCH_HISTORY_SYNC_INTERVAL_MS
    sync.report(20, 100, 'tick')
    await sync.flush()
    expect(send).toHaveBeenCalledTimes(2)
    expect(send).toHaveBeenLastCalledWith({ progressSeconds: 20, durationSeconds: 100 })

    sync.report(25, 100, 'pause')
    await sync.flush()
    expect(send).toHaveBeenCalledTimes(3)
    expect(send).toHaveBeenLastCalledWith({ progressSeconds: 25, durationSeconds: 100 })
  })

  it('never sends the initial zero position', async () => {
    const send = vi.fn().mockResolvedValue(undefined)
    const sync = createWatchHistorySync({ send, now: () => 1 })

    sync.report(0, 100, 'tick')
    sync.report(0.4, 100, 'pause')
    sync.report(10, 0, 'pause')
    sync.report(Number.NaN, 100, 'tick')

    expect(send).not.toHaveBeenCalled()
  })

  it('keeps at most one request in flight and sends the latest pending progress', async () => {
    const { send, calls } = createDeferredSender()
    const sync = createWatchHistorySync({ send, now: () => 1 })

    sync.report(10, 100, 'pause')
    sync.report(20, 100, 'seek')
    sync.report(30, 100, 'seek')

    expect(calls).toHaveLength(1)
    expect(calls[0].payload.progressSeconds).toBe(10)

    calls[0].resolve()
    await Promise.resolve()
    await Promise.resolve()

    expect(calls).toHaveLength(2)
    expect(calls[1].payload.progressSeconds).toBe(30)

    calls[1].resolve()
    await sync.flush()
  })

  it('swallows network failures and retries on later events', async () => {
    const send = vi
      .fn()
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce(undefined)
    const sync = createWatchHistorySync({ send, now: () => 1 })

    expect(() => sync.report(10, 100, 'pause')).not.toThrow()
    await sync.flush()

    sync.report(30, 100, 'pause')
    await sync.flush()

    expect(send).toHaveBeenCalledTimes(2)
    expect(send).toHaveBeenLastCalledWith({ progressSeconds: 30, durationSeconds: 100 })
  })

  it('flushes latest progress before disposal', async () => {
    const send = vi.fn().mockResolvedValue(undefined)
    const sync = createWatchHistorySync({ send, now: () => 1 })

    sync.report(42, 100, 'leave')
    await sync.flush()
    sync.dispose()
    sync.report(50, 100, 'tick')

    expect(send).toHaveBeenCalledTimes(1)
    expect(send).toHaveBeenCalledWith({ progressSeconds: 42, durationSeconds: 100 })
  })

  it('ignores tick events that repeat the last sent position', async () => {
    let now = 1_000
    const send = vi.fn().mockResolvedValue(undefined)
    const sync = createWatchHistorySync({ send, now: () => now })

    sync.report(20, 100, 'tick')
    now += WATCH_HISTORY_SYNC_INTERVAL_MS
    sync.report(20, 100, 'tick')

    expect(send).toHaveBeenCalledTimes(1)
  })
})
