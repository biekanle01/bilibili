export type DanmakuType = 'SCROLL' | 'TOP' | 'BOTTOM'

export const DANMAKU_TYPES: Array<{ value: DanmakuType; label: string }> = [
  { value: 'SCROLL', label: '滚动' },
  { value: 'TOP', label: '顶部' },
  { value: 'BOTTOM', label: '底部' },
]

export const DANMAKU_COLORS = [
  { value: '#FFFFFF', label: '白色' },
  { value: '#FF4D4F', label: '红色' },
  { value: '#FFA500', label: '橙色' },
  { value: '#FFD700', label: '黄色' },
  { value: '#52C41A', label: '绿色' },
  { value: '#00CED1', label: '青色' },
  { value: '#4D9BFF', label: '蓝色' },
  { value: '#B37FEB', label: '紫色' },
] as const
