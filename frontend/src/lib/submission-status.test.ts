import { describe, expect, it } from 'vitest'
import {
  hasActiveProcessing,
  isSubmissionEditable,
  submissionStatusLabel,
  submissionStatusVariant,
} from './submission-status'

describe('submission status', () => {
  it('maps backend statuses to Chinese labels', () => {
    expect(submissionStatusLabel('PENDING')).toBe('待处理')
    expect(submissionStatusLabel('PROCESSING')).toBe('转码中')
    expect(submissionStatusLabel('COMPLETED')).toBe('已发布')
    expect(submissionStatusLabel('FAILED')).toBe('处理失败')
    expect(submissionStatusLabel(null)).toBe('未知状态')
  })

  it('maps badge variants', () => {
    expect(submissionStatusVariant('COMPLETED')).toBe('default')
    expect(submissionStatusVariant('PROCESSING')).toBe('secondary')
    expect(submissionStatusVariant('FAILED')).toBe('destructive')
    expect(submissionStatusVariant('PENDING')).toBe('outline')
  })

  it('detects active processing items', () => {
    expect(hasActiveProcessing([{ processingStatus: 'COMPLETED' }])).toBe(false)
    expect(hasActiveProcessing([{ processingStatus: 'PENDING' }])).toBe(true)
    expect(hasActiveProcessing([{ processingStatus: 'PROCESSING' }])).toBe(true)
    expect(hasActiveProcessing([])).toBe(false)
    expect(hasActiveProcessing(undefined)).toBe(false)
  })

  it('disallows editing only during processing', () => {
    expect(isSubmissionEditable('PROCESSING')).toBe(false)
    expect(isSubmissionEditable('PENDING')).toBe(true)
    expect(isSubmissionEditable('COMPLETED')).toBe(true)
    expect(isSubmissionEditable('FAILED')).toBe(true)
  })
})
