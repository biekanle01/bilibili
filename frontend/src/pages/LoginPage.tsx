import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { AlertCircle } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { safeRedirect } from '@/lib/auth-redirect'
import {
  validateConfirmPassword,
  validateNickname,
  validatePassword,
  validateUsername,
} from '@/lib/auth-validation'

type Mode = 'login' | 'register'

type FieldErrors = Partial<Record<'username' | 'password' | 'confirmPassword' | 'nickname', string>>

const inputClassName =
  'h-9 w-full border border-border bg-background px-3 text-sm outline-none focus:border-ring'
const labelClassName = 'text-sm font-medium'

export default function LoginPage() {
  const { status, login, register } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const requestedRedirect = safeRedirect(searchParams.get('redirect'))
  const redirect = requestedRedirect.startsWith('/login') ? '/' : requestedRedirect

  const [mode, setMode] = useState<Mode>('login')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [nickname, setNickname] = useState('')
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    if (status === 'AUTHENTICATED') {
      navigate(redirect, { replace: true })
    }
  }, [status, redirect, navigate])

  const switchMode = (next: Mode) => {
    setMode(next)
    setFieldErrors({})
    setFormError(null)
    setPassword('')
    setConfirmPassword('')
  }

  const validate = (): boolean => {
    const errors: FieldErrors = {}
    const usernameError = validateUsername(username)
    if (usernameError) {
      errors.username = usernameError
    }
    const passwordError = validatePassword(password)
    if (passwordError) {
      errors.password = passwordError
    }
    if (mode === 'register') {
      const confirmError = validateConfirmPassword(password, confirmPassword)
      if (confirmError) {
        errors.confirmPassword = confirmError
      }
      const nicknameError = validateNickname(nickname)
      if (nicknameError) {
        errors.nickname = nicknameError
      }
    }
    setFieldErrors(errors)
    return Object.keys(errors).length === 0
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (submitting) {
      return
    }
    setFormError(null)
    if (!validate()) {
      return
    }
    setSubmitting(true)
    try {
      if (mode === 'login') {
        await login({ username: username.trim(), password })
      } else {
        const trimmedNickname = nickname.trim()
        await register({
          username: username.trim(),
          password,
          ...(trimmedNickname ? { nickname: trimmedNickname } : {}),
        })
      }
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.code === 40901) {
          setFieldErrors({ username: '用户名已存在' })
        } else if (error.code === 40101 && mode === 'login') {
          setFormError('用户名或密码错误')
        } else {
          setFormError(error.message)
        }
      } else {
        setFormError('网络异常，请稍后重试')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="mx-auto w-full max-w-sm py-8">
      <div className="border border-border">
        <div className="grid grid-cols-2 border-b border-border">
          <button
            type="button"
            className={
              mode === 'login'
                ? 'bg-primary px-4 py-2 text-sm font-medium text-primary-foreground'
                : 'bg-background px-4 py-2 text-sm text-muted-foreground hover:bg-muted'
            }
            onClick={() => switchMode('login')}
          >
            登录
          </button>
          <button
            type="button"
            className={
              mode === 'register'
                ? 'bg-primary px-4 py-2 text-sm font-medium text-primary-foreground'
                : 'bg-background px-4 py-2 text-sm text-muted-foreground hover:bg-muted'
            }
            onClick={() => switchMode('register')}
          >
            注册
          </button>
        </div>

        <form className="space-y-4 p-6" onSubmit={handleSubmit} noValidate>
          {formError ? (
            <Alert variant="destructive">
              <AlertCircle />
              <AlertTitle>{mode === 'login' ? '登录失败' : '注册失败'}</AlertTitle>
              <AlertDescription>{formError}</AlertDescription>
            </Alert>
          ) : null}

          <div className="space-y-1">
            <label className={labelClassName} htmlFor="username">
              用户名
            </label>
            <input
              id="username"
              className={inputClassName}
              value={username}
              autoComplete="username"
              placeholder="4–20 位，字母开头"
              onChange={(event) => setUsername(event.target.value)}
            />
            {fieldErrors.username ? (
              <p className="text-xs text-destructive">{fieldErrors.username}</p>
            ) : null}
          </div>

          <div className="space-y-1">
            <label className={labelClassName} htmlFor="password">
              密码
            </label>
            <input
              id="password"
              type="password"
              className={inputClassName}
              value={password}
              autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
              placeholder="8–32 位，含字母和数字"
              onChange={(event) => setPassword(event.target.value)}
            />
            {fieldErrors.password ? (
              <p className="text-xs text-destructive">{fieldErrors.password}</p>
            ) : null}
          </div>

          {mode === 'register' ? (
            <>
              <div className="space-y-1">
                <label className={labelClassName} htmlFor="confirmPassword">
                  确认密码
                </label>
                <input
                  id="confirmPassword"
                  type="password"
                  className={inputClassName}
                  value={confirmPassword}
                  autoComplete="new-password"
                  onChange={(event) => setConfirmPassword(event.target.value)}
                />
                {fieldErrors.confirmPassword ? (
                  <p className="text-xs text-destructive">{fieldErrors.confirmPassword}</p>
                ) : null}
              </div>

              <div className="space-y-1">
                <label className={labelClassName} htmlFor="nickname">
                  昵称（选填）
                </label>
                <input
                  id="nickname"
                  className={inputClassName}
                  value={nickname}
                  placeholder="默认使用用户名"
                  onChange={(event) => setNickname(event.target.value)}
                />
                {fieldErrors.nickname ? (
                  <p className="text-xs text-destructive">{fieldErrors.nickname}</p>
                ) : null}
              </div>
            </>
          ) : null}

          <Button type="submit" className="w-full" disabled={submitting}>
            {submitting ? (mode === 'login' ? '登录中…' : '注册中…') : mode === 'login' ? '登录' : '注册'}
          </Button>
        </form>
      </div>

      <div className="mt-4 flex items-center justify-center gap-4 text-sm">
        <Link className="text-muted-foreground underline-offset-4 hover:underline" to="/">
          返回首页
        </Link>
        <Link className="text-muted-foreground underline-offset-4 hover:underline" to="/password-reset">
          忘记密码
        </Link>
      </div>
    </div>
  )
}
