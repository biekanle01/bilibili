import { useState } from 'react'
import { List, MessageSquare, MessageSquareOff, Trash2 } from 'lucide-react'
import type { DanmakuVO } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import {
  Popover,
  PopoverContent,
  PopoverHeader,
  PopoverTitle,
  PopoverTrigger,
} from '@/components/ui/popover'
import { useAuth } from '@/contexts/AuthContext'
import { useDanmakuSettings } from '@/contexts/DanmakuSettingsContext'
import { ApiError } from '@/lib/axios'
import { isOwnDanmaku } from '@/lib/danmaku-convert'
import { formatDuration } from '@/lib/format'
import DanmakuSettingsPopover from './DanmakuSettingsPopover'

interface DanmakuControlsProps {
  comments: DanmakuVO[]
  onDelete: (danmakuId: string) => Promise<void>
}

/**
 * 播放器控制栏中的弹幕开关与列表入口；本人弹幕可删除。
 */
export default function DanmakuControls({ comments, onDelete }: DanmakuControlsProps) {
  const { settings, updateSettings } = useDanmakuSettings()
  const { user } = useAuth()
  const [portalContainer, setPortalContainer] = useState<HTMLElement | null>(null)
  const [deletingId, setDeletingId] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  const handleDelete = async (danmakuId: string) => {
    if (deletingId) {
      return
    }
    setDeletingId(danmakuId)
    setError(null)
    try {
      await onDelete(danmakuId)
    } catch (requestError) {
      setError(requestError instanceof ApiError ? requestError.message : '删除失败，请稍后重试')
    } finally {
      setDeletingId(null)
    }
  }

  return (
    <div className="flex items-center gap-0.5">
      <Button
        type="button"
        variant="ghost"
        size="icon-sm"
        aria-label={settings.enabled ? '关闭弹幕' : '开启弹幕'}
        title={settings.enabled ? '关闭弹幕' : '开启弹幕'}
        aria-pressed={settings.enabled}
        onClick={() => updateSettings({ enabled: !settings.enabled })}
        className={settings.enabled ? 'text-white hover:bg-white/15 hover:text-white' : 'text-white/50 hover:bg-white/15 hover:text-white'}
      >
        {settings.enabled ? <MessageSquare /> : <MessageSquareOff />}
      </Button>

      <DanmakuSettingsPopover />

      <Popover
        onOpenChange={(open) => {
          setPortalContainer(open ? (document.fullscreenElement as HTMLElement | null) : null)
          if (!open) {
            setError(null)
          }
        }}
      >
        <PopoverTrigger asChild>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label="弹幕列表"
            className="text-white hover:bg-white/15 hover:text-white"
          >
            <List />
          </Button>
        </PopoverTrigger>
        <PopoverContent
          side="top"
          align="end"
          container={portalContainer}
          className="w-80 max-w-[calc(100vw-1rem)] gap-2 p-3"
        >
          <PopoverHeader>
            <PopoverTitle>弹幕列表</PopoverTitle>
          </PopoverHeader>
          <p className="text-xs text-muted-foreground">当前及下一时段，本人弹幕可删除</p>
          {error ? <p className="text-xs text-destructive">{error}</p> : null}
          <div className="flex max-h-64 flex-col gap-1 overflow-y-auto pr-1">
            {comments.length === 0 ? (
              <p className="py-4 text-center text-xs text-muted-foreground">当前时段暂无弹幕</p>
            ) : (
              comments.slice(0, 100).map((comment) => {
                const own = isOwnDanmaku(comment, user?.id)
                return (
                  <div
                    key={comment.id}
                    className="flex items-center gap-2 rounded-md px-1.5 py-1 text-xs hover:bg-muted"
                  >
                    <span className="w-10 shrink-0 tabular-nums text-muted-foreground">
                      {formatDuration((comment.timeOffsetMs ?? 0) / 1000)}
                    </span>
                    <span
                      className="size-2 shrink-0 rounded-full border border-border"
                      style={{ backgroundColor: comment.color ?? '#FFFFFF' }}
                    />
                    <span className="min-w-0 flex-1 truncate" title={comment.content}>
                      {comment.content}
                    </span>
                    {own ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-xs"
                        aria-label="删除弹幕"
                        disabled={deletingId === comment.id}
                        onClick={() => {
                          if (comment.id) {
                            void handleDelete(comment.id)
                          }
                        }}
                      >
                        <Trash2 />
                      </Button>
                    ) : null}
                  </div>
                )
              })
            )}
          </div>
        </PopoverContent>
      </Popover>
    </div>
  )
}
