declare module 'danmu.js' {
  export interface DanmuCommentStyle {
    color?: string
    fontSize?: string
    textShadow?: string
    opacity?: number
    padding?: string
    border?: string
    borderRadius?: string
    backgroundColor?: string
  }

  export interface DanmuComment {
    id: string
    txt: string
    start: number
    duration?: number
    mode?: 'scroll' | 'top' | 'bottom'
    color?: boolean
    prior?: boolean
    realTime?: boolean
    style?: DanmuCommentStyle
  }

  export interface DanmuArea {
    start: number
    end: number
    reflow?: boolean
  }

  export interface DanmuOptions {
    container: HTMLElement
    player?: HTMLMediaElement
    comments?: DanmuComment[]
    containerStyle?: Record<string, string>
    area?: DanmuArea
    channelSize?: number
    needResizeObserver?: boolean
    maxCommentsLength?: number
    dropStaleComments?: boolean
    interval?: number
    overlap?: boolean
    defaultOff?: boolean
  }

  export default class DanmuJs {
    constructor(options: DanmuOptions)
    start(): void
    pause(): void
    play(): void
    stop(): void
    clear(): void
    destroy(): void
    sendComment(comment: DanmuComment): void
    updateComments(comments: DanmuComment[], isClear?: boolean): void
    removeComment(id: string): void
    setPlayRate(mode?: string, value?: number): void
    setOpacity(opacity: number): void
    setFontSize(size: number, channelSize?: number): void
    setArea(area: DanmuArea): void
    hide(mode: string): void
    show(mode: string): void
    on(event: string, handler: (data: unknown) => void): void
    off(event: string, handler: (data: unknown) => void): void
  }
}
