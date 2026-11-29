import { useEffect, useRef } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { AlertCircle, RotateCcw } from 'lucide-react'
import { useGetUserProfile } from '@/api/generated/profile/profile'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import AvatarCard from '@/components/profile/AvatarCard'
import AvatarHistoryCard from '@/components/profile/AvatarHistoryCard'
import BioField from '@/components/profile/BioField'
import NicknameField from '@/components/profile/NicknameField'
import PasswordChangeCard from '@/components/profile/PasswordChangeCard'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { getToken } from '@/lib/auth-token'
import { formatDateTime } from '@/lib/format'

function ProfileSkeleton() {
  return (
    <div className="mx-auto w-full max-w-[1100px] space-y-6">
      <div className="space-y-2">
        <Skeleton className="h-7 w-32" />
        <Skeleton className="h-4 w-56" />
      </div>
      <div className="grid gap-6 md:grid-cols-[280px_minmax(0,1fr)] md:items-start xl:gap-8">
        <Skeleton className="aspect-square w-full max-w-[280px] md:max-w-none" />
        <div className="space-y-6">
          <Skeleton className="h-40 w-full" />
          <Skeleton className="h-40 w-full" />
        </div>
      </div>
    </div>
  )
}

const readOnlyRowClassName = 'grid gap-1 sm:grid-cols-[96px_minmax(0,1fr)] sm:gap-3'

export default function ProfilePage() {
  const { status } = useAuth()
  const navigate = useNavigate()
  const restoringSeenRef = useRef(status !== 'ANONYMOUS')
  const { data, isPending, isError, error, refetch } = useGetUserProfile({
    query: { enabled: status === 'AUTHENTICATED', staleTime: 0 },
  })

  useEffect(() => {
    if (status !== 'ANONYMOUS') {
      restoringSeenRef.current = true
      return
    }
    // AuthProvider 在挂载后的 effect 中才开始恢复登录态，
    // 有 Token 且尚未观察到 RESTORING 时不能误判为未登录。
    if (getToken() && !restoringSeenRef.current) {
      return
    }
    navigate('/login?redirect=%2Fprofile', { replace: true })
  }, [status, navigate])

  if (status === 'RESTORING' || status === 'ANONYMOUS' || isPending) {
    return <ProfileSkeleton />
  }

  if (isError || !data) {
    return (
      <div className="mx-auto w-full max-w-[1100px] space-y-4">
        <Alert variant="destructive">
          <AlertCircle />
          <AlertTitle>资料加载失败</AlertTitle>
          <AlertDescription className="flex flex-col gap-3">
            <span>{error instanceof ApiError ? error.message : '网络异常，请稍后重试'}</span>
            <Button variant="outline" size="sm" className="w-fit" onClick={() => void refetch()}>
              <RotateCcw /> 重试
            </Button>
          </AlertDescription>
        </Alert>
      </div>
    )
  }

  const editableFields = new Set(data.editableFields)
  const canEditAvatar = editableFields.has('avatarUrl')
  const canEditNickname = editableFields.has('nickname')
  const canEditBio = editableFields.has('bio')

  return (
    <div className="mx-auto w-full max-w-[1100px] space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">个人资料</h1>
          <p className="mt-1 text-sm text-muted-foreground">查看并管理你的头像、昵称与个人简介。</p>
        </div>
        <Button asChild variant="outline" size="sm">
          <Link to="/submissions">我的投稿</Link>
        </Button>
      </div>

      <div className="grid gap-6 md:grid-cols-[280px_minmax(0,1fr)] md:items-start xl:gap-8">
        <AvatarCard profile={data} editable={canEditAvatar} />

        <div className="min-w-0 space-y-6">
          <section className="border border-border p-4 md:p-6">
            <h2 className="text-base font-medium">账号信息</h2>
            <dl className="mt-4 space-y-3 text-sm">
              <div className={readOnlyRowClassName}>
                <dt className="text-muted-foreground">用户 ID</dt>
                <dd className="break-all">{data.id}</dd>
              </div>
              <div className={readOnlyRowClassName}>
                <dt className="text-muted-foreground">用户名</dt>
                <dd className="break-all">{data.username}</dd>
              </div>
              <div className={readOnlyRowClassName}>
                <dt className="text-muted-foreground">当前昵称</dt>
                <dd className="break-all">{data.nickname}</dd>
              </div>
              <div className={readOnlyRowClassName}>
                <dt className="text-muted-foreground">注册时间</dt>
                <dd>{formatDateTime(data.createdAt)}</dd>
              </div>
              <div className={readOnlyRowClassName}>
                <dt className="text-muted-foreground">最近更新</dt>
                <dd>{formatDateTime(data.updatedAt)}</dd>
              </div>
            </dl>
          </section>

          <section className="border border-border p-4 md:p-6">
            <h2 className="text-base font-medium">编辑资料</h2>
            <div className="mt-4 space-y-4">
              {canEditNickname ? (
                <NicknameField profile={data} />
              ) : (
                <div className="space-y-1">
                  <p className="text-sm font-medium">昵称</p>
                  <p className="text-sm text-muted-foreground">{data.nickname}</p>
                </div>
              )}
              {canEditBio ? (
                <BioField profile={data} />
              ) : (
                <div className="space-y-1">
                  <p className="text-sm font-medium">个人简介</p>
                  <p className="whitespace-pre-wrap break-words text-sm text-muted-foreground">
                    {data.bio?.trim() || '还没有填写个人简介'}
                  </p>
                </div>
              )}
              {!canEditAvatar ? (
                <p className="text-xs text-muted-foreground">头像暂不支持修改。</p>
              ) : null}
            </div>
          </section>
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <PasswordChangeCard />
        <section className="border border-border p-4 md:p-6">
          <h2 className="text-base font-medium">登录设备</h2>
          <p className="mt-1 text-xs text-muted-foreground">
            查看当前账号的登录设备，退出其他设备或全部设备。
          </p>
          <Button asChild variant="outline" size="sm" className="mt-4 w-fit">
            <Link to="/settings/sessions">管理登录设备</Link>
          </Button>
        </section>
      </div>

      <AvatarHistoryCard profile={data} editable={canEditAvatar} />
    </div>
  )
}
