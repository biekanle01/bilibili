import { describe, expect, it } from 'vitest'
import {
  validateConfirmPassword,
  validateNickname,
  validatePassword,
  validateUsername,
} from './auth-validation'

describe('validateUsername', () => {
  it('接受 4–20 位字母开头的用户名', () => {
    expect(validateUsername('abcd')).toBeNull()
    expect(validateUsername('Alice_01')).toBeNull()
    expect(validateUsername('a234567890123456789')).toBeNull()
  })

  it('拒绝非法格式', () => {
    expect(validateUsername('')).not.toBeNull()
    expect(validateUsername('abc')).not.toBeNull()
    expect(validateUsername('1abcd')).not.toBeNull()
    expect(validateUsername('abc-def')).not.toBeNull()
    expect(validateUsername('ab cd')).not.toBeNull()
    expect(validateUsername(`a${'2'.repeat(20)}`)).not.toBeNull()
  })

  it('校验前去除首尾空白', () => {
    expect(validateUsername('  Alice_01  ')).toBeNull()
  })
})

describe('validatePassword', () => {
  it('接受 8–32 位且含字母与数字的密码', () => {
    expect(validatePassword('abc12345')).toBeNull()
    expect(validatePassword('a1'.repeat(16))).toBeNull()
  })

  it('拒绝不合规密码', () => {
    expect(validatePassword('abc1234')).not.toBeNull()
    expect(validatePassword('a1'.repeat(16) + 'b')).not.toBeNull()
    expect(validatePassword('abcdefgh')).not.toBeNull()
    expect(validatePassword('12345678')).not.toBeNull()
    expect(validatePassword('abc 12345')).not.toBeNull()
    expect(validatePassword('密码密码密码密码1')).not.toBeNull()
  })
})

describe('validateConfirmPassword', () => {
  it('要求两次输入一致', () => {
    expect(validateConfirmPassword('abc12345', 'abc12345')).toBeNull()
    expect(validateConfirmPassword('abc12345', 'abc12346')).not.toBeNull()
    expect(validateConfirmPassword('abc12345', '')).not.toBeNull()
  })
})

describe('validateNickname', () => {
  it('空值视为使用用户名', () => {
    expect(validateNickname('')).toBeNull()
    expect(validateNickname('   ')).toBeNull()
  })

  it('限制 20 个字符', () => {
    expect(validateNickname('爱丽丝')).toBeNull()
    expect(validateNickname('a'.repeat(20))).toBeNull()
    expect(validateNickname('a'.repeat(21))).not.toBeNull()
  })
})
