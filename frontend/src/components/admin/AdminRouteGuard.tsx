import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { ShieldAlert } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Skeleton } from '@/components/ui/skeleton'
import { useAuth } from '@/contexts/AuthContext'
import { isAdminUser } from '@/lib/admin-report-state'

/**
 * 管理页面前端守卫：仅负责隐藏入口与阻止误入，最终权限以后端校验为准。
 */
export default function AdminRouteGuard() {
  const { status, user } = useAuth()
  const location = useLocation()

  if (status === 'RESTORING') {
    return (
      <div className="flex flex-col gap-4">
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-40 w-full" />
      </div>
    )
  }

  if (status === 'ANONYMOUS') {
    const redirect = encodeURIComponent(location.pathname + location.search)
    return <Navigate to={`/login?redirect=${redirect}`} replace />
  }

  if (!isAdminUser(user)) {
    return (
      <Alert variant="destructive">
        <ShieldAlert />
        <AlertTitle>无权访问</AlertTitle>
        <AlertDescription>该页面仅对管理员开放，请使用管理员账号登录。</AlertDescription>
      </Alert>
    )
  }

  return <Outlet />
}
