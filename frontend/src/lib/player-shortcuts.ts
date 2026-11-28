/**
 * 播放器键盘快捷键解析。
 *
 * 仅返回「命令」，不直接操作 DOM；具体动作由组件绑定到 video 元素。
 * 输入框 / 文本域 / 下拉框 / contenteditable 获得焦点时不触发。
 */

export interface ShortcutEventLike {
  key: string
  target?: EventTarget | null
  ctrlKey?: boolean
  metaKey?: boolean
  altKey?: boolean
}

export type PlayerShortcut =
  | { type: 'toggle-play' }
  | { type: 'seek'; delta: number }
  | { type: 'volume'; delta: number }
  | { type: 'toggle-mute' }
  | { type: 'toggle-fullscreen' }

export const SEEK_STEP_SECONDS = 5
export const VOLUME_STEP = 0.1

const INTERACTIVE_TAGS = new Set(['INPUT', 'TEXTAREA', 'SELECT', 'A'])

/**
 * 判断事件目标是否为输入控件或页面交互元素，避免播放器快捷键抢占页面操作。
 * 播放器自身控制按钮不在忽略范围内，保证快捷键在控制栏聚焦时仍可用。
 */
export function isEditableTarget(target: EventTarget | null | undefined): boolean {
  if (!target || typeof target !== 'object') {
    return false
  }
  const element = target as {
    tagName?: unknown
    isContentEditable?: unknown
    closest?: (selector: string) => unknown
  }
  const tagName = typeof element.tagName === 'string' ? element.tagName.toUpperCase() : ''
  const insidePlayer =
    typeof element.closest === 'function' ? Boolean(element.closest('[data-video-player]')) : false

  if (INTERACTIVE_TAGS.has(tagName)) {
    return true
  }
  if (tagName === 'BUTTON') {
    return !insidePlayer
  }
  if (element.isContentEditable === true) {
    return true
  }
  if (typeof element.closest === 'function') {
    const interactive = element.closest(
      '[role="listbox"],[role="menu"],[role="option"],[role="menuitem"],[contenteditable="true"]',
    )
    if (interactive) {
      return true
    }
  }
  return false
}

export function resolvePlayerShortcut(event: ShortcutEventLike): PlayerShortcut | null {
  if (event.ctrlKey || event.metaKey || event.altKey) {
    return null
  }
  if (isEditableTarget(event.target)) {
    return null
  }

  switch (event.key) {
    case ' ':
    case 'Spacebar':
      return { type: 'toggle-play' }
    case 'ArrowLeft':
      return { type: 'seek', delta: -SEEK_STEP_SECONDS }
    case 'ArrowRight':
      return { type: 'seek', delta: SEEK_STEP_SECONDS }
    case 'ArrowUp':
      return { type: 'volume', delta: VOLUME_STEP }
    case 'ArrowDown':
      return { type: 'volume', delta: -VOLUME_STEP }
    case 'm':
    case 'M':
      return { type: 'toggle-mute' }
    case 'f':
    case 'F':
      return { type: 'toggle-fullscreen' }
    default:
      return null
  }
}

export interface ShortcutActions {
  togglePlay: () => void
  seekBy: (delta: number) => void
  changeVolume: (delta: number) => void
  toggleMute: () => void
  toggleFullscreen: () => void
}

export function applyPlayerShortcut(shortcut: PlayerShortcut, actions: ShortcutActions): void {
  switch (shortcut.type) {
    case 'toggle-play':
      actions.togglePlay()
      return
    case 'seek':
      actions.seekBy(shortcut.delta)
      return
    case 'volume':
      actions.changeVolume(shortcut.delta)
      return
    case 'toggle-mute':
      actions.toggleMute()
      return
    case 'toggle-fullscreen':
      actions.toggleFullscreen()
      return
  }
}

export interface ShortcutKeyEvent extends ShortcutEventLike {
  preventDefault?: () => void
}

/**
 * 处理键盘事件：命中快捷键时阻止默认滚动/翻页，并执行对应动作。
 * 返回是否命中，便于测试与调用方判断。
 */
export function handlePlayerShortcut(event: ShortcutKeyEvent, actions: ShortcutActions): boolean {
  const shortcut = resolvePlayerShortcut(event)
  if (!shortcut) {
    return false
  }
  event.preventDefault?.()
  applyPlayerShortcut(shortcut, actions)
  return true
}
