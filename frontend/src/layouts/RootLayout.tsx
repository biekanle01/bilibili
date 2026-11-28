import { Link, Outlet, useLocation } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'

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
          <span className="text-xs text-muted-foreground">视频浏览与播放 · MVP</span>

          <div className="ml-auto flex items-center gap-3">
            {status === 'RESTORING' ? (
              <div className="h-8 w-28 animate-pulse bg-muted" aria-hidden="true" />
            ) : null}

            {status === 'ANONYMOUS' ? (
              <Button asChild variant="outline" size="sm">
                <Link to={loginPath}>登录 / 注册</Link>
              </Button>
            ) : null}

            {status === 'AUTHENTICATED' && user ? (
              <details className="relative">
                <summary className="flex cursor-pointer list-none items-center gap-2 [&::-webkit-details-marker]:hidden">
                  <span className="flex h-8 w-8 items-center justify-center bg-secondary text-sm font-semibold text-secondary-foreground">
                    {user.nickname.slice(0, 1).toUpperCase()}
                  </span>
                  <span className="max-w-32 truncate text-sm">{user.nickname}</span>
                </summary>
                <div className="absolute top-full right-0 z-20 mt-2 w-28 border border-border bg-popover p-1">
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
