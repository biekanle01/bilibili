import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { AlertCircle } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { confirmPasswordReset, requestPasswordReset } from '@/lib/account-api'
import { ApiError } from '@/lib/axios'
import { validatePassword } from '@/lib/auth-validation'

const inputClassName =
  'h-11 w-full border border-border bg-background px-3 text-sm outline-none focus:border-ring md:h-9'
const labelClassName = 'text-sm font-medium'

/**
 * 密码找回：先申请一次性凭证，再使用凭证设置新密码。
 * 系统未配置发送渠道时会明确提示，不伪造发送成功。
 */
export default function PasswordResetPage() {
  const navigate = useNavigate()
  const [username, setUsername] = useState('')
  const [requested, setRequested] = useState(false)
  const [deliveryAvailable, setDeliveryAvailable] = useState(false)
  const [token, setToken] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const handleRequest = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (submitting) {
      return
    }
    setError(null)
    setNotice(null)
    setSubmitting(true)
    try {
      const result = await requestPasswordReset(username.trim())
      setRequested(true)
      setDeliveryAvailable(result.deliveryAvailable)
      setNotice(
        result.deliveryAvailable
          ? '如果该账号存在，重置凭证已发送，请查收。'
          : '当前系统尚未配置密码找回发送渠道，请联系管理员处理。',
      )
    } catch (requestError) {
      if (requestError instanceof ApiError && requestError.status === 429) {
        setError('请求过于频繁，请稍后再试')
      } else {
        setError(requestError instanceof ApiError ? requestError.message : '网络异常，请稍后重试')
      }
    } finally {
      setSubmitting(false)
    }
  }

  const handleConfirm = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (submitting) {
      return
    }
    setError(null)
    const passwordError = validatePassword(newPassword)
    if (passwordError) {
      setError(passwordError)
      return
    }
    setSubmitting(true)
    try {
      await confirmPasswordReset(token.trim(), newPassword)
      navigate('/login', { replace: true })
    } catch (confirmError) {
      if (confirmError instanceof ApiError) {
        setError(
          confirmError.code === 40006
            ? '重置凭证无效或已过期，请重新申请'
            : confirmError.status === 429
              ? '尝试过于频繁，请稍后再试'
              : confirmError.message,
        )
      } else {
        setError('网络异常，请稍后重试')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="mx-auto flex w-full max-w-sm flex-col gap-4 py-8">
      <div>
        <h1 className="text-xl font-semibold">密码找回</h1>
        <p className="mt-1 text-sm text-muted-foreground">
          通过账号提交找回申请，并使用一次性凭证设置新密码。
        </p>
      </div>

      {error ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>操作失败</AlertTitle>
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      ) : null}
      {notice ? (
        <Alert>
          <AlertTitle>提示</AlertTitle>
          <AlertDescription>{notice}</AlertDescription>
        </Alert>
      ) : null}

      <form className="flex flex-col gap-4 border border-border p-6" onSubmit={handleRequest} noValidate>
        <div className="flex flex-col gap-1">
          <label className={labelClassName} htmlFor="resetUsername">
            用户名
          </label>
          <input
            id="resetUsername"
            className={inputClassName}
            value={username}
            autoComplete="username"
            onChange={(event) => setUsername(event.target.value)}
          />
        </div>
        <Button type="submit" disabled={submitting || !username.trim()}>
          {submitting ? '提交中…' : '申请重置凭证'}
        </Button>
      </form>

      {requested && deliveryAvailable ? (
        <form className="flex flex-col gap-4 border border-border p-6" onSubmit={handleConfirm} noValidate>
          <div className="flex flex-col gap-1">
            <label className={labelClassName} htmlFor="resetToken">
              重置凭证
            </label>
            <input
              id="resetToken"
              className={inputClassName}
              value={token}
              autoComplete="one-time-code"
              onChange={(event) => setToken(event.target.value)}
            />
          </div>
          <div className="flex flex-col gap-1">
            <label className={labelClassName} htmlFor="resetNewPassword">
              新密码
            </label>
            <input
              id="resetNewPassword"
              type="password"
              className={inputClassName}
              autoComplete="new-password"
              placeholder="8–32 位，含字母和数字"
              value={newPassword}
              onChange={(event) => setNewPassword(event.target.value)}
            />
          </div>
          <Button type="submit" disabled={submitting || !token.trim() || !newPassword}>
            {submitting ? '提交中…' : '重置密码'}
          </Button>
        </form>
      ) : null}

      <div className="text-center text-sm">
        <Link className="text-muted-foreground underline-offset-4 hover:underline" to="/login">
          返回登录
        </Link>
      </div>
    </div>
  )
}
