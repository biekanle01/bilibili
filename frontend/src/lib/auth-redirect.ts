const FALLBACK_PATH = '/'

/**
 * 校验登录后的回跳地址，拦截 javascript:、//host、/\host 等开放重定向。
 * 入参应已由 URLSearchParams 解码。
 */
export function safeRedirect(raw: string | null | undefined): string {
  if (typeof raw !== 'string' || raw.length === 0) {
    return FALLBACK_PATH
  }
  if (!raw.startsWith('/') || raw.startsWith('//')) {
    return FALLBACK_PATH
  }
  if (/[\s\\\u0000-\u001F\u007F]/.test(raw)) {
    return FALLBACK_PATH
  }
  return raw
}
