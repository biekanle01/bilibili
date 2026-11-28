import { Button } from '@/components/ui/button'
import type { VideoCategoryVO } from '@/api/generated/model'

interface CategoryNavProps {
  categories: VideoCategoryVO[]
  selectedId?: number
  onSelect: (categoryId?: number) => void
}

/**
 * 视频分类导航：全部 + 后端返回的分类，选中状态清晰。
 */
export default function CategoryNav({ categories, selectedId, onSelect }: CategoryNavProps) {
  return (
    <nav className="flex flex-wrap items-center gap-2" aria-label="视频分类">
      <Button
        type="button"
        size="sm"
        variant={selectedId === undefined ? 'default' : 'outline'}
        aria-pressed={selectedId === undefined}
        onClick={() => onSelect(undefined)}
      >
        全部
      </Button>
      {categories.map((category) => {
        const id = category.id ? Number(category.id) : Number.NaN
        if (!Number.isInteger(id)) {
          return null
        }
        return (
          <Button
            key={category.id}
            type="button"
            size="sm"
            variant={selectedId === id ? 'default' : 'outline'}
            aria-pressed={selectedId === id}
            onClick={() => onSelect(id)}
          >
            {category.name ?? '未命名分类'}
          </Button>
        )
      })}
    </nav>
  )
}
