export interface SelectedMention {
  id: string
  nickname: string
}

export interface MentionTrigger {
  start: number
  keyword: string
}

export interface CommentSegment {
  text: string
  userId?: string
  nickname?: string
}

function isBoundary(char: string | undefined): boolean {
  return char === undefined || /\s/.test(char)
}

/**
 * 查找光标前的 @ 触发片段：@ 位于开头或空白之后，且到光标之间没有空白。
 */
export function findMentionTrigger(value: string, cursor: number): MentionTrigger | null {
  const position = Math.max(0, Math.min(cursor, value.length))
  for (let index = position - 1; index >= 0; index -= 1) {
    const char = value[index]
    if (/\s/.test(char)) {
      return null
    }
    if (char === '@') {
      if (!isBoundary(value[index - 1])) {
        return null
      }
      return { start: index, keyword: value.slice(index + 1, position) }
    }
  }
  return null
}

/**
 * 用选中的用户替换 @关键词，返回新内容与光标位置。
 */
export function insertMention(
  value: string,
  start: number,
  cursor: number,
  nickname: string,
): { value: string; cursor: number } {
  const before = value.slice(0, start)
  const after = value.slice(cursor)
  const inserted = `@${nickname} `
  return {
    value: `${before}${inserted}${after}`,
    cursor: before.length + inserted.length,
  }
}

/**
 * 用户在正文中删除 @昵称 后，同步移除提及关系。
 */
export function pruneMentions(
  mentions: SelectedMention[],
  content: string,
): SelectedMention[] {
  return mentions.filter((mention) => content.includes(`@${mention.nickname}`))
}

/**
 * 按昵称去重，保留首次选择顺序。
 */
export function mergeMention(
  mentions: SelectedMention[],
  mention: SelectedMention,
): SelectedMention[] {
  if (mentions.some((item) => item.id === mention.id)) {
    return mentions
  }
  return [...mentions, mention]
}

export function mentionUserIds(mentions: SelectedMention[]): number[] {
  return mentions
    .map((mention) => Number(mention.id))
    .filter((id) => Number.isInteger(id) && id > 0)
}

/**
 * 将正文拆成普通文本与 @ 用户片段；只在开头或空白后的 @ 生效。
 * 昵称按长度倒序匹配，避免短昵称抢占长昵称前缀。
 */
export function buildCommentSegments(
  content: string,
  mentions: SelectedMention[],
): CommentSegment[] {
  if (!content) {
    return []
  }
  const ordered = [...mentions]
    .filter((mention) => mention.nickname)
    .sort((left, right) => right.nickname.length - left.nickname.length)
  const segments: CommentSegment[] = []
  let plain = ''
  let index = 0

  while (index < content.length) {
    if (content[index] === '@' && isBoundary(content[index - 1])) {
      const matched = ordered.find((mention) =>
        content.startsWith(`@${mention.nickname}`, index),
      )
      if (matched) {
        if (plain) {
          segments.push({ text: plain })
          plain = ''
        }
        const text = `@${matched.nickname}`
        segments.push({ text, userId: matched.id, nickname: matched.nickname })
        index += text.length
        continue
      }
    }
    plain += content[index]
    index += 1
  }

  if (plain) {
    segments.push({ text: plain })
  }
  return segments
}
