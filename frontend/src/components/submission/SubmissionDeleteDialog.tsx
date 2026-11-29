import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { AlertCircle } from 'lucide-react'
import {
  getListMySubmissionsQueryKey,
  useDeleteMyVideo,
} from '@/api/generated/submission/submission'
import type { PageResultVideoManagementVO, VideoManagementVO } from '@/api/generated/model'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/contexts/AuthContext'
import { ApiError } from '@/lib/axios'
import { removeSubmissionFromPage } from '@/lib/submission-cache'
import { invalidateSubmissionQueries } from '@/lib/submission-invalidation'

interface SubmissionDeleteDialogProps {
  submission: VideoManagementVO
  open: boolean
  onOpenChange: (open: boolean) => void
  onDeleted: (message: string) => void
}

export default function SubmissionDeleteDialog({
  submission,
  open,
  onOpenChange,
  onDeleted,
}: SubmissionDeleteDialogProps) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const deleteMutation = useDeleteMyVideo()
  const [error, setError] = useState<string | null>(null)
  const videoId = Number(submission.id)

  const handleDelete = () => {
    if (deleteMutation.isPending) {
      return
    }
    setError(null)
    deleteMutation.mutate(
      { videoId },
      {
        onSuccess: () => {
          const id = submission.id ?? ''
          queryClient.setQueriesData<PageResultVideoManagementVO>(
            { queryKey: getListMySubmissionsQueryKey() },
            (page) => removeSubmissionFromPage(page, id),
          )
          invalidateSubmissionQueries(queryClient, videoId, user?.id)
          onDeleted('投稿已删除')
          onOpenChange(false)
        },
        onError: (mutationError) => {
          setError(
            mutationError instanceof ApiError
              ? mutationError.message
              : '删除失败，请稍后重试',
          )
        },
      },
    )
  }

  return (
    <AlertDialog open={open} onOpenChange={onOpenChange}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>确认删除这条投稿？</AlertDialogTitle>
          <AlertDialogDescription>
            「{submission.title ?? '未命名视频'}」删除后会从首页、搜索结果、个人主页和我的投稿中移除，
            视频及关联互动将无法访问，且无法恢复。
          </AlertDialogDescription>
        </AlertDialogHeader>

        {error ? (
          <Alert variant="destructive">
            <AlertCircle />
            <AlertTitle>删除失败</AlertTitle>
            <AlertDescription>{error}</AlertDescription>
          </Alert>
        ) : null}

        <AlertDialogFooter>
          <AlertDialogCancel disabled={deleteMutation.isPending}>取消</AlertDialogCancel>
          <Button
            type="button"
            variant="destructive"
            disabled={deleteMutation.isPending}
            onClick={handleDelete}
          >
            {deleteMutation.isPending ? '删除中…' : '确认删除'}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  )
}
