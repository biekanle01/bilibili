import { useState, type FormEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle } from 'lucide-react'
import { useListVideoCategories } from '@/api/generated/category/category'
import {
  getListMySubmissionsQueryKey,
  useUpdateMyVideo,
} from '@/api/generated/submission/submission'
import type { PageResultVideoManagementVO, VideoManagementVO } from '@/api/generated/model'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Field, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Input } from '@/components/ui/input'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { updateSubmissionInPage } from '@/lib/submission-cache'
import { invalidateSubmissionQueries } from '@/lib/submission-invalidation'
import {
  VIDEO_DESCRIPTION_MAX_LENGTH,
  VIDEO_TITLE_MAX_LENGTH,
  validateUploadForm,
} from '@/lib/upload-validation'

interface SubmissionEditDialogProps {
  submission: VideoManagementVO
  open: boolean
  onOpenChange: (open: boolean) => void
  onSaved: (message: string) => void
}

export default function SubmissionEditDialog({
  submission,
  open,
  onOpenChange,
  onSaved,
}: SubmissionEditDialogProps) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const categoriesQuery = useListVideoCategories()
  const updateMutation = useUpdateMyVideo()
  const [title, setTitle] = useState(submission.title ?? '')
  const [description, setDescription] = useState(submission.description ?? '')
  const [categoryId, setCategoryId] = useState(submission.categoryId ?? '')
  const [error, setError] = useState<string | null>(null)

  const categories = categoriesQuery.data ?? []
  const videoId = Number(submission.id)

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    if (updateMutation.isPending) {
      return
    }
    const validation = validateUploadForm({ title, description, categoryId })
    if (validation) {
      setError(validation)
      return
    }
    setError(null)
    updateMutation.mutate(
      {
        videoId,
        data: {
          title: title.trim(),
          description: description.trim(),
          categoryId: Number(categoryId),
        },
      },
      {
        onSuccess: (updated) => {
          queryClient.setQueriesData<PageResultVideoManagementVO>(
            { queryKey: getListMySubmissionsQueryKey() },
            (page) => updateSubmissionInPage(page, updated),
          )
          invalidateSubmissionQueries(queryClient, videoId, user?.id)
          onSaved('投稿信息已更新')
          onOpenChange(false)
        },
        onError: (mutationError) => {
          setError(
            mutationError instanceof ApiError
              ? mutationError.message
              : '保存失败，请稍后重试',
          )
        },
      },
    )
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>编辑投稿信息</DialogTitle>
          <DialogDescription>修改标题、简介和分类，发布状态与播放数据不会变化。</DialogDescription>
        </DialogHeader>

        <form className="flex flex-col gap-4" onSubmit={handleSubmit}>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="submission-title">视频标题</FieldLabel>
              <Input
                id="submission-title"
                value={title}
                maxLength={VIDEO_TITLE_MAX_LENGTH}
                disabled={updateMutation.isPending}
                onChange={(event) => setTitle(event.target.value)}
              />
            </Field>

            <Field>
              <FieldLabel htmlFor="submission-description">视频简介</FieldLabel>
              <Textarea
                id="submission-description"
                value={description}
                maxLength={VIDEO_DESCRIPTION_MAX_LENGTH}
                rows={5}
                disabled={updateMutation.isPending}
                onChange={(event) => setDescription(event.target.value)}
              />
            </Field>

            <Field>
              <FieldLabel>视频分类</FieldLabel>
              <Select
                value={categoryId}
                disabled={updateMutation.isPending || categoriesQuery.isPending}
                onValueChange={setCategoryId}
              >
                <SelectTrigger aria-label="视频分类">
                  <SelectValue placeholder="请选择分类" />
                </SelectTrigger>
                <SelectContent>
                  <SelectGroup>
                    {categories.map((category) => (
                      <SelectItem key={category.id} value={category.id ?? ''}>
                        {category.name ?? '未命名分类'}
                      </SelectItem>
                    ))}
                  </SelectGroup>
                </SelectContent>
              </Select>
            </Field>
          </FieldGroup>

          {error ? (
            <Alert variant="destructive">
              <AlertCircle />
              <AlertTitle>保存失败</AlertTitle>
              <AlertDescription>{error}</AlertDescription>
            </Alert>
          ) : null}

          <DialogFooter>
            <Button
              type="button"
              variant="outline"
              disabled={updateMutation.isPending}
              onClick={() => onOpenChange(false)}
            >
              取消
            </Button>
            <Button type="submit" disabled={updateMutation.isPending}>
              {updateMutation.isPending ? '保存中…' : '保存'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
