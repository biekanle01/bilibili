/**
 * 一次性执行守卫：用于播放量统计，保证同一页面会话只上报一次。
 */
export function createOnceGuard(): () => boolean {
  let consumed = false
  return () => {
    if (consumed) {
      return false
    }
    consumed = true
    return true
  }
}
