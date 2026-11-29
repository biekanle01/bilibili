import { Link } from 'react-router-dom'
import { Play } from 'lucide-react'
import { Card, CardContent } from '@/components/ui/card'
import type { VideoListItemVO } from '@/api/generated/model/videoListItemVO'
import { formatDuration, formatPlayCount } from '@/lib/format'
import { safeUrl } from '@/lib/safe-url'

export default function VideoCard({ video }: { video: VideoListItemVO }) {
  return (
    <Link to={`/video/${video.id ?? ''}`} className="group block">
      <Card className="gap-0 py-0 transition-shadow group-hover:ring-foreground/25">
        <div className="relative aspect-video overflow-hidden bg-muted">
          <img
            src={safeUrl(video.coverUrl) ?? ''}
            alt={video.title ?? '视频封面'}
            loading="lazy"
            className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-[1.03]"
          />
          <span className="absolute right-1.5 bottom-1.5 bg-black/75 px-1.5 py-0.5 text-[11px] font-medium text-white">
            {formatDuration(video.durationSec ?? 0)}
          </span>
        </div>
        <CardContent className="space-y-1 px-2 py-2">
          <h3 className="line-clamp-2 min-h-10 text-sm leading-snug font-medium group-hover:text-primary">
            {video.title ?? '未命名视频'}
          </h3>
          <div className="flex items-center gap-1.5 text-xs text-muted-foreground">
            <span className="flex shrink-0 items-center gap-1">
              <Play className="h-3 w-3" />
              {formatPlayCount(video.playCount ?? 0)}
            </span>
            <span>·</span>
            <span className="truncate">{video.upName ?? '未知 UP 主'}</span>
          </div>
        </CardContent>
      </Card>
    </Link>
  )
}
