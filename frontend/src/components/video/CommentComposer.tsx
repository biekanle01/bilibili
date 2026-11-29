import { useEffect, useRef, useState } from 'react'
import { LoaderCircle } from 'lucide-react'
import { useSearchMentionUsers } from '@/api/generated/user/user'
import UserAvatar from '@/components/user/UserAvatar'
import { cn } from '@/lib/utils'
import {
  findMentionTrigger,
  insertMention,
  mergeMention,
  pruneMentions,
  type MentionTrigger,
  type SelectedMention,
} from '@/lib/comment-mentions'

const MAX_MENTION_RESULTS = 5
const SEARCH_DEBOUNCE_MS = 250

interface CommentComposerProps {
  value: string
  mentions: SelectedMention[]
  onChange: (value: string) => void
  onMentionsChange: (mentions: SelectedMention[]) => void
  placeholder: string
  maxLength: number
  disabled?: boolean
  autoFocus?: boolean
}

/**
 * 评论输入框：输入 @ 后搜索用户，选中后插入 @昵称 并维护可靠的提及列表。
 */
export default function CommentComposer({
  value,
  mentions,
  onChange,
  onMentionsChange,
  placeholder,
  maxLength,
  disabled = false,
  autoFocus = false,
}: CommentComposerProps) {
  const textareaRef = useRef<HTMLTextAreaElement | null>(null)
  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const [trigger, setTrigger] = useState<MentionTrigger | null>(null)
  const [keyword, setKeyword] = useState('')
  const [activeIndex, setActiveIndex] = useState(0)

  useEffect(
    () => () => {
      if (debounceRef.current) {
        clearTimeout(debounceRef.current)
      }
    },
    [],
  )

  const open = trigger !== null && keyword.trim().length > 0
  const searchQuery = useSearchMentionUsers(
    { keyword, limit: MAX_MENTION_RESULTS },
    { query: { enabled: open, staleTime: 10_000 } },
  )
  const users = searchQuery.data ?? []
  const visible = open && !disabled

  const resetTrigger = () => {
    setTrigger(null)
    setKeyword('')
    setActiveIndex(0)
    if (debounceRef.current) {
      clearTimeout(debounceRef.current)
      debounceRef.current = null
    }
  }

  const handleChange = (nextValue: string, cursor: number) => {
    onChange(nextValue)
    onMentionsChange(pruneMentions(mentions, nextValue))
    const found = findMentionTrigger(nextValue, cursor)
    if (!found) {
      resetTrigger()
      return
    }
    setTrigger(found)
    setActiveIndex(0)
    if (debounceRef.current) {
      clearTimeout(debounceRef.current)
    }
    debounceRef.current = setTimeout(() => setKeyword(found.keyword), SEARCH_DEBOUNCE_MS)
  }

  const selectUser = (user: { id?: string; nickname?: string }) => {
    if (!trigger || !user.id || !user.nickname) {
      return
    }
    const cursor = textareaRef.current?.selectionStart ?? value.length
    const inserted = insertMention(value, trigger.start, cursor, user.nickname)
    onChange(inserted.value)
    onMentionsChange(mergeMention(mentions, { id: user.id, nickname: user.nickname }))
    resetTrigger()
    requestAnimationFrame(() => {
      const textarea = textareaRef.current
      if (textarea) {
        textarea.focus()
        textarea.setSelectionRange(inserted.cursor, inserted.cursor)
      }
    })
  }

  const handleKeyDown = (event: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (!visible) {
      return
    }
    if (event.key === 'Escape') {
      event.preventDefault()
      resetTrigger()
      return
    }
    if (users.length === 0) {
      return
    }
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setActiveIndex((index) => (index + 1) % users.length)
      return
    }
    if (event.key === 'ArrowUp') {
      event.preventDefault()
      setActiveIndex((index) => (index - 1 + users.length) % users.length)
      return
    }
    if (event.key === 'Enter') {
      event.preventDefault()
      selectUser(users[Math.min(activeIndex, users.length - 1)])
    }
  }

  return (
    <div className="relative">
      <textarea
        ref={textareaRef}
        className="h-24 w-full resize-none border border-border bg-background p-3 text-sm outline-none focus:border-ring"
        value={value}
        maxLength={maxLength}
        placeholder={placeholder}
        autoFocus={autoFocus}
        disabled={disabled}
        onChange={(event) =>
          handleChange(event.target.value, event.target.selectionStart ?? event.target.value.length)
        }
        onKeyDown={handleKeyDown}
      />

      {visible ? (
        <div className="absolute inset-x-0 top-full z-20 mt-1 max-h-64 overflow-y-auto border border-border bg-popover p-1 shadow-md">
          {searchQuery.isFetching ? (
            <div className="flex items-center gap-2 px-2 py-2 text-xs text-muted-foreground">
              <LoaderCircle className="size-3.5 animate-spin" />
              搜索中…
            </div>
          ) : null}
          {searchQuery.isError && !searchQuery.isFetching ? (
            <p className="px-2 py-2 text-xs text-destructive">搜索失败，请稍后重试</p>
          ) : null}
          {!searchQuery.isFetching && !searchQuery.isError && users.length === 0 ? (
            <p className="px-2 py-2 text-xs text-muted-foreground">没有找到匹配的用户</p>
          ) : null}
          {users.map((user, index) => (
            <button
              key={user.id}
              type="button"
              className={cn(
                'flex w-full items-center gap-2 px-2 py-1.5 text-left text-sm',
                index === activeIndex ? 'bg-muted' : 'hover:bg-muted',
              )}
              onMouseDown={(event) => event.preventDefault()}
              onClick={() => selectUser(user)}
            >
              <UserAvatar src={user.avatarUrl} nickname={user.nickname} size="sm" />
              <span className="min-w-0 flex-1 truncate">{user.nickname}</span>
            </button>
          ))}
        </div>
      ) : null}
    </div>
  )
}
