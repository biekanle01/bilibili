/**
 * 投稿状态展示映射，状态值必须与后端 VideoProcessingStatus 保持一致。
 */

export type SubmissionStatus = 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED'

export const SUBMISSION_STATUS_OPTIONS: Array<{ value: string; label: string }> = [
  { value: '', label: '全部状态' },
  { value: 'PENDING', label: '待处理' },
  { value: 'PROCESSING', label: '转码中' },
  { value: 'COMPLETED', label: '已发布' },
  { value: 'FAILED', label: '处理失败' },
]

export function submissionStatusLabel(status: string | null | undefined): string {
  switch (status) {
    case 'PENDING':
      return '待处理'
    case 'PROCESSING':
      return '转码中'
    case 'COMPLETED':
      return '已发布'
    case 'FAILED':
      return '处理失败'
    default:
      return '未知状态'
  }
}

export function submissionStatusVariant(
  status: string | null | undefined,
): 'default' | 'secondary' | 'destructive' | 'outline' {
  switch (status) {
    case 'COMPLETED':
      return 'default'
    case 'PROCESSING':
      return 'secondary'
    case 'FAILED':
      return 'destructive'
    default:
      return 'outline'
  }
}

/**
 * 列表中是否还有需要刷新的处理中投稿。
 */
export function hasActiveProcessing(
  items: Array<{ processingStatus?: string | null }> | null | undefined,
): boolean {
  if (!items || items.length === 0) {
    return false
  }
  return items.some(
    (item) => item.processingStatus === 'PENDING' || item.processingStatus === 'PROCESSING',
  )
}

export function isSubmissionEditable(status: string | null | undefined): boolean {
  return status !== 'PROCESSING'
}
