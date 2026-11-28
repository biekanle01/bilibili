import { describe, expect, it } from 'vitest'
import { createOnceGuard } from './play-count'

describe('createOnceGuard', () => {
  it('allows the first call and rejects later calls', () => {
    const guard = createOnceGuard()

    expect(guard()).toBe(true)
    expect(guard()).toBe(false)
    expect(guard()).toBe(false)
  })

  it('keeps independent state for each guard', () => {
    const first = createOnceGuard()
    const second = createOnceGuard()

    expect(first()).toBe(true)
    expect(first()).toBe(false)
    expect(second()).toBe(true)
  })
})
