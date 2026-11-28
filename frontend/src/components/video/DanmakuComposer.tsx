import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { LoaderCircle, Send } from 'lucide-react'
import type { CreateDanmakuRequest, DanmakuVO } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { useAuth } from '@/contexts/AuthContext'
import { useDanmakuSettings } from '@/contexts/DanmakuSettingsContext'
import { ApiError } from '@/lib/axios'
import { DANMAKU_COLORS, DANMAKU_TYPES, type DanmakuType } from '@/lib/danmaku-types'
import { formatDuration } from '@/lib/format'
import { cn } from '@/lib/utils'

interface DanmakuComposerProps {
  video: HTMLVideoElement | null
  currentTimeSec: number
  isSending: boolean
  sendDanmaku: (payload: CreateDanmakuRequest) => Promise<DanmakuVO>
}

const MAX_LENGTH = 100

export default function DanmakuComposer({
  video,
  currentTimeSec,
  isSending,
  sendDanmaku,
}: DanmakuComposerProps) {
  const { status } = useAuth()
  const { settings } = useDanmakuSettings()
  const navigate = useNavigate()
  const location = useLocation()
  const [content, setContent] = useState('')
  const [type, setType] = useState<DanmakuType>('SCROLL')
  const [color, setColor] = useState<string>(DANMAKU_COLORS[0].value)
  const [error, setError] = useState<string | null>(null)

  const length = Array.from(content).length
  const loginPath = `/login?redirect=${encodeURIComponent(location.pathname + location.search)}`

  const handleSend = async () => {
    const value = content.trim()
    if (!value) {
      setError('弹幕内容不能为空')
      return
    }
    if (Array.from(value).length > MAX_LENGTH) {
      setError('弹幕内容不能超过 100 个字符')
      return
    }
    if (status === 'ANONYMOUS') {
      navigate(loginPath)
      return
    }
    if (status !== 'AUTHENTICATED' || !video || isSending) {
      return
    }

    setError(null)
    try {
      await sendDanmaku({
        content: value,
        timeOffsetMs: Math.max(0, Math.round(video.currentTime * 1000)),
        type,
        color,
        fontSize: settings.fontSize,
      })
      setContent('')
    } catch (requestError) {
      if (requestError instanceof ApiError) {
        if (requestError.code === 40101) {
          navigate(loginPath)
          return
        }
        if (requestError.code === 42901) {
          setError('发送过于频繁，请稍后再试')
          return
        }
        setError(requestError.message)
        return
      }
      setError('发送失败，请检查网络后重试')
    }
  }

  return (
    <div className="flex flex-col gap-2 border border-border bg-card p-2.5">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
        <span className="shrink-0 rounded bg-muted px-2 py-1 text-xs tabular-nums text-muted-foreground">
          {formatDuration(currentTimeSec)}
        </span>
        <Input
          value={content}
          maxLength={MAX_LENGTH}
          placeholder="发一条友善的弹幕"
          aria-label="弹幕内容"
          className="min-w-0 flex-1"
          onChange={(event) => setContent(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === 'Enter' && !event.nativeEvent.isComposing) {
              event.preventDefault()
              void handleSend()
            }
          }}
        />
        <div className="flex items-center gap-2">
          <Select value={type} onValueChange={(value) => setType(value as DanmakuType)}>
            <SelectTrigger size="sm" className="w-20" aria-label="弹幕类型">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectGroup>
                {DANMAKU_TYPES.map((option) => (
                  <SelectItem key={option.value} value={option.value}>
                    {option.label}
                  </SelectItem>
                ))}
              </SelectGroup>
            </SelectContent>
          </Select>
          <Button
            type="button"
            size="sm"
            disabled={isSending || !video || !content.trim()}
            onClick={() => void handleSend()}
          >
            {isSending ? (
              <LoaderCircle data-icon="inline-start" className="animate-spin" />
            ) : (
              <Send data-icon="inline-start" />
            )}
            发送
          </Button>
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-2">
        <span className="text-xs text-muted-foreground">颜色</span>
        {DANMAKU_COLORS.map((option) => (
          <button
            key={option.value}
            type="button"
            aria-label={`弹幕颜色 ${option.label}`}
            aria-pressed={color === option.value}
            onClick={() => setColor(option.value)}
            className={cn(
              'size-6 rounded-full border border-border transition-transform hover:scale-110 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
              color === option.value && 'ring-2 ring-ring ring-offset-1',
            )}
            style={{ backgroundColor: option.value }}
          />
        ))}
        <span className="ml-auto text-xs text-muted-foreground">
          {length}/{MAX_LENGTH}
        </span>
      </div>

      {error ? <p className="text-xs text-destructive">{error}</p> : null}
    </div>
  )
}
