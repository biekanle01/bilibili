import { useEffect, useState, type FormEvent } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { Search, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'

/**
 * Header 搜索框：输入状态独立于已提交条件，提交后才更新 URL 并发起请求。
 */
export default function SearchBar() {
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams] = useSearchParams()
  const submittedKeyword = searchParams.get('keyword') ?? ''
  const [value, setValue] = useState(submittedKeyword)

  useEffect(() => {
    setValue(submittedKeyword)
  }, [submittedKeyword])

  const submit = (event?: FormEvent<HTMLFormElement>) => {
    event?.preventDefault()
    const keyword = value.trim()
    navigate(keyword ? `/search?keyword=${encodeURIComponent(keyword)}` : '/search')
  }

  const clear = () => {
    setValue('')
    if (location.pathname === '/search') {
      navigate('/search')
    }
  }

  return (
    <form className="flex min-w-0 items-center gap-1" onSubmit={submit} role="search">
      <Input
        value={value}
        className="h-8 w-32 min-w-0 sm:w-56"
        aria-label="搜索关键词"
        placeholder="搜索视频 / UP 主"
        maxLength={100}
        onChange={(event) => setValue(event.target.value)}
      />
      {value ? (
        <Button
          type="button"
          variant="ghost"
          size="icon-xs"
          aria-label="清空搜索"
          onClick={clear}
        >
          <X data-icon="inline-start" />
        </Button>
      ) : null}
      <Button type="submit" variant="outline" size="sm" aria-label="搜索">
        <Search data-icon="inline-start" />
        <span className="hidden sm:inline">搜索</span>
      </Button>
    </form>
  )
}
