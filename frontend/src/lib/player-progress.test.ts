import { describe, expect, it } from 'vitest'
import {
  END_THRESHOLD_SECONDS,
  MIN_RESUME_SECONDS,
  clearProgress,
  createProgressSaver,
  getResumePosition,
  isNearEnd,
  progressKey,
  readProgress,
  resolveStartupPosition,
  shouldPersistProgress,
  writeProgress,
  type ProgressStorage,
} from './player-progress'

class MemoryStorage implements ProgressStorage {
  private data = new Map<string, string>()

  getItem(key: string): string | null {
    return this.data.get(key) ?? null
  }

  setItem(key: string, value: string): void {
    this.data.set(key, value)
  }

  removeItem(key: string): void {
    this.data.delete(key)
  }

  raw(key: string): string | undefined {
    return this.data.get(key)
  }
}

describe('progress storage', () => {
  it('writes and reads progress for a video', () => {
    const storage = new MemoryStorage()

    expect(writeProgress(7, 42.5, 120, storage)).toBe(true)
    const stored = readProgress(7, storage)
    expect(stored?.position).toBe(42.5)
    expect(stored?.duration).toBe(120)
  })

  it('keeps progress isolated per video id', () => {
    const storage = new MemoryStorage()
    writeProgress(1, 10, 100, storage)
    writeProgress(2, 70, 100, storage)

    expect(readProgress(1, storage)?.position).toBe(10)
    expect(readProgress(2, storage)?.position).toBe(70)
    expect(readProgress(3, storage)).toBeNull()
    expect(progressKey(1)).not.toBe(progressKey(2))
  })

  it('returns null for malformed or invalid stored data', () => {
    const storage = new MemoryStorage()
    storage.setItem(progressKey(9), 'not-json')
    expect(readProgress(9, storage)).toBeNull()

    storage.setItem(progressKey(9), JSON.stringify({ position: -1, duration: 100 }))
    expect(readProgress(9, storage)).toBeNull()

    storage.setItem(progressKey(9), JSON.stringify({ position: 10, duration: 0 }))
    expect(readProgress(9, storage)).toBeNull()

    storage.setItem(progressKey(9), JSON.stringify({ position: 'x', duration: 100 }))
    expect(readProgress(9, storage)).toBeNull()
  })

  it('does not throw when storage is unavailable', () => {
    expect(readProgress(1, null)).toBeNull()
    expect(writeProgress(1, 10, 100, null)).toBe(false)
    expect(() => clearProgress(1, null)).not.toThrow()
  })

  it('clears progress by video id', () => {
    const storage = new MemoryStorage()
    writeProgress(4, 40, 100, storage)
    clearProgress(4, storage)

    expect(readProgress(4, storage)).toBeNull()
    expect(storage.raw(progressKey(4))).toBeUndefined()
  })
})

describe('resume position', () => {
  it('requires at least the minimum position', () => {
    expect(getResumePosition(MIN_RESUME_SECONDS - 1, 100)).toBeNull()
    expect(getResumePosition(MIN_RESUME_SECONDS, 100)).toBe(MIN_RESUME_SECONDS)
  })

  it('does not resume near the end', () => {
    expect(getResumePosition(100 - END_THRESHOLD_SECONDS, 100)).toBeNull()
    expect(getResumePosition(100 - END_THRESHOLD_SECONDS - 0.1, 100)).not.toBeNull()
    expect(isNearEnd(98, 100)).toBe(true)
    expect(isNearEnd(50, 100)).toBe(false)
  })

  it('rejects invalid durations', () => {
    expect(getResumePosition(30, 0)).toBeNull()
    expect(getResumePosition(30, Number.NaN)).toBeNull()
    expect(shouldPersistProgress(30, 0)).toBe(false)
  })
})

describe('startup position', () => {
  const stored = { position: 20, duration: 100, updatedAt: 1 }

  it('does not jump on first playback without stored progress', () => {
    expect(resolveStartupPosition({ duration: 100 })).toBeNull()
    expect(resolveStartupPosition({ stored: null, duration: 100 })).toBeNull()
  })

  it('restores stored progress', () => {
    expect(resolveStartupPosition({ stored, duration: 100 })).toBe(20)
  })

  it('prefers retry position after a playback resource error', () => {
    expect(
      resolveStartupPosition({ retryPosition: 62.5, stored, duration: 100 }),
    ).toBe(62.5)
  })

  it('ignores zero retry position and falls back to stored progress', () => {
    expect(resolveStartupPosition({ retryPosition: 0, stored, duration: 100 })).toBe(20)
  })

  it('does not restore near the end or too early', () => {
    expect(
      resolveStartupPosition({
        stored: { position: 98, duration: 100, updatedAt: 1 },
        duration: 100,
      }),
    ).toBeNull()
    expect(
      resolveStartupPosition({
        stored: { position: 1, duration: 100, updatedAt: 1 },
        duration: 100,
      }),
    ).toBeNull()
  })
})

describe('throttled progress saver', () => {
  it('throttles repeated writes and flushes latest position', () => {
    const storage = new MemoryStorage()
    let now = 1_000
    const saver = createProgressSaver({
      storage,
      intervalMs: 5_000,
      now: () => now,
    })

    saver.record(1, 10, 100)
    expect(readProgress(1, storage)?.position).toBe(10)

    now += 1_000
    saver.record(1, 15, 100)
    expect(readProgress(1, storage)?.position).toBe(10)

    now += 5_000
    saver.record(1, 20, 100)
    expect(readProgress(1, storage)?.position).toBe(20)

    saver.flush(1, 25, 100)
    expect(readProgress(1, storage)?.position).toBe(25)
  })

  it('clears progress when playback reaches the end', () => {
    const storage = new MemoryStorage()
    const saver = createProgressSaver({ storage, now: () => 1 })

    saver.record(1, 30, 100)
    expect(readProgress(1, storage)).not.toBeNull()

    saver.record(1, 99, 100)
    expect(readProgress(1, storage)).toBeNull()
  })

  it('ignores positions too early to persist', () => {
    const storage = new MemoryStorage()
    const saver = createProgressSaver({ storage, now: () => 1 })

    saver.record(1, 1, 100)
    expect(readProgress(1, storage)).toBeNull()
  })

  it('clears stored progress explicitly', () => {
    const storage = new MemoryStorage()
    const saver = createProgressSaver({ storage, now: () => 1 })

    saver.flush(1, 40, 100)
    saver.clear(1)
    expect(readProgress(1, storage)).toBeNull()
  })
})
