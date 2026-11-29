import { useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { cn } from 'cn'
import {
  getGetUserProfileQueryKey,
  getUserProfile,
  updateUserProfile,
} from '@/api/generated/profile/profile'
import type { UserProfileVO } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { Textarea } from '@/components/ui/textarea'
import { BIO_MAX_LENGTH, mapBioSaveError, shouldSaveBio, validateBioInput } from '@/lib/profile-bio'
import { countCodePoints, truncateCodePoints } from '@/lib/profile-validation'

export default function BioField({ profile }: { profile: UserProfileVO }) {
  const queryClient = useQueryClient()
  const savedBio = profile.bio?.trim() ?? ''

  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState(savedBio)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  const savingRef = useRef(false)

  const startEdit = () => {
    setDraft(savedBio)
    setError(null)
    setNotice(null)
    setEditing(true)
  }

  const cancelEdit = () => {
    if (savingRef.current) {
      return
    }
    setDraft(savedBio)
    setError(null)
    setEditing(false)
  }

  const handleSave = async () => {
    if (savingRef.current) {
      return
    }
    const validation = validateBioInput(draft)
    if (!validation.valid) {
      setError(validation.error)
      return
    }
    if (!shouldSaveBio(validation.trimmed, profile.bio)) {
      setDraft(validation.trimmed)
      setEditing(false)
      return
    }

    savingRef.current = true
    setSaving(true)
    setError(null)
    setNotice(null)
    try {
      const result = await updateUserProfile({
        nickname: profile.nickname,
        version: profile.version,
        bio: validation.trimmed,
      })
      queryClient.setQueryData(getGetUserProfileQueryKey(), result)
      setEditing(false)
      setDraft(result.bio?.trim() ?? '')
      setNotice('个人简介已保存')
    } catch (saveError) {
      const failure = mapBioSaveError(saveError)
      if (failure.conflict) {
        try {
          const fresh = await getUserProfile()
          queryClient.setQueryData(getGetUserProfileQueryKey(), fresh)
        } catch {
          // 刷新失败时保留用户输入与错误提示，由用户重试。
        }
      }
      // 保存失败保留输入与编辑态。
      setError(failure.message)
    } finally {
      savingRef.current = false
      setSaving(false)
    }
  }

  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-center justify-between gap-2">
        <label className="text-sm font-medium" htmlFor="bio">
          个人简介
        </label>
        {editing ? null : (
          <Button variant="ghost" size="sm" onClick={startEdit}>
            编辑
          </Button>
        )}
      </div>

      {editing ? (
        <div className="flex flex-col gap-2">
          <Textarea
            id="bio"
            className="min-h-24 resize-y"
            value={draft}
            aria-invalid={error !== null}
            onChange={(event) => setDraft(truncateCodePoints(event.target.value, BIO_MAX_LENGTH))}
          />
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className={cn(error ? 'text-destructive' : 'text-muted-foreground')}>
              {error ?? '最多 200 个字符，留空可清空简介'}
            </span>
            <span className="tabular-nums text-muted-foreground">
              {countCodePoints(draft)}/{BIO_MAX_LENGTH}
            </span>
          </div>
          <div className="flex gap-2">
            <Button
              size="lg"
              className="h-11 md:h-9"
              onClick={() => void handleSave()}
              disabled={saving}
            >
              {saving ? '保存中…' : '保存'}
            </Button>
            <Button
              variant="outline"
              size="lg"
              className="h-11 md:h-9"
              onClick={cancelEdit}
              disabled={saving}
            >
              取消
            </Button>
          </div>
        </div>
      ) : (
        <div className="flex flex-col gap-1">
          <p
            className={cn(
              'whitespace-pre-wrap break-words text-sm',
              savedBio ? undefined : 'text-muted-foreground',
            )}
          >
            {savedBio || '还没有填写个人简介'}
          </p>
          {notice ? <p className="text-xs text-muted-foreground">{notice}</p> : null}
        </div>
      )}
    </div>
  )
}
