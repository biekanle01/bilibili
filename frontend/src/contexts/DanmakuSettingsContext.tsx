import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import {
  DEFAULT_DANMAKU_SETTINGS,
  loadDanmakuSettings,
  saveDanmakuSettings,
  type DanmakuSettings,
} from '@/lib/danmaku-settings'

interface DanmakuSettingsContextValue {
  settings: DanmakuSettings
  updateSettings: (patch: Partial<DanmakuSettings>) => void
  resetSettings: () => void
}

const DanmakuSettingsContext = createContext<DanmakuSettingsContextValue | null>(null)

export function DanmakuSettingsProvider({ children }: { children: ReactNode }) {
  const [settings, setSettings] = useState<DanmakuSettings>(() => loadDanmakuSettings())

  useEffect(() => {
    saveDanmakuSettings(settings)
  }, [settings])

  const updateSettings = useCallback((patch: Partial<DanmakuSettings>) => {
    setSettings((current) => ({ ...current, ...patch }))
  }, [])

  const resetSettings = useCallback(() => {
    setSettings({ ...DEFAULT_DANMAKU_SETTINGS })
  }, [])

  const value = useMemo(
    () => ({ settings, updateSettings, resetSettings }),
    [settings, updateSettings, resetSettings],
  )

  return <DanmakuSettingsContext.Provider value={value}>{children}</DanmakuSettingsContext.Provider>
}

export function useDanmakuSettings(): DanmakuSettingsContextValue {
  const context = useContext(DanmakuSettingsContext)
  if (!context) {
    throw new Error('useDanmakuSettings must be used within DanmakuSettingsProvider')
  }
  return context
}
