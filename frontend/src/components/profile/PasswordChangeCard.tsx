import { useState, type FormEvent } from 'react'
import { AlertCircle, KeyRound } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import { changePassword } from '@/lib/account-api'
import { ApiError } from '@/lib/axios'
import { validateConfirmPassword, validatePassword } from '@/lib/auth-validation'

const inputClassName =
  'h-11 w-full border border-border bg-background px-3 text-sm outline-none focus:border-ring md:h-9'
const labelClassName = 'text-sm font-medium'

/**
 * 修改密码：成功后服务端撤销全部旧会话并重新签发当前设备令牌。
 */
export default function PasswordChangeCard() {
  const { applySession } = useAuth()
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (submitting) {
      return
    }
    setError(null)
    setNotice(null)

    const passwordError = validatePassword(newPassword)
    if (passwordError) {
      setError(passwordError)
      return
    }
    const confirmError = validateConfirmPassword(newPassword, confirmPassword)
    if (confirmError) {
      setError(confirmError)
      return
    }
    if (!currentPassword) {
      setError('请输入当前密码')
      return
    }

    setSubmitting(true)
    try {
      const tokens = await changePassword({ currentPassword, newPassword })
      applySession(tokens)
      setCurrentPassword('')
      setNewPassword('')
      setConfirmPassword('')
      setNotice('密码已修改，其他设备的登录状态已失效')
    } catch (submitError) {
      if (submitError instanceof ApiError) {
        setError(
          submitError.code === 40005
            ? '当前密码不正确'
            : submitError.code === 40101
              ? '登录状态已失效，请重新登录'
              : submitError.message,
        )
      } else {
        setError('网络异常，请稍后重试')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="border border-border p-4 md:p-6">
      <div className="flex items-center gap-2">
        <KeyRound className="text-muted-foreground" aria-hidden="true" />
        <h2 className="text-base font-medium">修改密码</h2>
      </div>
      <p className="mt-1 text-xs text-muted-foreground">
        修改成功后，其他设备会被强制退出，当前设备会重新建立登录状态。
      </p>

      <form className="mt-4 flex flex-col gap-4" onSubmit={handleSubmit} noValidate>
        {error ? (
          <Alert variant="destructive">
            <AlertCircle />
            <AlertTitle>修改失败</AlertTitle>
            <AlertDescription>{error}</AlertDescription>
          </Alert>
        ) : null}
        {notice ? (
          <Alert>
            <AlertTitle>修改成功</AlertTitle>
            <AlertDescription>{notice}</AlertDescription>
          </Alert>
        ) : null}

        <div className="flex flex-col gap-1">
          <label className={labelClassName} htmlFor="currentPassword">
            当前密码
          </label>
          <input
            id="currentPassword"
            type="password"
            className={inputClassName}
            autoComplete="current-password"
            value={currentPassword}
            onChange={(event) => setCurrentPassword(event.target.value)}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label className={labelClassName} htmlFor="newPassword">
            新密码
          </label>
          <input
            id="newPassword"
            type="password"
            className={inputClassName}
            autoComplete="new-password"
            placeholder="8–32 位，含字母和数字"
            value={newPassword}
            onChange={(event) => setNewPassword(event.target.value)}
          />
        </div>
        <div className="flex flex-col gap-1">
          <label className={labelClassName} htmlFor="confirmNewPassword">
            确认新密码
          </label>
          <input
            id="confirmNewPassword"
            type="password"
            className={inputClassName}
            autoComplete="new-password"
            value={confirmPassword}
            onChange={(event) => setConfirmPassword(event.target.value)}
          />
        </div>
        <Button type="submit" className="w-fit" disabled={submitting}>
          {submitting ? '保存中…' : '保存新密码'}
        </Button>
      </form>
    </section>
  )
}
