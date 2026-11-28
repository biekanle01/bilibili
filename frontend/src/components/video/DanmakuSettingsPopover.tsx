import { useState } from 'react'
import { RotateCcw, Settings2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import {
  Popover,
  PopoverContent,
  PopoverHeader,
  PopoverTitle,
  PopoverTrigger,
} from '@/components/ui/popover'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { Slider } from '@/components/ui/slider'
import { Switch } from '@/components/ui/switch'
import { useDanmakuSettings } from '@/contexts/DanmakuSettingsContext'
import {
  DANMAKU_AREA_OPTIONS,
  DANMAKU_FONT_OPTIONS,
  type DanmakuArea,
  type DanmakuFontSize,
} from '@/lib/danmaku-settings'

export default function DanmakuSettingsPopover() {
  const { settings, updateSettings, resetSettings } = useDanmakuSettings()
  const [portalContainer, setPortalContainer] = useState<HTMLElement | null>(null)

  return (
    <Popover
      onOpenChange={(open) => {
        setPortalContainer(open ? (document.fullscreenElement as HTMLElement | null) : null)
      }}
    >
      <PopoverTrigger asChild>
        <Button
          type="button"
          variant="ghost"
          size="icon-sm"
          aria-label="弹幕设置"
          className="text-white hover:bg-white/15 hover:text-white"
        >
          <Settings2 />
        </Button>
      </PopoverTrigger>
      <PopoverContent
        side="top"
        align="end"
        container={portalContainer}
        className="w-72 max-w-[calc(100vw-1rem)] gap-3 p-3"
      >
        <PopoverHeader>
          <PopoverTitle>弹幕设置</PopoverTitle>
        </PopoverHeader>

        <div className="flex items-center justify-between gap-3">
          <label htmlFor="danmaku-enabled" className="text-sm">
            显示弹幕
          </label>
          <Switch
            id="danmaku-enabled"
            checked={settings.enabled}
            onCheckedChange={(checked) => updateSettings({ enabled: checked })}
          />
        </div>

        <div className="flex flex-col gap-2">
          <div className="flex items-center justify-between text-sm">
            <span>透明度</span>
            <span className="text-xs text-muted-foreground">
              {Math.round(settings.opacity * 100)}%
            </span>
          </div>
          <Slider
            min={20}
            max={100}
            step={5}
            value={[Math.round(settings.opacity * 100)]}
            aria-label="弹幕透明度"
            onValueChange={(value) => updateSettings({ opacity: (value[0] ?? 80) / 100 })}
          />
        </div>

        <div className="flex items-center justify-between gap-3">
          <span className="text-sm">字体大小</span>
          <Select
            value={settings.fontSize}
            onValueChange={(value) => updateSettings({ fontSize: value as DanmakuFontSize })}
          >
            <SelectTrigger size="sm" className="w-24" aria-label="弹幕字体大小">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectGroup>
                {DANMAKU_FONT_OPTIONS.map((option) => (
                  <SelectItem key={option.value} value={option.value}>
                    {option.label}
                  </SelectItem>
                ))}
              </SelectGroup>
            </SelectContent>
          </Select>
        </div>

        <div className="flex items-center justify-between gap-3">
          <span className="text-sm">显示区域</span>
          <Select
            value={String(settings.area)}
            onValueChange={(value) => updateSettings({ area: Number(value) as DanmakuArea })}
          >
            <SelectTrigger size="sm" className="w-24" aria-label="弹幕显示区域">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectGroup>
                {DANMAKU_AREA_OPTIONS.map((option) => (
                  <SelectItem key={option.value} value={String(option.value)}>
                    {option.label}
                  </SelectItem>
                ))}
              </SelectGroup>
            </SelectContent>
          </Select>
        </div>

        <div className="flex flex-col gap-2 border-t border-border pt-2">
          <div className="flex items-center justify-between gap-3">
            <span className="text-sm">滚动弹幕</span>
            <Switch
              checked={settings.showScroll}
              onCheckedChange={(checked) => updateSettings({ showScroll: checked })}
              aria-label="显示滚动弹幕"
            />
          </div>
          <div className="flex items-center justify-between gap-3">
            <span className="text-sm">顶部弹幕</span>
            <Switch
              checked={settings.showTop}
              disabled={settings.simplifiedMode}
              onCheckedChange={(checked) => updateSettings({ showTop: checked })}
              aria-label="显示顶部弹幕"
            />
          </div>
          <div className="flex items-center justify-between gap-3">
            <span className="text-sm">底部弹幕</span>
            <Switch
              checked={settings.showBottom}
              disabled={settings.simplifiedMode}
              onCheckedChange={(checked) => updateSettings({ showBottom: checked })}
              aria-label="显示底部弹幕"
            />
          </div>
          <div className="flex items-center justify-between gap-3">
            <span className="text-sm">简洁模式</span>
            <Switch
              checked={settings.simplifiedMode}
              onCheckedChange={(checked) => updateSettings({ simplifiedMode: checked })}
              aria-label="简洁模式"
            />
          </div>
        </div>

        <Button type="button" variant="outline" size="sm" onClick={resetSettings}>
          <RotateCcw data-icon="inline-start" /> 恢复默认
        </Button>
      </PopoverContent>
    </Popover>
  )
}
