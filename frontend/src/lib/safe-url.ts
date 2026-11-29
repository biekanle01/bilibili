export const DEFAULT_SAFE_PROTOCOLS = ['http:', 'https:']

/**
 * 渲染用户可控 URL 前的协议白名单校验。
 * 允许相对路径与 http/https；拒绝 javascript:、data:、vbscript:、file: 等。
 */
export function isSafeUrl(value: string | null | undefined, allowRelative = true): boolean {
  if (!value) {
    return false
  }
  const trimmed = value.trim()
  if (trimmed.length === 0) {
    return false
  }
  if (allowRelative && (trimmed.startsWith('/') || trimmed.startsWith('#'))) {
    return true
  }
  try {
    const url = new URL(trimmed, 'https://placeholder.invalid')
    return DEFAULT_SAFE_PROTOCOLS.includes(url.protocol)
  } catch {
    return false
  }
}

/**
 * 用于 img src / a href。非法地址返回 undefined，交由组件渲染占位内容。
 */
export function safeUrl(value: string | null | undefined): string | undefined {
  return isSafeUrl(value) ? value ?? undefined : undefined
}
