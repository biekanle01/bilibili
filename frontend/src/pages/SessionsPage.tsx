import { useEffect } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router-dom'
import { AlertCircle, LogOut, Monitor, RotateCcw, ShieldOff } from 'lucide-react'
import {
  listSessions,
  revokeAllSessions,
  revokeOtherSessions,
  revokeSession,
} from '@/lib/account-api'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { formatDateTime } from '@/lib/format'

const SESSIONS_QUERY_KEY = ['sessions'] as const

export default function SessionsPage() {
  const { status, logout } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const sessions = useQuery({
    queryKey: SESSIONS_QUERY_KEY,
    queryFn: listSessions,
    enabled: status === 'AUTHENTICATED',
  })

  useEffect(() => {
    if (status === 'ANONYMOUS') {
      navigate('/login?redirect=%2Fsettings%2Fsessions', { replace: true })
    }
  }, [status, navigate])

  const refreshList = () => queryClient.invalidateQueries({ queryKey: SESSIONS_QUERY_KEY })

  const revokeOne = useMutation({
    mutationFn: revokeSession,
    onSuccess: async (_data, sessionId) => {
      const current = sessions.data?.find((item) => item.sessionId === sessionId)?.current
      await refreshList()
      if (current) {
        logout()
        navigate('/login', { replace: true })
      }
    },
  })

  const revokeOthers = useMutation({
    mutationFn: revokeOtherSessions,
    onSuccess: () => void refreshList(),
  })

  const revokeAll = useMutation({
    mutationFn: revokeAllSessions,
    onSuccess: () => {
      logout()
      navigate('/login', { replace: true })
    },
  })

  if (status !== 'AUTHENTICATED' || sessions.isPending) {
    return (
      <div className="mx-auto w-full max-w-[900px] flex flex-col gap-3">
        <Skeleton className="h-7 w-40" />
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-24 w-full" />
      </div>
    )
  }

  if (sessions.isError) {
    return (
      <div className="mx-auto w-full max-w-[900px]">
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>登录设备加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{sessions.error instanceof ApiError ? sessions.error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void sessions.refetch()}>
              <RotateCcw /> 重试
            </Button>
          </AlertDescription>
        </Alert>
      </div>
    )
  }

  const items = sessions.data ?? []
  const others = items.filter((item) => !item.current).length
  const mutationError = revokeOne.error ?? revokeOthers.error ?? revokeAll.error

  return (
    <div className="mx-auto w-full max-w-[900px] flex flex-col gap-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">登录设备管理</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            查看当前账号的登录设备，并退出不再使用的会话。
          </p>
        </div>
        <Button asChild variant="outline" size="sm">
          <Link to="/profile">返回个人资料</Link>
        </Button>
      </div>

      {mutationError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>操作失败</AlertTitle>
          <AlertDescription>
            {mutationError instanceof ApiError ? mutationError.message : '网络异常，请稍后重试'}
          </AlertDescription>
        </Alert>
      ) : null}

      <div className="flex flex-wrap gap-2">
        <Button
          variant="outline"
          size="sm"
          disabled={others === 0 || revokeOthers.isPending}
          onClick={() => revokeOthers.mutate()}
        >
          <ShieldOff data-icon="inline-start" /> 退出其他设备
        </Button>
        <Button
          variant="outline"
          size="sm"
          disabled={items.length === 0 || revokeAll.isPending}
          onClick={() => revokeAll.mutate()}
        >
          <LogOut data-icon="inline-start" /> 退出全部设备
        </Button>
      </div>

      <div className="flex flex-col gap-3">
        {items.map((session) => (
          <div key={session.sessionId} className="border border-border p-4">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div className="flex min-w-0 items-start gap-3">
                <Monitor className="mt-0.5 shrink-0 text-muted-foreground" aria-hidden="true" />
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="truncate text-sm font-medium">
                      {session.deviceName || '未知设备'}
                    </span>
                    {session.current ? <Badge variant="secondary">当前设备</Badge> : null}
                  </div>
                  <p className="mt-1 text-xs text-muted-foreground">
                    {[session.os, session.browser].filter(Boolean).join(' · ') || '设备信息未知'}
                    {session.ipAddress ? ` · IP ${session.ipAddress}` : ''}
                  </p>
                  <p className="mt-1 text-xs text-muted-foreground">
                    登录时间：{formatDateTime(session.loginAt)} · 最后活跃：
                    {formatDateTime(session.lastActiveAt)}
                  </p>
                </div>
              </div>
              <Button
                variant="outline"
                size="sm"
                disabled={revokeOne.isPending}
                onClick={() => revokeOne.mutate(session.sessionId)}
              >
                {session.current ? '退出当前设备' : '退出该设备'}
              </Button>
            </div>
          </div>
        ))}
        {items.length === 0 ? (
          <p className="border border-border p-4 text-sm text-muted-foreground">暂无有效登录设备。</p>
        ) : null}
      </div>
    </div>
  )
}
