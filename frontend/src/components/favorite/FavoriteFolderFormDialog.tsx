import { useState } from 'react'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Field, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import { ApiError } from '@/lib/axios'
import {
  FAVORITE_FOLDER_NAME_MAX,
  countFolderNameChars,
  validateFavoriteFolderName,
} from '@/lib/favorite-folder'

interface FavoriteFolderFormDialogProps {
  title: string
  description: string
  submitLabel: string
  initialName: string
  onClose: () => void
  onSubmit: (name: string) => Promise<void>
}

/**
 * 新建/重命名收藏夹弹窗：保存失败保留输入并展示错误。
 */
export default function FavoriteFolderFormDialog({
  title,
  description,
  submitLabel,
  initialName,
  onClose,
  onSubmit,
}: FavoriteFolderFormDialogProps) {
  const [name, setName] = useState(initialName)
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const handleOpenChange = (open: boolean) => {
    if (!open && !submitting) {
      onClose()
    }
  }

  const handleSubmit = async () => {
    if (submitting) {
      return
    }
    const validationError = validateFavoriteFolderName(name)
    if (validationError) {
      setError(validationError)
      return
    }
    setError(null)
    setSubmitting(true)
    try {
      await onSubmit(name.trim())
      onClose()
    } catch (requestError) {
      setError(requestError instanceof ApiError ? requestError.message : '保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }

  const length = countFolderNameChars(name.trim())

  return (
    <Dialog open onOpenChange={handleOpenChange}>
      <DialogContent
        className="sm:max-w-sm"
        onEscapeKeyDown={(event) => {
          if (submitting) {
            event.preventDefault()
          }
        }}
        onInteractOutside={(event) => {
          if (submitting) {
            event.preventDefault()
          }
        }}
      >
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
          <DialogDescription>{description}</DialogDescription>
        </DialogHeader>
        <form
          className="flex flex-col gap-4"
          onSubmit={(event) => {
            event.preventDefault()
            void handleSubmit()
          }}
        >
          <FieldGroup>
            <Field data-invalid={Boolean(error)}>
              <div className="flex items-center justify-between gap-2">
                <FieldLabel htmlFor="favorite-folder-name">收藏夹名称</FieldLabel>
                <span className="text-xs text-muted-foreground tabular-nums">
                  {length}/{FAVORITE_FOLDER_NAME_MAX}
                </span>
              </div>
              <Input
                id="favorite-folder-name"
                value={name}
                autoFocus
                placeholder="例如：学习、音乐"
                aria-invalid={Boolean(error)}
                disabled={submitting}
                onChange={(event) => setName(event.target.value)}
              />
              {error ? <FieldError>{error}</FieldError> : null}
            </Field>
          </FieldGroup>
          <DialogFooter>
            <Button
              type="button"
              variant="outline"
              disabled={submitting}
              onClick={() => handleOpenChange(false)}
            >
              取消
            </Button>
            <Button type="submit" disabled={submitting}>
              {submitting ? '保存中…' : submitLabel}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
