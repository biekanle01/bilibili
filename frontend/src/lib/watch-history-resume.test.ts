import { describe, expect, it } from 'vitest'
import {
  ANONYMOUS_RESUME,
  resolveResumePlan,
  resolveServerProgressPosition,
} from './watch-history-resume'

describe('watch history resume plan', () => {
  it('uses local progress for anonymous users', () => {
    expect(
      resolveResumePlan({ isLoggedIn: false, status: 'anonymous', history: null }),
    ).toEqual(ANONYMOUS_RESUME)
  })

  it('waits for the server response for logged-in users', () => {
    const plan = resolveResumePlan({ isLoggedIn: true, status: 'loading', history: null })

    expect(plan.ready).toBe(false)
    expect(plan.fallbackToLocal).toBe(false)
  })

  it('falls back to local progress when the server request fails', () => {
    const plan = resolveResumePlan({ isLoggedIn: true, status: 'error', history: null })

    expect(plan).toEqual({
      ready: true,
      progressSeconds: null,
      durationSeconds: null,
      fallbackToLocal: true,
    })
  })

  it('starts from the beginning when the server has no history', () => {
    const plan = resolveResumePlan({ isLoggedIn: true, status: 'success', history: null })

    expect(plan).toEqual({
      ready: true,
      progressSeconds: null,
      durationSeconds: null,
      fallbackToLocal: false,
    })
  })

  it('prefers server progress for logged-in users', () => {
    const plan = resolveResumePlan({
      isLoggedIn: true,
      status: 'success',
      history: { progressSeconds: 42, durationSeconds: 120 },
    })

    expect(plan).toEqual({
      ready: true,
      progressSeconds: 42,
      durationSeconds: 120,
      fallbackToLocal: false,
    })
  })
})

describe('server progress position', () => {
  it('restores a valid position', () => {
    expect(resolveServerProgressPosition(42, 120)).toBe(42)
  })

  it('uses history duration when video metadata is missing', () => {
    expect(resolveServerProgressPosition(42, 0, 120)).toBe(42)
  })

  it('does not restore too early or near the end', () => {
    expect(resolveServerProgressPosition(2, 120)).toBeNull()
    expect(resolveServerProgressPosition(118, 120)).toBeNull()
  })

  it('clamps progress beyond the current duration and restarts from the beginning', () => {
    expect(resolveServerProgressPosition(300, 120)).toBeNull()
  })

  it('rejects invalid values', () => {
    expect(resolveServerProgressPosition(null, 120)).toBeNull()
    expect(resolveServerProgressPosition(-1, 120)).toBeNull()
    expect(resolveServerProgressPosition(10, 0)).toBeNull()
  })
})
