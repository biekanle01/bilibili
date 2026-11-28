import { Link, Outlet } from 'react-router-dom'

export default function RootLayout() {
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
