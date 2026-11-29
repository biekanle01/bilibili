import { describe, expect, it } from 'vitest'
import {
  buildCommentSegments,
  findMentionTrigger,
  insertMention,
  mentionUserIds,
  mergeMention,
  pruneMentions,
} from './comment-mentions'

describe('findMentionTrigger', () => {
  it('在开头或空白后的 @ 触发', () => {
    expect(findMentionTrigger('@鲍', 2)).toEqual({ start: 0, keyword: '鲍' })
    expect(findMentionTrigger('你好 @鲍', 5)).toEqual({ start: 3, keyword: '鲍' })
  })

  it('邮箱等非边界 @ 不触发', () => {
    expect(findMentionTrigger('abc@def', 7)).toBeNull()
  })

  it('关键词包含空白后不再触发', () => {
    expect(findMentionTrigger('@鲍 勃', 4)).toBeNull()
  })
})

describe('insertMention', () => {
  it('替换 @关键词并追加空格', () => {
    expect(insertMention('你好 @鲍', 3, 5, '鲍勃')).toEqual({
      value: '你好 @鲍勃 ',
      cursor: 7,
    })
  })
})

describe('pruneMentions / mergeMention', () => {
  it('删除正文中的 @昵称 后移除关系', () => {
    const mentions = [
      { id: '2', nickname: '鲍勃' },
      { id: '3', nickname: '查理' },
    ]
    expect(pruneMentions(mentions, '@鲍勃 你好')).toEqual([{ id: '2', nickname: '鲍勃' }])
  })

  it('同一用户不重复加入', () => {
    const mentions = [{ id: '2', nickname: '鲍勃' }]
    expect(mergeMention(mentions, { id: '2', nickname: '鲍勃' })).toEqual(mentions)
  })

  it('只返回合法数字 ID', () => {
    expect(
      mentionUserIds([
        { id: '2', nickname: '鲍勃' },
        { id: 'x', nickname: '无效' },
      ]),
    ).toEqual([2])
  })
})

describe('buildCommentSegments', () => {
  it('拆分多个提及并保留普通文本', () => {
    const mentions = [
      { id: '2', nickname: '鲍勃' },
      { id: '3', nickname: '查理' },
    ]
    expect(buildCommentSegments('@鲍勃 和 @查理 来看', mentions)).toEqual([
      { text: '@鲍勃', userId: '2', nickname: '鲍勃' },
      { text: ' 和 ' },
      { text: '@查理', userId: '3', nickname: '查理' },
      { text: ' 来看' },
    ])
  })

  it('没有提及关系时 @ 保持普通文本', () => {
    expect(buildCommentSegments('@鲍勃 你好', [])).toEqual([{ text: '@鲍勃 你好' }])
  })

  it('优先匹配较长昵称', () => {
    const mentions = [
      { id: '2', nickname: '鲍' },
      { id: '3', nickname: '鲍勃' },
    ]
    expect(buildCommentSegments('@鲍勃', mentions)).toEqual([
      { text: '@鲍勃', userId: '3', nickname: '鲍勃' },
    ])
  })
})
