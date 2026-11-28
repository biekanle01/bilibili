import { describe, expect, it } from 'vitest'
import {
  DANMAKU_SETTINGS_KEY,
  DEFAULT_DANMAKU_SETTINGS,
  loadDanmakuSettings,
  normalizeDanmakuSettings,
  saveDanmakuSettings,
  type DanmakuSettingsStorage,
} from './danmaku-settings'

class MemoryStorage implements DanmakuSettingsStorage {
  data = new Map<string, string>()

  getItem(key: string): string | null {
    return this.data.get(key) ?? null
  }

  setItem(key: string, value: string): void {
    this.data.set(key, value)
  }
}

describe('danmaku settings', () => {
  it('returns defaults when storage is empty', () => {
    expect(loadDanmakuSettings(new MemoryStorage())).toEqual(DEFAULT_DANMAKU_SETTINGS)
  })

  it('saves and reloads settings', () => {
    const storage = new MemoryStorage()
    const settings = {
      ...DEFAULT_DANMAKU_SETTINGS,
      enabled: false,
      opacity: 0.5,
      area: 0.5 as const,
      fontSize: 'LARGE' as const,
      simplifiedMode: true,
    }

    expect(saveDanmakuSettings(settings, storage)).toBe(true)
    expect(storage.data.has(DANMAKU_SETTINGS_KEY)).toBe(true)
    expect(loadDanmakuSettings(storage)).toEqual(settings)
  })

  it('recovers from corrupt json and invalid fields', () => {
    const storage = new MemoryStorage()
    storage.setItem(DANMAKU_SETTINGS_KEY, 'not-json')
    expect(loadDanmakuSettings(storage)).toEqual(DEFAULT_DANMAKU_SETTINGS)

    const normalized = normalizeDanmakuSettings({
      enabled: 'yes',
      opacity: 5,
      area: 0.33,
      fontSize: 'HUGE',
      showTop: false,
    })
    expect(normalized.enabled).toBe(DEFAULT_DANMAKU_SETTINGS.enabled)
    expect(normalized.opacity).toBe(1)
    expect(normalized.area).toBe(DEFAULT_DANMAKU_SETTINGS.area)
    expect(normalized.fontSize).toBe(DEFAULT_DANMAKU_SETTINGS.fontSize)
    expect(normalized.showTop).toBe(false)
  })

  it('clamps opacity to the supported range', () => {
    expect(normalizeDanmakuSettings({ opacity: -1 }).opacity).toBe(0.2)
    expect(normalizeDanmakuSettings({ opacity: 0.6 }).opacity).toBe(0.6)
  })
})
