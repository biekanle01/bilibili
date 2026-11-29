import { describe, expect, it } from 'vitest'
import {
  QUALITY_PREFERENCE_KEY,
  readQualityPreference,
  resolveInitialQualityLabel,
  saveQualityPreference,
  sortQualities,
  type QualityStorage,
  type VideoQuality,
} from './video-quality'

function memoryStorage(initial: Record<string, string> = {}): QualityStorage & { data: Record<string, string> } {
  const data = { ...initial }
  return {
    data,
    getItem: (key) => data[key] ?? null,
    setItem: (key, value) => {
      data[key] = value
    },
  }
}

const qualities: VideoQuality[] = [
  { label: '1080P', url: 'https://cdn/1080.mp4' },
  { label: '720P', url: 'https://cdn/720.mp4' },
  { label: '480P', url: 'https://cdn/480.mp4' },
]

describe('video-quality', () => {
  it('sortQualities orders by numeric rank descending', () => {
    expect(sortQualities([...qualities].reverse()).map((q) => q.label)).toEqual([
      '1080P',
      '720P',
      '480P',
    ])
  })

  it('prefers remembered quality when current video supports it', () => {
    expect(resolveInitialQualityLabel(qualities, '720P')).toBe('720P')
  })

  it('falls back to highest available when remembered quality is unsupported', () => {
    expect(resolveInitialQualityLabel(qualities, '1080P')).toBe('1080P')
    expect(
      resolveInitialQualityLabel(
        [
          { label: '720P', url: 'https://cdn/720.mp4' },
          { label: '480P', url: 'https://cdn/480.mp4' },
        ],
        '1080P',
      ),
    ).toBe('720P')
  })

  it('returns null when no quality versions are available', () => {
    expect(resolveInitialQualityLabel([], '1080P')).toBeNull()
  })

  it('reads and saves preference safely', () => {
    const storage = memoryStorage()
    expect(readQualityPreference(storage)).toBeNull()
    saveQualityPreference('480P', storage)
    expect(storage.data[QUALITY_PREFERENCE_KEY]).toBe('480P')
    expect(readQualityPreference(storage)).toBe('480P')
  })
})
