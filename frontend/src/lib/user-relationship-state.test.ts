import { describe, expect, it } from 'vitest'
import { applyBlockState, applyMuteState, parseRelationshipPage } from './user-relationship-state'

describe('user relationship state', () => {
  it('applies block state without touching mute state', () => {
    const profile = { id: '2', blocked: false, muted: true }

    const blocked = applyBlockState(profile, true)

    expect(blocked.blocked).toBe(true)
    expect(blocked.muted).toBe(true)
  })

  it('applies mute state without touching block state', () => {
    const profile = { id: '2', blocked: true, muted: false }

    const muted = applyMuteState(profile, true)

    expect(muted.muted).toBe(true)
    expect(muted.blocked).toBe(true)
  })

  it('keeps the same object when state is unchanged', () => {
    const profile = { blocked: true, muted: false }

    expect(applyBlockState(profile, true)).toBe(profile)
    expect(applyMuteState(profile, false)).toBe(profile)
  })

  it('parses relationship list page numbers', () => {
    expect(parseRelationshipPage('3')).toBe(3)
    expect(parseRelationshipPage('0')).toBe(1)
    expect(parseRelationshipPage('-1')).toBe(1)
    expect(parseRelationshipPage('abc')).toBe(1)
    expect(parseRelationshipPage(null)).toBe(1)
  })
})
