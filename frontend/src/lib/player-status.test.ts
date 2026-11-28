import { describe, expect, it } from 'vitest'
import { resolveVideoStatus } from './player-status'

describe('resolveVideoStatus', () => {
  it('treats a video with a playable url as ready', () => {
    expect(resolveVideoStatus({ videoUrl: 'http://localhost:9000/videos/1.mp4' })).toBe('ready')
  })

  it('treats a missing url as processing instead of a playback failure', () => {
    expect(resolveVideoStatus({})).toBe('processing')
    expect(resolveVideoStatus({ videoUrl: null })).toBe('processing')
    expect(resolveVideoStatus({ videoUrl: '   ' })).toBe('processing')
  })

  it('honours explicit processing and failed statuses', () => {
    expect(
      resolveVideoStatus({ videoUrl: 'http://localhost:9000/videos/1.mp4', status: 'PROCESSING' }),
    ).toBe('processing')
    expect(
      resolveVideoStatus({ videoUrl: 'http://localhost:9000/videos/1.mp4', status: 'PENDING' }),
    ).toBe('processing')
    expect(
      resolveVideoStatus({ videoUrl: 'http://localhost:9000/videos/1.mp4', status: 'FAILED' }),
    ).toBe('failed')
  })

  it('maps F-11 COMPLETED status to ready when a url exists', () => {
    expect(
      resolveVideoStatus({
        videoUrl: 'http://localhost:9000/videos/processed/1/a.mp4',
        status: 'COMPLETED',
      }),
    ).toBe('ready')
    expect(resolveVideoStatus({ status: 'COMPLETED' })).toBe('processing')
  })

  it('requires a url even when server reports ready', () => {
    expect(resolveVideoStatus({ status: 'READY' })).toBe('processing')
    expect(resolveVideoStatus({ status: 'ready', videoUrl: 'http://localhost:9000/videos/1.mp4' })).toBe(
      'ready',
    )
  })

  it('falls back to url based detection for unknown statuses', () => {
    expect(resolveVideoStatus({ status: 'UNKNOWN', videoUrl: 'http://example.com/v.mp4' })).toBe('ready')
    expect(resolveVideoStatus({ status: 'UNKNOWN' })).toBe('processing')
  })
})
