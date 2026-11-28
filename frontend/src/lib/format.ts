const pad2 = (value: number): string => String(value).padStart(2, '0')

/**
 * 播放量展示：≥ 10000 显示为「1.2万」，保留一位小数并去尾（不四舍五入）。
 */
export function formatPlayCount(count: number): string {
  if (!Number.isFinite(count) || count <= 0) {
    return '0'
  }
  if (count < 10_000) {
    return String(Math.floor(count))
  }
  const tenThousands = Math.floor(count / 1_000) / 10
  return `${tenThousands.toFixed(1)}万`
}

/**
 * 时长展示：不足 1 小时为 mm:ss，超过 1 小时为 HH:mm:ss。
 */
export function formatDuration(totalSeconds: number): string {
  const seconds = Number.isFinite(totalSeconds) ? Math.max(0, Math.floor(totalSeconds)) : 0
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  const remain = seconds % 60
  if (hours > 0) {
    return `${pad2(hours)}:${pad2(minutes)}:${pad2(remain)}`
  }
  return `${pad2(minutes)}:${pad2(remain)}`
}

/**
 * 发布时间展示：yyyy-MM-dd HH:mm。
 */
export function formatDateTime(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return ''
  }
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())} ${pad2(
    date.getHours(),
  )}:${pad2(date.getMinutes())}`
}
