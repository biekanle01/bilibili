import { describe, expect, it, vi } from 'vitest'
import {
  DEFAULT_PLAYBACK_RATE,
  adjustVolume,
  seekBy,
  seekTo,
  setPlaybackRate,
  setVolume,
  toggleFullscreen,
  toggleMute,
  togglePlayback,
  type PlaybackAdapter,
} from './player-actions'

class FakeMedia implements PlaybackAdapter {
  paused = true
  currentTime = 0
  duration = 100
  volume = 1
  muted = false
  playbackRate = 1
  playMock = vi.fn(() => {
    this.paused = false
  })
  pauseMock = vi.fn(() => {
    this.paused = true
  })

  play(): void {
    this.playMock()
  }

  pause(): void {
    this.pauseMock()
  }
}

describe('togglePlayback', () => {
  it('plays when paused and pauses when playing', async () => {
    const media = new FakeMedia()

    await expect(togglePlayback(media)).resolves.toBe(true)
    expect(media.playMock).toHaveBeenCalledTimes(1)

    await expect(togglePlayback(media)).resolves.toBe(false)
    expect(media.pauseMock).toHaveBeenCalledTimes(1)
  })
})

describe('seek', () => {
  it('clamps seek target to media duration', () => {
    const media = new FakeMedia()

    expect(seekTo(media, 30)).toBe(30)
    expect(media.currentTime).toBe(30)

    expect(seekTo(media, -5)).toBe(0)
    expect(seekTo(media, 500)).toBe(100)
  })

  it('seeks relative to current position', () => {
    const media = new FakeMedia()
    media.currentTime = 40

    expect(seekBy(media, 5)).toBe(45)
    expect(seekBy(media, -60)).toBe(0)
  })
})

describe('volume', () => {
  it('clamps volume and unmutes when raising from zero', () => {
    const media = new FakeMedia()
    media.muted = true

    expect(adjustVolume(media, 0.1)).toBeCloseTo(0.1)
    expect(media.volume).toBeCloseTo(0.1)
    expect(media.muted).toBe(false)

    expect(setVolume(media, 2)).toBe(1)
    expect(setVolume(media, -1)).toBe(0)
  })

  it('toggles mute without changing stored volume', () => {
    const media = new FakeMedia()
    media.volume = 0.6

    expect(toggleMute(media)).toBe(true)
    expect(media.muted).toBe(true)
    expect(media.volume).toBe(0.6)

    expect(toggleMute(media)).toBe(false)
  })
})

describe('playback rate', () => {
  it('applies supported rates without changing current time', () => {
    const media = new FakeMedia()
    media.currentTime = 12

    expect(setPlaybackRate(media, 2)).toBe(2)
    expect(media.playbackRate).toBe(2)
    expect(media.currentTime).toBe(12)
  })

  it('falls back to default rate for unsupported values', () => {
    const media = new FakeMedia()
    media.playbackRate = 1.5

    expect(setPlaybackRate(media, 3)).toBe(DEFAULT_PLAYBACK_RATE)
    expect(media.playbackRate).toBe(DEFAULT_PLAYBACK_RATE)
  })
})

describe('toggleFullscreen', () => {
  it('enters fullscreen when not active', async () => {
    const element = { requestFullscreen: vi.fn(async () => {}) }
    const doc = {}

    await expect(toggleFullscreen(element, doc)).resolves.toBe(true)
    expect(element.requestFullscreen).toHaveBeenCalledTimes(1)
  })

  it('exits fullscreen when active', async () => {
    const element = { requestFullscreen: vi.fn(async () => {}) }
    const exitFullscreen = vi.fn(async () => {})
    const doc = { fullscreenElement: element, exitFullscreen }

    await expect(toggleFullscreen(element, doc)).resolves.toBe(false)
    expect(exitFullscreen).toHaveBeenCalledTimes(1)
  })

  it('supports webkit fallback APIs', async () => {
    const element = { webkitRequestFullscreen: vi.fn() }
    const doc = {}

    await expect(toggleFullscreen(element, doc)).resolves.toBe(true)
    expect(element.webkitRequestFullscreen).toHaveBeenCalledTimes(1)
  })
})
