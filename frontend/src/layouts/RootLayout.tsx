import { Link, Outlet, useLocation } from 'react-router-dom'
import { ChevronDown } from 'lucide-react'
import NotificationBell from '@/components/layout/NotificationBell'
import SearchBar from '@/components/layout/SearchBar'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import { isAdminUser } from '@/lib/admin-role'
import { safeUrl } from '@/lib/safe-url'

export default function RootLayout() {
  const location = useLocation()
  const { status, user, logout } = useAuth()
  const loginPath = `/login?redirect=${encodeURIComponent(location.pathname + location.search)}`

  return (
    <div className="flex min-h-screen flex-col bg-background text-foreground">
      <header className="sticky top-0 z-10 border-b border-border bg-background/95 backdrop-blur">
        <div className="mx-auto flex h-14 w-full max-w-[1400px] items-center gap-3 px-4 lg:px-6">
          <Link to="/" className="flex items-center gap-2">
            <span className="flex h-8 w-8 items-center justify-center bg-primary text-lg font-bold text-primary-foreground">
              B
            </span>
            <span className="text-lg font-semibold tracking-wide">哔哩哔哩</span>
          </Link>
          <span className="hidden text-xs text-muted-foreground md:inline">视频浏览与播放 · MVP</span>

          <div className="ml-auto flex items-center gap-2 sm:gap-3">
            <SearchBar />
            {status === 'RESTORING' ? (
              <div className="h-8 w-28 animate-pulse bg-muted" aria-hidden="true" />
            ) : null}

            {status === 'ANONYMOUS' ? (
              <Button asChild variant="outline" size="sm">
                <Link to={loginPath}>登录 / 注册</Link>
              </Button>
            ) : null}

            <NotificationBell />

            {status === 'AUTHENTICATED' && user ? (
              <details className="relative">
                <summary className="flex cursor-pointer list-none items-center gap-2 [&::-webkit-details-marker]:hidden">
                  <Link
                    to="/profile"
                    className="flex min-w-0 items-center gap-2"
                    title="个人资料"
                    onClick={(event) => event.stopPropagation()}
                  >
                    {safeUrl(user.avatarUrl) ? (
                      <img
                        src={safeUrl(user.avatarUrl)}
                        alt={user.nickname}
                        className="h-8 w-8 shrink-0 object-cover"
                      />
                    ) : (
                      <span className="flex h-8 w-8 shrink-0 items-center justify-center bg-secondary text-sm font-semibold text-secondary-foreground">
                        {Array.from(user.nickname)[0]?.toUpperCase() ?? ''}
                      </span>
                    )}
                    <span className="max-w-32 truncate text-sm">{user.nickname}</span>
                  </Link>
                  <ChevronDown className="h-3.5 w-3.5 shrink-0 text-muted-foreground" aria-hidden="true" />
                </summary>
                <div className="absolute top-full right-0 z-20 mt-2 w-32 border border-border bg-popover p-1">
                  <Link
                    to={`/space/${user.id}`}
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    我的主页
                  </Link>
                  <Link
                    to="/upload"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    投稿
                  </Link>
                  <Link
                    to="/submissions"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    我的投稿
                  </Link>
                  <Link
                    to="/following"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    我的关注
                  </Link>
                  <Link
                    to="/followers"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    我的粉丝
                  </Link>
                  <Link
                    to="/blocked"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    我的黑名单
                  </Link>
                  <Link
                    to="/muted"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    我的屏蔽
                  </Link>
                  <Link
                    to="/notifications"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    站内通知
                  </Link>
                  <Link
                    to="/settings/sessions"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    登录设备
                  </Link>
                  <Link
                    to="/favorites"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    我的收藏
                  </Link>
                  <Link
                    to="/history"
                    className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                  >
                    观看历史
                  </Link>
                  {isAdminUser(user) ? (
                    <Link
                      to="/admin"
                      className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                    >
                      管理后台
                    </Link>
                  ) : null}
                  {isAdminUser(user) ? (
                    <Link
                      to="/admin/users"
                      className="block w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                    >
                      用户管理
                    </Link>
                  ) : null}
                  <button
                    type="button"
                    className="w-full px-3 py-1.5 text-left text-sm hover:bg-muted"
                    onClick={logout}
                  >
                    退出登录
                  </button>
                </div>
              </details>
            ) : null}
          </div>
        </div>
      </header>
      <main className="mx-auto w-full max-w-[1400px] flex-1 px-4 py-6 lg:px-6">
        <Outlet />
      </main>
      <footer className="border-t border-border py-6 text-center text-xs text-muted-foreground">
        复刻 B 站 MVP · 仅供学习使用
      </footer>
    </div>
  )
}
