import DanmuModule from 'danmu.js'
import type DanmuJs from 'danmu.js'
import type { DanmuOptions } from 'danmu.js'
import type { DanmakuVO } from '@/api/generated/model'
import { toRenderableComment } from './danmaku-convert'
import {
  DANMAKU_FONT_PX,
  DEFAULT_DANMAKU_SETTINGS,
  type DanmakuSettings,
} from './danmaku-settings'

type DanmuConstructor = new (options: DanmuOptions) => DanmuJs

/**
 * danmu.js 以 UMD/CJS 发布，Vite 下默认导入可能是模块对象而非构造函数。
 * 这里兼容 default / DanmuJs 两种包装，避免运行时 `is not a constructor`。
 */
function resolveDanmuConstructor(): DanmuConstructor {
  const moduleValue = DanmuModule as unknown
  if (typeof moduleValue === 'function') {
    return moduleValue as DanmuConstructor
  }
  const record = moduleValue as { default?: unknown; DanmuJs?: unknown }
  if (typeof record.default === 'function') {
    return record.default as DanmuConstructor
  }
  if (typeof record.DanmuJs === 'function') {
    return record.DanmuJs as DanmuConstructor
  }
  throw new Error('danmu.js 加载失败：未找到构造函数')
}

const DanmuConstructor = resolveDanmuConstructor()

export interface DanmakuRendererOptions {
  container: HTMLElement
  video: HTMLVideoElement
}

/**
 * danmu.js 适配器：隔离第三方 API，业务层只传项目 DTO 与设置。
 */
export class DanmakuRenderer {
  private readonly container: HTMLElement
  private readonly video: HTMLVideoElement
  private engine: DanmuJs | null = null
  private loadedIds = new Set<string>()
  private fontSize = DANMAKU_FONT_PX.MEDIUM
  private settings: DanmakuSettings = { ...DEFAULT_DANMAKU_SETTINGS }

  constructor({ container, video }: DanmakuRendererOptions) {
    this.container = container
    this.video = video
  }

  init(settings: DanmakuSettings = DEFAULT_DANMAKU_SETTINGS): void {
    if (this.engine) {
      return
    }
    this.settings = { ...settings }
    this.fontSize = DANMAKU_FONT_PX[settings.fontSize]
    this.engine = new DanmuConstructor({
      container: this.container,
      player: this.video,
      comments: [],
      area: { start: 0, end: settings.area },
      channelSize: this.fontSize + 14,
      needResizeObserver: true,
      maxCommentsLength: 2000,
      dropStaleComments: true,
      interval: 1000,
      overlap: false,
      containerStyle: { zIndex: '1' },
    })
    this.applySettings()
  }

  /**
   * 同步弹幕数据。reset 用于 seek / 视频切换，会清空当前屏幕与已加载集合。
   */
  sync(comments: DanmakuVO[], reset = false): void {
    const engine = this.engine
    if (!engine) {
      return
    }
    if (reset) {
      engine.clear()
      this.loadedIds.clear()
    }
    const fresh = comments.filter((comment) => comment.id && !this.loadedIds.has(comment.id))
    if (fresh.length === 0) {
      return
    }
    for (const comment of fresh) {
      this.loadedIds.add(comment.id as string)
    }
    engine.updateComments(
      fresh.map((comment) => toRenderableComment(comment, this.fontSize)),
      false,
    )
    this.applyFontSize()
  }

  /**
   * 发送成功后立即进入渲染队列，无需等待下一次窗口刷新。
   */
  send(comment: DanmakuVO): void {
    const engine = this.engine
    if (!engine || !comment.id) {
      return
    }
    this.loadedIds.add(comment.id)
    engine.sendComment({
      ...toRenderableComment(comment, this.fontSize),
      realTime: true,
    })
  }

  remove(id: string): void {
    this.loadedIds.delete(id)
    this.engine?.removeComment(id)
  }

  clear(): void {
    this.loadedIds.clear()
    this.engine?.clear()
  }

  pause(): void {
    this.engine?.pause()
  }

  play(): void {
    if (!this.settings.enabled) {
      return
    }
    this.engine?.play()
  }

  setPlayRate(rate: number): void {
    if (!Number.isFinite(rate) || rate <= 0) {
      return
    }
    this.engine?.setPlayRate('scroll', rate)
  }

  updateSettings(settings: DanmakuSettings): void {
    this.settings = { ...settings }
    this.applySettings()
  }

  destroy(): void {
    this.loadedIds.clear()
    const engine = this.engine
    this.engine = null
    if (engine) {
      try {
        engine.destroy()
      } catch {
        // 第三方销毁异常不应阻断 React 卸载
      }
    }
    this.container.innerHTML = ''
  }

  private applySettings(): void {
    const engine = this.engine
    if (!engine) {
      return
    }
    const { enabled, opacity, area, fontSize, showScroll, showTop, showBottom, simplifiedMode } =
      this.settings

    this.container.style.display = enabled ? '' : 'none'
    engine.setOpacity(opacity)
    engine.setArea({ start: 0, end: area })

    const nextFontSize = DANMAKU_FONT_PX[fontSize]
    if (nextFontSize !== this.fontSize) {
      this.fontSize = nextFontSize
      this.applyFontSize()
    }

    this.applyMode('scroll', enabled && showScroll)
    this.applyMode('top', enabled && showTop && !simplifiedMode)
    this.applyMode('bottom', enabled && showBottom && !simplifiedMode)

    if (!enabled) {
      engine.pause()
    } else if (!this.video.paused) {
      engine.play()
    }
  }

  private applyFontSize(): void {
    this.engine?.setFontSize(this.fontSize, this.fontSize + 14)
  }

  private applyMode(mode: 'scroll' | 'top' | 'bottom', visible: boolean): void {
    if (visible) {
      this.engine?.show(mode)
    } else {
      this.engine?.hide(mode)
    }
  }
}
