import { describe, expect, it } from 'vitest'
import { removeSubmissionFromPage, updateSubmissionInPage } from './submission-cache'

describe('submission cache', () => {
  const page = {
    list: [
      { id: '1', title: '视频一' },
      { id: '2', title: '视频二' },
    ],
    page: 1,
    size: 10,
    total: 2,
    hasMore: false,
  }

  it('removes a submission and decrements total', () => {
    const result = removeSubmissionFromPage(page, '1')

    expect(result?.list).toEqual([{ id: '2', title: '视频二' }])
    expect(result?.total).toBe(1)
  })

  it('keeps the same page when the submission is absent', () => {
    expect(removeSubmissionFromPage(page, '9')).toBe(page)
    expect(removeSubmissionFromPage(undefined, '1')).toBeUndefined()
  })

  it('updates a submission in place', () => {
    const result = updateSubmissionInPage(page, { id: '2', title: '新标题' })

    expect(result?.list?.[1].title).toBe('新标题')
    expect(result?.list?.[0].title).toBe('视频一')
  })

  it('keeps the same page when updating an absent submission', () => {
    expect(updateSubmissionInPage(page, { id: '9', title: '不存在' })).toBe(page)
  })
})
