import { describe, expect, it } from 'vitest'
import {
  applyFollowState,
  parseUserListPage,
  userListLoginPath,
} from './user-follow-state'

describe('user follow state', () => {
  it('increments follower count when following', () => {
    const result = applyFollowState({ followed: false, followerCount: 10 }, true)

    expect(result.followed).toBe(true)
    expect(result.followerCount).toBe(11)
  })

  it('decrements follower count when unfollowing without going negative', () => {
    expect(applyFollowState({ followed: true, followerCount: 10 }, false)).toMatchObject({
      followed: false,
      followerCount: 9,
    })
    expect(applyFollowState({ followed: true, followerCount: 0 }, false).followerCount).toBe(0)
  })

  it('keeps the same object when the state does not change', () => {
    const profile = { followed: true, followerCount: 3 }
    expect(applyFollowState(profile, true)).toBe(profile)
  })

  it('parses invalid page values as page 1', () => {
    expect(parseUserListPage('3')).toBe(3)
    expect(parseUserListPage('0')).toBe(1)
    expect(parseUserListPage('abc')).toBe(1)
    expect(parseUserListPage(null)).toBe(1)
  })

  it('builds a login redirect path', () => {
    expect(userListLoginPath('/space/2', '?page=2')).toBe(
      '/login?redirect=%2Fspace%2F2%3Fpage%3D2',
    )
  })
})
