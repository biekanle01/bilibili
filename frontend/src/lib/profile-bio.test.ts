import { describe, expect, it } from 'vitest'
import {
  BIO_MAX_LENGTH,
  mapBioSaveError,
  shouldSaveBio,
  validateBioInput,
} from './profile-bio'

describe('validateBioInput', () => {
  it('空简介合法，并 trim 首尾空白', () => {
    expect(validateBioInput('   ').valid).toBe(true)
    expect(validateBioInput('  你好  ').trimmed).toBe('你好')
  })

  it('允许 200 码点，拒绝 201 码点', () => {
    expect(BIO_MAX_LENGTH).toBe(200)
    expect(validateBioInput('a'.repeat(200)).valid).toBe(true)
    expect(validateBioInput('a'.repeat(201)).error).toBe('个人简介不能超过 200 个字符')
  })

  it('emoji 按码点计数', () => {
    expect(validateBioInput('😀'.repeat(200)).valid).toBe(true)
    expect(validateBioInput('😀'.repeat(201)).valid).toBe(false)
  })
})

describe('shouldSaveBio', () => {
  it('忽略首尾空白，null 与空字符串等价', () => {
    expect(shouldSaveBio(' 简介 ', '简介')).toBe(false)
    expect(shouldSaveBio('', null)).toBe(false)
    expect(shouldSaveBio('   ', '')).toBe(false)
  })

  it('内容变化时需要保存', () => {
    expect(shouldSaveBio('新简介', null)).toBe(true)
    expect(shouldSaveBio('新简介', '旧简介')).toBe(true)
  })
})

describe('mapBioSaveError', () => {
  it('版本冲突需要刷新资料', () => {
    expect(mapBioSaveError({ code: 40_903, status: 409 })).toEqual({
      message: '资料已在其他页面修改，请刷新后重试',
      conflict: true,
    })
    expect(mapBioSaveError({ status: 409 }).conflict).toBe(true)
  })

  it('其他错误返回固定文案', () => {
    expect(mapBioSaveError({ code: 40_101, status: 401 }).message).toBe(
      '登录状态已失效，请重新登录',
    )
    expect(mapBioSaveError({ code: 40_001, status: 400 }).message).toBe(
      '个人简介不能超过 200 个字符',
    )
    expect(mapBioSaveError(new Error('boom')).message).toBe('保存失败，请稍后重试')
  })
})
