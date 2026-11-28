import { useCallback, useEffect, useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import {
  checkNicknameAvailability,
  getGetUserProfileQueryKey,
  getUserProfile,
  updateUserProfile,
} from '@/api/generated/profile/profile'
import type { UserProfileVO } from '@/api/generated/model'
import { useAuth } from '@/contexts/AuthContext'
import { formatDateTime } from '@/lib/format'
import {
  CHECK_DEBOUNCE_MS,
  SAVE_DEBOUNCE_MS,
  createDebouncer,
  isLatestRequest,
  mapNicknameSaveError,
  nextRequestId,
  nicknameAvailabilityMessage,
  nicknameStatusReducer,
  shouldSaveNickname,
  type Debouncer,
  type NicknameStatus,
} from '@/lib/profile-state'
import {
  NICKNAME_MAX_LENGTH,
  countCodePoints,
  truncateCodePoints,
  validateNicknameInput,
} from '@/lib/profile-validation'

type ErrorSource = 'local' | 'check' | 'save' | null

export default function NicknameField({ profile }: { profile: UserProfileVO }) {
  const { updateUser } = useAuth()
  const queryClient = useQueryClient()

  const [draft, setDraft] = useState(profile.nickname)
  const [status, setStatus] = useState<NicknameStatus>('IDLE')
  const [error, setError] = useState<string | null>(null)
  const [errorSource, setErrorSource] = useState<ErrorSource>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [retryTick, setRetryTick] = useState(0)

  const draftRef = useRef(draft)
  const savedRef = useRef(profile.nickname)
  const versionRef = useRef(profile.version)
  const savingRef = useRef(false)
  const pendingRef = useRef<string | null>(null)
  const checkSequenceRef = useRef(0)
  const saveSequenceRef = useRef(0)
  const saveDebouncerRef = useRef<Debouncer | null>(null)
  const performSaveRef = useRef<(value: string) => Promise<void>>(async () => {})

  if (saveDebouncerRef.current === null) {
    saveDebouncerRef.current = createDebouncer(SAVE_DEBOUNCE_MS)
  }

  useEffect(() => {
    draftRef.current = draft
  }, [draft])

  useEffect(() => {
    savedRef.current = profile.nickname
  }, [profile.nickname])

  useEffect(() => {
    versionRef.current = profile.version
  }, [profile.version])

  const refreshProfile = useCallback(async (): Promise<UserProfileVO | null> => {
    try {
      const fresh = await getUserProfile()
      versionRef.current = fresh.version
      queryClient.setQueryData(getGetUserProfileQueryKey(), fresh)
      updateUser({ nickname: fresh.nickname, avatarUrl: fresh.avatarUrl })
      return fresh
    } catch {
      return null
    }
  }, [queryClient, updateUser])

  const performSave = useCallback(
    async (value: string) => {
      if (savingRef.current) {
        pendingRef.current = value
        return
      }
      savingRef.current = true
      const requestId = nextRequestId(saveSequenceRef.current)
      saveSequenceRef.current = requestId
      setStatus((prev) => nicknameStatusReducer(prev, { type: 'SAVE_START' }))
      setError(null)
      setErrorSource(null)

      try {
        const result = await updateUserProfile({
          nickname: value.trim(),
          version: versionRef.current,
        })
        if (!isLatestRequest(requestId, saveSequenceRef.current)) {
          return
        }
        savedRef.current = result.nickname
        versionRef.current = result.version
        queryClient.setQueryData(getGetUserProfileQueryKey(), result)
        updateUser({ nickname: result.nickname })
        setStatus((prev) => nicknameStatusReducer(prev, { type: 'SAVE_SUCCESS' }))
        setNotice(null)
      } catch (saveError) {
        if (!isLatestRequest(requestId, saveSequenceRef.current)) {
          return
        }
        const failure = mapNicknameSaveError(saveError)
        if (failure.conflict) {
          const fresh = await refreshProfile()
          if (fresh) {
            savedRef.current = fresh.nickname
            versionRef.current = fresh.version
            setDraft(fresh.nickname)
            setStatus((prev) => nicknameStatusReducer(prev, { type: 'RESET' }))
            setError(null)
            setErrorSource(null)
            setNotice('资料已在其他页面修改，已刷新')
          } else {
            setStatus((prev) => nicknameStatusReducer(prev, { type: 'SAVE_FAILED' }))
            setError('资料已在其他页面修改，刷新失败，请重试')
            setErrorSource('save')
          }
        } else {
          setStatus((prev) => nicknameStatusReducer(prev, { type: 'SAVE_FAILED' }))
          setError(failure.message)
          setErrorSource('save')
        }
      } finally {
        savingRef.current = false
        const next = pendingRef.current
        pendingRef.current = null
        if (next !== null && shouldSaveNickname(next, savedRef.current)) {
          void performSaveRef.current(next)
        }
      }
    },
    [queryClient, refreshProfile, updateUser],
  )

  useEffect(() => {
    performSaveRef.current = performSave
  }, [performSave])

  const scheduleSave = useCallback((value: string) => {
    saveDebouncerRef.current?.schedule(() => {
      void performSaveRef.current(value)
    })
  }, [])

  useEffect(() => {
    saveDebouncerRef.current?.cancel()
    const validation = validateNicknameInput(draft)
    if (validation.error) {
      setStatus((prev) => nicknameStatusReducer(prev, { type: 'RESET' }))
      setError(validation.error)
      setErrorSource('local')
      return
    }
    if (!shouldSaveNickname(draft, savedRef.current)) {
      setStatus((prev) => nicknameStatusReducer(prev, { type: 'RESET' }))
      setError(null)
      setErrorSource(null)
      return
    }

    setStatus((prev) => nicknameStatusReducer(prev, { type: 'CHECK_START' }))
    setError(null)
    setErrorSource(null)
    setNotice(null)

    const requestId = nextRequestId(checkSequenceRef.current)
    checkSequenceRef.current = requestId
    const controller = new AbortController()
    const debouncer = createDebouncer(CHECK_DEBOUNCE_MS)
    let cancelled = false

    debouncer.schedule(() => {
      checkNicknameAvailability({ nickname: validation.trimmed }, undefined, controller.signal)
        .then((result) => {
          if (cancelled || !isLatestRequest(requestId, checkSequenceRef.current)) {
            return
          }
          if (!result.available) {
            setStatus((prev) => nicknameStatusReducer(prev, { type: 'CHECK_UNAVAILABLE' }))
            setError(nicknameAvailabilityMessage(result.reason))
            setErrorSource('check')
            return
          }
          setStatus((prev) => nicknameStatusReducer(prev, { type: 'CHECK_AVAILABLE' }))
          scheduleSave(draftRef.current)
        })
        .catch(() => {
          if (cancelled || !isLatestRequest(requestId, checkSequenceRef.current)) {
            return
          }
          setStatus((prev) => nicknameStatusReducer(prev, { type: 'CHECK_UNAVAILABLE' }))
          setError('网络异常，请稍后重试')
          setErrorSource('check')
        })
    })

    return () => {
      cancelled = true
      debouncer.cancel()
      controller.abort()
    }
  }, [draft, retryTick, scheduleSave])

  useEffect(
    () => () => {
      saveDebouncerRef.current?.cancel()
    },
    [],
  )

  const handleChange = (value: string) => {
    setDraft(truncateCodePoints(value, NICKNAME_MAX_LENGTH))
  }

  const statusText =
    status === 'CHECKING'
      ? '检测中…'
      : status === 'SAVING'
        ? '保存中…'
        : status === 'SAVED'
          ? '已保存'
          : null

  return (
    <div className="space-y-2">
      <div className="flex items-center justify-between gap-2">
        <label className="text-sm font-medium" htmlFor="nickname">
          昵称
        </label>
        <span className="text-xs text-muted-foreground tabular-nums">
          {countCodePoints(draft)}/{NICKNAME_MAX_LENGTH}
        </span>
      </div>
      <input
        id="nickname"
        className="h-11 w-full border border-border bg-background px-3 text-sm outline-none focus:border-ring md:h-9"
        value={draft}
        autoComplete="nickname"
        aria-invalid={error !== null}
        onChange={(event) => handleChange(event.target.value)}
      />
      <div className="flex min-h-5 flex-wrap items-center gap-x-2 gap-y-1 text-xs">
        {error ? (
          <span className="text-destructive">{error}</span>
        ) : statusText ? (
          <span className="text-muted-foreground">{statusText}</span>
        ) : (
          <span className="text-muted-foreground">停止输入后自动保存</span>
        )}
        {errorSource === 'save' ? (
          <button
            type="button"
            className="underline underline-offset-4 hover:text-foreground"
            onClick={() => void performSave(draftRef.current)}
          >
            重试
          </button>
        ) : null}
        {errorSource === 'check' ? (
          <button
            type="button"
            className="underline underline-offset-4 hover:text-foreground"
            onClick={() => setRetryTick((value) => value + 1)}
          >
            重新检测
          </button>
        ) : null}
      </div>
      {notice ? <p className="text-xs text-muted-foreground">{notice}</p> : null}
      <p className="text-xs text-muted-foreground">
        昵称 2–16 个字符，需唯一且不含敏感词。最后更新：{formatDateTime(profile.updatedAt)}
      </p>
    </div>
  )
}
