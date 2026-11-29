import type { CSSProperties } from 'react'
import { cn } from '@/lib/utils'
import { safeUrl } from '@/lib/safe-url'

const SIZE_CLASS = {
  sm: 'size-8 text-sm',
  md: 'size-12 text-lg',
  lg: 'size-24 text-3xl',
} as const

interface UserAvatarProps {
  src?: string | null
  nickname?: string | null
  size?: keyof typeof SIZE_CLASS
  className?: string
  style?: CSSProperties
}

/**
 * 用户头像：有地址时展示图片，否则用昵称首字符占位。
 */
export default function UserAvatar({
  src,
  nickname,
  size = 'md',
  className,
  style,
}: UserAvatarProps) {
  const initial = Array.from(nickname ?? '')[0]?.toUpperCase() ?? ''
  const sizeClass = SIZE_CLASS[size]
  const safeSrc = safeUrl(src)

  if (safeSrc) {
    return (
      <img
        src={safeSrc}
        alt={nickname ?? '用户头像'}
        className={cn('shrink-0 object-cover', sizeClass, className)}
        style={style}
      />
    )
  }

  return (
    <span
      aria-hidden="true"
      className={cn(
        'flex shrink-0 items-center justify-center bg-secondary font-semibold text-secondary-foreground',
        sizeClass,
        className,
      )}
      style={style}
    >
      {initial}
    </span>
  )
}
