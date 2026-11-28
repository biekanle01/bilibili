import { describe, expect, it } from 'vitest'
import { formatDateTime, formatDuration, formatPlayCount } from './format'

describe('formatPlayCount', () => {
  it('keeps raw value below 10000', () => {
    expect(formatPlayCount(9999)).toBe('9999')
  })

  it('formats ten-thousands with one decimal truncated', () => {
    expect(formatPlayCount(10000)).toBe('1.0万')
    expect(formatPlayCount(12345)).toBe('1.2万')
    expect(formatPlayCount(99999)).toBe('9.9万')
  })

  it('handles invalid values', () => {
    expect(formatPlayCount(-1)).toBe('0')
    expect(formatPlayCount(Number.NaN)).toBe('0')
  })
})

describe('formatDuration', () => {
  it('formats below one hour as mm:ss', () => {
    expect(formatDuration(183)).toBe('03:03')
    expect(formatDuration(9)).toBe('00:09')
  })

  it('formats one hour and above as HH:mm:ss', () => {
    expect(formatDuration(3661)).toBe('01:01:01')
  })

  it('clamps invalid values to zero', () => {
    expect(formatDuration(-5)).toBe('00:00')
  })
})

describe('formatDateTime', () => {
  it('formats ISO datetime', () => {
    expect(formatDateTime('2026-11-20T21:30:00')).toBe('2026-11-20 21:30')
  })

  it('returns empty for invalid input', () => {
    expect(formatDateTime('invalid')).toBe('')
  })
})
