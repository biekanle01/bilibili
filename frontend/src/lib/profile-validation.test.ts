import { describe, expect, it } from 'vitest'
import {
  countCodePoints,
  normalizeNickname,
  truncateCodePoints,
  validateNickname,
  validateNicknameInput,
} from './profile-validation'

describe('countCodePoints', () => {
  it('按 Unicode 码点计数', () => {
    expect(countCodePoints('')).toBe(0)
    expect(countCodePoints('abc')).toBe(3)
    expect(countCodePoints('爱丽丝')).toBe(3)
    expect(countCodePoints('😀')).toBe(1)
    expect(countCodePoints('👍🏽')).toBe(2)
  })
})

describe('truncateCodePoints', () => {
  it('不超过上限时原样返回', () => {
    expect(truncateCodePoints('爱丽丝')).toBe('爱丽丝')
    expect(truncateCodePoints('a'.repeat(16))).toBe('a'.repeat(16))
  })

  it('超过上限时按码点截断且不拆开代理对', () => {
    expect(truncateCodePoints('a'.repeat(17))).toBe('a'.repeat(16))
    expect(truncateCodePoints('😀😀', 1)).toBe('😀')
    expect(countCodePoints(truncateCodePoints('😀'.repeat(20)))).toBe(16)
  })
})

describe('normalizeNickname', () => {
  it('trim、NFKC、小写并折叠连续空白', () => {
    expect(normalizeNickname('  Alice  Bob  ')).toBe('alice bob')
    expect(normalizeNickname('Ａｌｉｃｅ')).toBe('alice')
    expect(normalizeNickname('A\t\n  B')).toBe('a b')
  })

  it('规范化后相等的大小写与空白变体', () => {
    expect(normalizeNickname('Alice')).toBe(normalizeNickname('  alice  '))
    expect(normalizeNickname('爱 丽丝')).toBe(normalizeNickname('爱\t丽丝'))
  })
})

describe('validateNicknameInput', () => {
  it('接受 2 与 16 码点边界', () => {
    expect(validateNicknameInput('ab').valid).toBe(true)
    expect(validateNicknameInput('爱丽丝').valid).toBe(true)
    expect(validateNicknameInput('a'.repeat(16)).valid).toBe(true)
  })

  it('拒绝 1 与 17 码点', () => {
    expect(validateNicknameInput('a').error).toBe('昵称长度需为 2–16 个字符')
    expect(validateNicknameInput('a'.repeat(17)).error).toBe('昵称长度需为 2–16 个字符')
    expect(validateNicknameInput('😀').error).not.toBeNull()
  })

  it('emoji 按码点计数', () => {
    expect(validateNicknameInput('😀😀').valid).toBe(true)
  })

  it('拒绝纯空白与控制字符', () => {
    expect(validateNicknameInput('   ').error).toBe('昵称不能为空')
    expect(validateNicknameInput('ab\ncd').error).toBe('昵称不能包含换行、制表符等控制字符')
    expect(validateNicknameInput('ab\tcd').error).toBe('昵称不能包含换行、制表符等控制字符')
  })

  it('校验时去除首尾空白', () => {
    const result = validateNicknameInput('  Alice  ')
    expect(result.valid).toBe(true)
    expect(result.trimmed).toBe('Alice')
    expect(result.length).toBe(5)
  })

  it('validateNickname 返回同样的错误', () => {
    expect(validateNickname('Alice')).toBeNull()
    expect(validateNickname('a')).not.toBeNull()
  })
})
