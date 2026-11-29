import { describe, expect, it } from 'vitest'
import type { FavoriteFolderVO } from '@/api/generated/model'
import {
  countFolderNameChars,
  movableFolders,
  parseFavoriteFolderId,
  resolveSelectedFolderId,
  validateFavoriteFolderName,
} from './favorite-folder'

function folder(id: string, isDefault = false): FavoriteFolderVO {
  return {
    id,
    name: isDefault ? '默认收藏夹' : `收藏夹${id}`,
    isDefault,
    videoCount: 0,
    createdAt: '2026-11-29T10:00:00',
    updatedAt: '2026-11-29T10:00:00',
  }
}

describe('countFolderNameChars', () => {
  it('按 Unicode 码点计数', () => {
    expect(countFolderNameChars('收藏夹')).toBe(3)
    expect(countFolderNameChars('😀')).toBe(1)
  })
})

describe('validateFavoriteFolderName', () => {
  it('空名称非法', () => {
    expect(validateFavoriteFolderName('   ')).toBe('收藏夹名称不能为空')
  })

  it('允许 1–20 码点，拒绝 21 码点', () => {
    expect(validateFavoriteFolderName('学习')).toBeNull()
    expect(validateFavoriteFolderName('a'.repeat(20))).toBeNull()
    expect(validateFavoriteFolderName('😀'.repeat(20))).toBeNull()
    expect(validateFavoriteFolderName('a'.repeat(21))).toBe('收藏夹名称不能超过 20 个字符')
  })
})

describe('parseFavoriteFolderId', () => {
  it('合法 ID 规范化为字符串', () => {
    expect(parseFavoriteFolderId('12')).toBe('12')
  })

  it('非法值返回 null', () => {
    expect(parseFavoriteFolderId(null)).toBeNull()
    expect(parseFavoriteFolderId('0')).toBeNull()
    expect(parseFavoriteFolderId('-1')).toBeNull()
    expect(parseFavoriteFolderId('abc')).toBeNull()
  })
})

describe('resolveSelectedFolderId', () => {
  it('优先使用 URL 中存在的收藏夹', () => {
    expect(resolveSelectedFolderId('9', [folder('5', true), folder('9')])).toBe('9')
  })

  it('URL 无效时回退默认收藏夹', () => {
    expect(resolveSelectedFolderId('99', [folder('5', true), folder('9')])).toBe('5')
    expect(resolveSelectedFolderId(null, [folder('5', true)])).toBe('5')
  })

  it('没有收藏夹时返回 null', () => {
    expect(resolveSelectedFolderId('9', [])).toBeNull()
  })
})

describe('movableFolders', () => {
  it('排除当前收藏夹', () => {
    expect(movableFolders([folder('5', true), folder('9')], '9').map((item) => item.id)).toEqual([
      '5',
    ])
  })
})
