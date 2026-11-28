import { describe, expect, it } from 'vitest'
import { safeRedirect } from './auth-redirect'

describe('safeRedirect', () => {
  it('保留站内路径', () => {
    expect(safeRedirect('/')).toBe('/')
    expect(safeRedirect('/video/12?x=1')).toBe('/video/12?x=1')
    expect(safeRedirect('/login?redirect=%2F')).toBe('/login?redirect=%2F')
  })

  it('空值回退首页', () => {
    expect(safeRedirect(null)).toBe('/')
    expect(safeRedirect(undefined)).toBe('/')
    expect(safeRedirect('')).toBe('/')
  })

  it('拦截开放重定向', () => {
    expect(safeRedirect('https://evil.com')).toBe('/')
    expect(safeRedirect('//evil.com')).toBe('/')
    expect(safeRedirect('/\\evil.com')).toBe('/')
    expect(safeRedirect('javascript:alert(1)')).toBe('/')
    expect(safeRedirect('/video/1\nLocation: https://evil.com')).toBe('/')
  })
})
