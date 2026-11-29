import { useQuery } from '@tanstack/react-query'
import { AlertCircle, RotateCcw } from 'lucide-react'
import { listAdminAdministrators } from '@/api/admin-dashboard'
import AdminPageHeader from '@/components/admin/AdminPageHeader'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { ApiError } from '@/lib/axios'
import { adminRoleLabel } from '@/lib/admin-role'
import { formatDateTime } from '@/lib/format'

export default function AdminAdministratorsPage() {
  const { data, isPending, isError, error, refetch, isFetching } = useQuery({
    queryKey: ['admin-administrators'],
    queryFn: listAdminAdministrators,
    staleTime: 30_000,
  })

  if (isPending) {
    return (
      <div className="flex flex-col gap-5">
        <Skeleton className="h-12 w-full" />
        <Skeleton className="h-64 w-full" />
      </div>
    )
  }

  if (!data) {
    return null
  }

  return (
    <div className="flex flex-col gap-5">
      <AdminPageHeader
        title="管理员管理"
        description="仅超级管理员可见的只读账号列表，新增与权限调整将在后续版本开放"
        actions={
          <Button variant="outline" size="sm" onClick={() => void refetch()} disabled={isFetching}>
            <RotateCcw data-icon="inline-start" />
            {isFetching ? '刷新中' : '刷新'}
          </Button>
        }
      />

      <Alert>
        <AlertTitle>只读视图</AlertTitle>
        <AlertDescription>
          本阶段不提供管理员注册、提权或降权操作；账号角色由服务端可信流程维护。
        </AlertDescription>
      </Alert>

      {isError ? (
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>管理员列表加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw data-icon="inline-start" />
              重试
            </Button>
          </AlertDescription>
        </Alert>
      ) : null}

      {!isError && data.length === 0 ? (
        <Alert>
          <AlertTitle>暂无管理员账号</AlertTitle>
          <AlertDescription>当前数据库中还没有 ADMIN 或 SUPER_ADMIN 账号。</AlertDescription>
        </Alert>
      ) : null}

      {!isError && data.length > 0 ? (
        <Card>
          <CardContent>
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>账号</TableHead>
                  <TableHead>昵称</TableHead>
                  <TableHead>角色</TableHead>
                  <TableHead>创建时间</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {data.map((account) => (
                  <TableRow key={account.id}>
                    <TableCell className="font-medium">{account.username}</TableCell>
                    <TableCell>{account.nickname}</TableCell>
                    <TableCell>
                      <Badge variant={account.role === 'SUPER_ADMIN' ? 'default' : 'secondary'}>
                        {adminRoleLabel(account.role)}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-muted-foreground">
                      {formatDateTime(account.createdAt)}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </CardContent>
        </Card>
      ) : null}
    </div>
  )
}
