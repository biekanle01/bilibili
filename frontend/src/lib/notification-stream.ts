import type { NotificationVO } from '@/api/generated/model'
import { apiMutator } from '@/lib/axios'

interface StreamTicket {
  ticket: string
  expiresInSeconds?: number
}

export interface NotificationSseHandlers {
  onNotification?: (notification: NotificationVO) => void
  onUnreadCount?: (unreadCount: number) => void
  /** reconnected 为 true 表示非首次连接，可据此补齐断线期间遗漏的数据。 */
  onOpen?: (reconnected: boolean) => void
}

const API_BASE = (import.meta.env.VITE_API_BASE_URL ?? '/api').replace(/\/+$/, '')
const INITIAL_RETRY_MS = 1_000
const MAX_RETRY_MS = 30_000
const WATCHDOG_INTERVAL_MS = 30_000
const STALE_TIMEOUT_MS = 60_000

/**
 * 通知 SSE 连接管理：JWT 换一次性票据后建立 EventSource 连接。
 * 负责自动重连、网络恢复、页面恢复与心跳超时检测，全局只保留一个实例。
 */
export class NotificationSseClient {
  private readonly userId: string
  private readonly handlers: NotificationSseHandlers
  private eventSource: EventSource | null = null
  private retryTimer: number | null = null
  private watchdogTimer: number | null = null
  private retryDelay = INITIAL_RETRY_MS
  private lastActivityAt = 0
  private connectedOnce = false
  private connecting = false
  private stopped = false

  constructor(userId: string, handlers: NotificationSseHandlers) {
    this.userId = userId
    this.handlers = handlers
  }

  get currentUserId(): string {
    return this.userId
  }

  start(): void {
    if (this.stopped) {
      return
    }
    window.addEventListener('online', this.handleOnline)
    window.addEventListener('offline', this.handleOffline)
    document.addEventListener('visibilitychange', this.handleVisibilityChange)
    this.watchdogTimer = window.setInterval(this.checkStale, WATCHDOG_INTERVAL_MS)
    void this.connect()
  }

  stop(): void {
    this.stopped = true
    window.removeEventListener('online', this.handleOnline)
    window.removeEventListener('offline', this.handleOffline)
    document.removeEventListener('visibilitychange', this.handleVisibilityChange)
    this.clearRetryTimer()
    if (this.watchdogTimer !== null) {
      window.clearInterval(this.watchdogTimer)
      this.watchdogTimer = null
    }
    this.disposeSource()
  }

  private async connect(): Promise<void> {
    if (this.stopped || this.eventSource || this.connecting) {
      return
    }
    this.connecting = true
    try {
      const ticket = await apiMutator<StreamTicket>({
        url: '/notifications/stream-ticket',
        method: 'POST',
      })
      if (this.stopped) {
        return
      }
      this.openSource(ticket.ticket)
    } catch {
      this.scheduleReconnect()
    } finally {
      this.connecting = false
    }
  }

  private openSource(ticket: string): void {
    const source = new EventSource(
      `${API_BASE}/notifications/stream?ticket=${encodeURIComponent(ticket)}`,
    )
    this.eventSource = source
    source.onopen = () => {
      if (this.eventSource !== source) {
        return
      }
      this.lastActivityAt = Date.now()
      this.retryDelay = INITIAL_RETRY_MS
      const reconnected = this.connectedOnce
      this.connectedOnce = true
      this.handlers.onOpen?.(reconnected)
    }
    source.addEventListener('notification', this.handleNotification)
    source.addEventListener('unread-count', this.handleUnreadCount)
    source.addEventListener('heartbeat', this.handleActivity)
    source.onerror = () => {
      if (this.eventSource !== source) {
        return
      }
      this.reconnect()
    }
  }

  private reconnect(): void {
    if (this.stopped) {
      return
    }
    this.disposeSource()
    this.scheduleReconnect()
  }

  private scheduleReconnect(): void {
    if (this.stopped || this.retryTimer !== null) {
      return
    }
    const delay = this.retryDelay
    this.retryDelay = Math.min(this.retryDelay * 2, MAX_RETRY_MS)
    this.retryTimer = window.setTimeout(() => {
      this.retryTimer = null
      void this.connect()
    }, delay)
  }

  private clearRetryTimer(): void {
    if (this.retryTimer !== null) {
      window.clearTimeout(this.retryTimer)
      this.retryTimer = null
    }
  }

  private disposeSource(): void {
    const source = this.eventSource
    if (!source) {
      return
    }
    source.removeEventListener('notification', this.handleNotification)
    source.removeEventListener('unread-count', this.handleUnreadCount)
    source.removeEventListener('heartbeat', this.handleActivity)
    source.onopen = null
    source.onerror = null
    source.close()
    this.eventSource = null
  }

  private checkStale = (): void => {
    if (!this.eventSource || this.lastActivityAt === 0) {
      return
    }
    if (Date.now() - this.lastActivityAt > STALE_TIMEOUT_MS) {
      this.reconnect()
    }
  }

  private handleOnline = (): void => {
    if (this.stopped) {
      return
    }
    this.retryDelay = INITIAL_RETRY_MS
    this.clearRetryTimer()
    if (!this.eventSource) {
      void this.connect()
    }
  }

  private handleOffline = (): void => {
    this.reconnect()
  }

  private handleVisibilityChange = (): void => {
    if (this.stopped || document.visibilityState !== 'visible' || this.eventSource) {
      return
    }
    this.retryDelay = INITIAL_RETRY_MS
    this.clearRetryTimer()
    void this.connect()
  }

  private handleActivity = (): void => {
    this.lastActivityAt = Date.now()
  }

  private handleNotification = (event: MessageEvent<string>): void => {
    this.lastActivityAt = Date.now()
    const notification = parsePayload<NotificationVO>(event.data)
    if (notification) {
      this.handlers.onNotification?.(notification)
    }
  }

  private handleUnreadCount = (event: MessageEvent<string>): void => {
    this.lastActivityAt = Date.now()
    const payload = parsePayload<{ unreadCount?: number }>(event.data)
    if (payload && typeof payload.unreadCount === 'number') {
      this.handlers.onUnreadCount?.(payload.unreadCount)
    }
  }
}

function parsePayload<T>(raw: string): T | null {
  if (!raw) {
    return null
  }
  try {
    return JSON.parse(raw) as T
  } catch {
    return null
  }
}
