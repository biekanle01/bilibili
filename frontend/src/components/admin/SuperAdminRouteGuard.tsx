import type { ReactNode } from 'react'
import { ShieldAlert } from 'lucide-react'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { useAuth } from '@/contexts/AuthContext'
import { isSuperAdminUser } from '@/lib/admin-role'

/**
 * 超级管理员页面守卫：未通过时展示无权限提示，后端接口仍独立校验。
 */
export default function SuperAdminRouteGuard({ children }: { children: ReactNode }) {
  const { user } = useAuth()

  if (!isSuperAdminUser(user)) {
    return (
      <Alert variant="destructive">
        <ShieldAlert />
        <AlertTitle>无权访问</AlertTitle>
        <AlertDescription>该页面仅对超级管理员开放。</AlertDescription>
      </Alert>
    )
  }

  return children
}
