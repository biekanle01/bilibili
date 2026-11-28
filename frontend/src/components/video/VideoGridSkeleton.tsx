import { Skeleton } from '@/components/ui/skeleton'

export default function VideoGridSkeleton() {
  return (
    <div
      className="grid grid-cols-2 gap-x-4 gap-y-6 lg:grid-cols-4"
      aria-busy="true"
      aria-label="视频列表加载中"
    >
      {Array.from({ length: 8 }, (_, index) => (
        <div key={index} className="space-y-2">
          <Skeleton className="aspect-video w-full" />
          <Skeleton className="h-4 w-11/12" />
          <Skeleton className="h-4 w-2/3" />
          <Skeleton className="h-3 w-1/2" />
        </div>
      ))}
    </div>
  )
}
