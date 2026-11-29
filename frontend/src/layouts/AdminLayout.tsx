import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import { ExternalLink, LogOut } from 'lucide-react'
import {
  Breadcrumb,
  BreadcrumbItem,
  BreadcrumbList,
  BreadcrumbPage,
  BreadcrumbSeparator,
} from '@/components/ui/breadcrumb'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import { adminRoleLabel } from '@/lib/admin-role'
import { resolveAdminPage, visibleAdminMenu } from '@/lib/admin-nav'
import { cn } from '@/lib/utils'

function isMenuActive(pathname: string, to: string): boolean {
  return to === '/admin' ? pathname === '/admin' : pathname === to || pathname.startsWith(`${to}/`)
}

export default function AdminLayout() {
  const { user, logout } = useAuth()
  const { pathname } = useLocation()
  const currentPage = resolveAdminPage(pathname)
  const menuItems = visibleAdminMenu(user?.role)

  return (
    <div className="flex min-h-screen bg-muted/30 text-foreground">
      <aside className="hidden w-64 shrink-0 border-r border-sidebar-border bg-sidebar lg:flex lg:flex-col">
        <Link to="/admin" className="flex h-14 items-center gap-2 border-b border-sidebar-border px-5">
          <span className="flex size-8 items-center justify-center bg-primary text-lg font-bold text-primary-foreground">
            B
          </span>
          <span className="flex flex-col leading-tight">
            <span className="text-sm font-semibold">哔哩哔哩</span>
            <span className="text-xs text-muted-foreground">管理后台</span>
          </span>
        </Link>

        <nav className="flex flex-1 flex-col gap-1 overflow-y-auto p-3" aria-label="管理菜单">
          {menuItems.map((item) => {
            const active = isMenuActive(pathname, item.to)
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.to === '/admin'}
                className={cn(
                  'flex items-start gap-3 px-3 py-2 text-sm transition-colors',
                  active
                    ? 'bg-sidebar-accent text-sidebar-accent-foreground'
                    : 'text-sidebar-foreground hover:bg-sidebar-accent/60',
                )}
              >
                <item.icon className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
                <span className="flex min-w-0 flex-col gap-0.5">
                  <span className="flex items-center gap-2 font-medium">
                    {item.label}
                    {item.planned ? (
                      <Badge variant="outline" className="text-[10px]">
                        待开放
                      </Badge>
                    ) : null}
                  </span>
                  <span className="truncate text-xs text-muted-foreground">{item.description}</span>
                </span>
              </NavLink>
            )
          })}
        </nav>

        <div className="border-t border-sidebar-border p-3">
          <Button asChild variant="ghost" className="w-full justify-start">
            <Link to="/">
              <ExternalLink data-icon="inline-start" />
              返回前台
            </Link>
          </Button>
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-10 border-b border-border bg-background/95 backdrop-blur">
          <div className="flex h-14 items-center gap-3 px-4 lg:px-6">
            <div className="flex min-w-0 flex-col">
              <Breadcrumb>
                <BreadcrumbList>
                  <BreadcrumbItem>
                    <Link to="/admin" className="transition-colors hover:text-foreground">
                      管理后台
                    </Link>
                  </BreadcrumbItem>
                  <BreadcrumbSeparator />
                  <BreadcrumbItem>
                    <BreadcrumbPage>{currentPage.label}</BreadcrumbPage>
                  </BreadcrumbItem>
                </BreadcrumbList>
              </Breadcrumb>
              <h1 className="truncate text-sm font-semibold">{currentPage.description}</h1>
            </div>

            <div className="ml-auto flex items-center gap-2">
              <Badge variant="secondary">{adminRoleLabel(user?.role)}</Badge>
              <span className="hidden max-w-32 truncate text-sm sm:inline">
                {user?.nickname ?? user?.username}
              </span>
              <Button asChild variant="ghost" size="sm" className="lg:hidden">
                <Link to="/">
                  <ExternalLink data-icon="inline-start" />
                  前台
                </Link>
              </Button>
              <Button variant="outline" size="sm" onClick={logout}>
                <LogOut data-icon="inline-start" />
                退出登录
              </Button>
            </div>
          </div>

          <nav
            className="flex gap-1 overflow-x-auto border-t border-border px-3 py-2 lg:hidden"
            aria-label="移动端管理菜单"
          >
            {menuItems.map((item) => {
              const active = isMenuActive(pathname, item.to)
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.to === '/admin'}
                  className={cn(
                    'flex shrink-0 items-center gap-1.5 px-3 py-1.5 text-xs',
                    active
                      ? 'bg-secondary text-secondary-foreground'
                      : 'text-muted-foreground hover:bg-muted',
                  )}
                >
                  <item.icon className="size-3.5" aria-hidden="true" />
                  {item.label}
                </NavLink>
              )
            })}
          </nav>
        </header>

        <main className="flex-1 px-4 py-6 lg:px-8">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
