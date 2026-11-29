import { describe, expect, it } from 'vitest'
import { isSafeUrl, safeUrl } from './safe-url'

describe('safe-url', () => {
  it('允许 http、https 与站内相对路径', () => {
    expect(isSafeUrl('https://cdn.example.com/a.png')).toBe(true)
    expect(isSafeUrl('http://localhost:9000/bucket/a.png')).toBe(true)
    expect(isSafeUrl('/avatars/1/a.png')).toBe(true)
  })

  it('拒绝 javascript、data、vbscript 等危险协议', () => {
    expect(isSafeUrl('javascript:alert(1)')).toBe(false)
    expect(isSafeUrl('JavaScript:alert(1)')).toBe(false)
    expect(isSafeUrl('data:text/html;base64,PHNjcmlwdD4=')).toBe(false)
    expect(isSafeUrl('vbscript:msgbox(1)')).toBe(false)
    expect(isSafeUrl('file:///etc/passwd')).toBe(false)
  })

  it('拒绝空值与协议相对地址中的危险内容', () => {
    expect(isSafeUrl(null)).toBe(false)
    expect(isSafeUrl('   ')).toBe(false)
    expect(safeUrl('javascript:alert(1)')).toBeUndefined()
    expect(safeUrl('https://cdn.example.com/a.png')).toBe('https://cdn.example.com/a.png')
  })
})
