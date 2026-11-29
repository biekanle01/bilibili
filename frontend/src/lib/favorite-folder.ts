import type { FavoriteFolderVO } from '@/api/generated/model'

export const FAVORITE_FOLDER_NAME_MAX = 20

export function countFolderNameChars(value: string): number {
  return Array.from(value).length
}

/** 前端即时校验，与后端 1–20 码点规则一致。 */
export function validateFavoriteFolderName(value: string): string | null {
  const name = value.trim()
  const length = countFolderNameChars(name)
  if (length < 1) {
    return '收藏夹名称不能为空'
  }
  if (length > FAVORITE_FOLDER_NAME_MAX) {
    return `收藏夹名称不能超过 ${FAVORITE_FOLDER_NAME_MAX} 个字符`
  }
  return null
}

/** 解析 URL 中的 folderId，非法值返回 null。 */
export function parseFavoriteFolderId(value: string | null): string | null {
  if (!value) {
    return null
  }
  const parsed = Number(value)
  if (!Number.isInteger(parsed) || parsed <= 0) {
    return null
  }
  return String(parsed)
}

/**
 * 解析当前选中的收藏夹：优先 URL 指定值，否则回退默认收藏夹。
 */
export function resolveSelectedFolderId(
  requested: string | null,
  folders: FavoriteFolderVO[],
): string | null {
  if (folders.length === 0) {
    return null
  }
  if (requested && folders.some((folder) => folder.id === requested)) {
    return requested
  }
  return folders.find((folder) => folder.isDefault)?.id ?? folders[0]?.id ?? null
}

/** 可供移动的目标收藏夹（排除当前收藏夹）。 */
export function movableFolders(
  folders: FavoriteFolderVO[],
  currentFolderId: string | null,
): FavoriteFolderVO[] {
  return folders.filter((folder) => folder.id !== currentFolderId)
}
