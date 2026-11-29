import { Pencil, Plus, Trash2 } from 'lucide-react'
import { cn } from 'cn'
import type { FavoriteFolderVO } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'

interface FavoriteFolderSidebarProps {
  folders: FavoriteFolderVO[]
  selectedFolderId: string | null
  loading: boolean
  onSelect: (folderId: string) => void
  onCreate: () => void
  onRename: (folder: FavoriteFolderVO) => void
  onDelete: (folder: FavoriteFolderVO) => void
}

/**
 * 收藏夹切换与管理：桌面为侧栏，移动端为横向滚动列表。
 */
export default function FavoriteFolderSidebar({
  folders,
  selectedFolderId,
  loading,
  onSelect,
  onCreate,
  onRename,
  onDelete,
}: FavoriteFolderSidebarProps) {
  return (
    <aside className="flex min-w-0 flex-col gap-3">
      <div className="flex items-center justify-between gap-2">
        <h2 className="text-sm font-medium">收藏夹</h2>
        <Button variant="outline" size="sm" onClick={onCreate}>
          <Plus data-icon="inline-start" />
          新建
        </Button>
      </div>

      {loading ? (
        <div className="flex gap-2 md:flex-col">
          {[0, 1, 2].map((item) => (
            <Skeleton key={item} className="h-14 min-w-[160px] md:min-w-0" />
          ))}
        </div>
      ) : (
        <div className="flex gap-2 overflow-x-auto pb-1 md:flex-col md:overflow-visible md:pb-0">
          {folders.map((folder) => {
            const selected = folder.id === selectedFolderId
            return (
              <div
                key={folder.id}
                className={cn(
                  'flex min-w-[160px] items-center justify-between gap-2 border px-3 py-2 md:min-w-0',
                  selected ? 'border-primary/50 bg-secondary' : 'border-border',
                )}
              >
                <button
                  type="button"
                  className="min-w-0 flex-1 text-left"
                  aria-current={selected ? 'true' : undefined}
                  onClick={() => onSelect(folder.id)}
                >
                  <span className="block truncate text-sm font-medium">{folder.name}</span>
                  <span className="text-xs text-muted-foreground">{folder.videoCount} 个视频</span>
                </button>
                {folder.isDefault ? null : (
                  <div className="flex shrink-0 items-center">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      aria-label={`重命名 ${folder.name}`}
                      onClick={() => onRename(folder)}
                    >
                      <Pencil />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      className="text-muted-foreground hover:text-destructive"
                      aria-label={`删除 ${folder.name}`}
                      onClick={() => onDelete(folder)}
                    >
                      <Trash2 />
                    </Button>
                  </div>
                )}
              </div>
            )
          })}
        </div>
      )}
    </aside>
  )
}
