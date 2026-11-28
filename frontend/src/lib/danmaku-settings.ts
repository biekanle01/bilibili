/**
 * 弹幕显示偏好：浏览器本地持久化，损坏数据回退默认值。
 */

export type DanmakuFontSize = 'SMALL' | 'MEDIUM' | 'LARGE'
export type DanmakuArea = 0.25 | 0.5 | 0.75 | 1

export interface DanmakuSettings {
  enabled: boolean
  opacity: number
  area: DanmakuArea
  fontSize: DanmakuFontSize
  showScroll: boolean
  showTop: boolean
  showBottom: boolean
  simplifiedMode: boolean
}

export interface DanmakuSettingsStorage {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
}

export const DANMAKU_SETTINGS_KEY = 'bilibili:danmaku-settings:v1'
export const DANMAKU_WINDOW_MS = 30_000
export const DANMAKU_QUERY_LIMIT = 500

export const DANMAKU_FONT_PX: Record<DanmakuFontSize, number> = {
  SMALL: 18,
  MEDIUM: 25,
  LARGE: 36,
}

export const DANMAKU_FONT_OPTIONS: Array<{ value: DanmakuFontSize; label: string }> = [
  { value: 'SMALL', label: '小' },
  { value: 'MEDIUM', label: '中' },
  { value: 'LARGE', label: '大' },
]

export const DANMAKU_AREA_OPTIONS: Array<{ value: DanmakuArea; label: string }> = [
  { value: 0.25, label: '25%' },
  { value: 0.5, label: '50%' },
  { value: 0.75, label: '75%' },
  { value: 1, label: '100%' },
]

export const DEFAULT_DANMAKU_SETTINGS: DanmakuSettings = {
  enabled: true,
  opacity: 0.8,
  area: 0.75,
  fontSize: 'MEDIUM',
  showScroll: true,
  showTop: true,
  showBottom: true,
  simplifiedMode: false,
}

const ALLOWED_AREAS: DanmakuArea[] = [0.25, 0.5, 0.75, 1]
const ALLOWED_FONT_SIZES: DanmakuFontSize[] = ['SMALL', 'MEDIUM', 'LARGE']

function storageOrDefault(storage?: DanmakuSettingsStorage | null): DanmakuSettingsStorage | null {
  if (storage !== undefined) {
    return storage
  }
  if (typeof window === 'undefined') {
    return null
  }
  try {
    return window.localStorage
  } catch {
    return null
  }
}

const asBoolean = (value: unknown, fallback: boolean): boolean =>
  typeof value === 'boolean' ? value : fallback

/**
 * 校验并补齐设置对象；非法字段逐项回退，不抛异常。
 */
export function normalizeDanmakuSettings(input: unknown): DanmakuSettings {
  if (typeof input !== 'object' || input === null) {
    return { ...DEFAULT_DANMAKU_SETTINGS }
  }
  const record = input as Record<string, unknown>
  const opacity = record.opacity
  const area = record.area
  const fontSize = record.fontSize

  return {
    enabled: asBoolean(record.enabled, DEFAULT_DANMAKU_SETTINGS.enabled),
    opacity:
      typeof opacity === 'number' && Number.isFinite(opacity)
        ? Math.min(1, Math.max(0.2, opacity))
        : DEFAULT_DANMAKU_SETTINGS.opacity,
    area: ALLOWED_AREAS.includes(area as DanmakuArea)
      ? (area as DanmakuArea)
      : DEFAULT_DANMAKU_SETTINGS.area,
    fontSize: ALLOWED_FONT_SIZES.includes(fontSize as DanmakuFontSize)
      ? (fontSize as DanmakuFontSize)
      : DEFAULT_DANMAKU_SETTINGS.fontSize,
    showScroll: asBoolean(record.showScroll, DEFAULT_DANMAKU_SETTINGS.showScroll),
    showTop: asBoolean(record.showTop, DEFAULT_DANMAKU_SETTINGS.showTop),
    showBottom: asBoolean(record.showBottom, DEFAULT_DANMAKU_SETTINGS.showBottom),
    simplifiedMode: asBoolean(record.simplifiedMode, DEFAULT_DANMAKU_SETTINGS.simplifiedMode),
  }
}

export function loadDanmakuSettings(
  storage?: DanmakuSettingsStorage | null,
): DanmakuSettings {
  const target = storageOrDefault(storage)
  if (!target) {
    return { ...DEFAULT_DANMAKU_SETTINGS }
  }
  try {
    const raw = target.getItem(DANMAKU_SETTINGS_KEY)
    if (!raw) {
      return { ...DEFAULT_DANMAKU_SETTINGS }
    }
    return normalizeDanmakuSettings(JSON.parse(raw))
  } catch {
    return { ...DEFAULT_DANMAKU_SETTINGS }
  }
}

export function saveDanmakuSettings(
  settings: DanmakuSettings,
  storage?: DanmakuSettingsStorage | null,
): boolean {
  const target = storageOrDefault(storage)
  if (!target) {
    return false
  }
  try {
    target.setItem(DANMAKU_SETTINGS_KEY, JSON.stringify(normalizeDanmakuSettings(settings)))
    return true
  } catch {
    return false
  }
}
