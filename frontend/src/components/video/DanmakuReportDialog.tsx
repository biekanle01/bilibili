import { useState } from 'react'
import { Flag, LoaderCircle } from 'lucide-react'
import type { DanmakuVO, ReportDanmakuRequest } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import {
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
} from '@/components/ui/field'
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import {
  DANMAKU_REPORT_DESCRIPTION_MAX,
  DANMAKU_REPORT_REASONS,
  resolveDanmakuReportError,
  validateDanmakuReport,
} from '@/lib/danmaku-report'

interface DanmakuReportDialogProps {
  open: boolean
  comment: DanmakuVO | null
  onOpenChange: (open: boolean) => void
  onReport: (danmakuId: string, payload: ReportDanmakuRequest) => Promise<void>
  onRequireLogin: () => void
}

/**
 * 弹幕举报表单：原因必选、补充说明可选，提交失败保留内容以便重试。
 */
export default function DanmakuReportDialog({
  open,
  comment,
  onOpenChange,
  onReport,
  onRequireLogin,
}: DanmakuReportDialogProps) {
  const [reason, setReason] = useState('')
  const [description, setDescription] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const handleOpenChange = (next: boolean) => {
    if (submitting) {
      return
    }
    if (!next) {
      setReason('')
      setDescription('')
      setError(null)
    }
    onOpenChange(next)
  }

  const handleSubmit = async () => {
    if (submitting || !comment?.id) {
      return
    }

    const result = validateDanmakuReport(reason, description)
    if (!result.valid) {
      setError(result.error)
      return
    }

    setError(null)
    setSubmitting(true)
    try {
      await onReport(comment.id, result.payload)
      setReason('')
      setDescription('')
      setError(null)
      onOpenChange(false)
    } catch (requestError) {
      const info = resolveDanmakuReportError(requestError)
      if (info.requiresLogin) {
        onRequireLogin()
        return
      }
      setError(info.message)
    } finally {
      setSubmitting(false)
    }
  }

  const descriptionLength = Array.from(description).length

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogContent
        className="sm:max-w-md"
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
          <DialogTitle>举报弹幕</DialogTitle>
          <DialogDescription>
            举报内容将提交给管理员审核，请选择合适的举报原因。
          </DialogDescription>
        </DialogHeader>

        {comment?.content ? (
          <p className="line-clamp-3 rounded-md bg-muted px-2.5 py-2 text-xs text-muted-foreground">
            “{comment.content}”
          </p>
        ) : null}

        <FieldGroup className="gap-4">
          <Field>
            <FieldLabel htmlFor="danmaku-report-reason">举报原因</FieldLabel>
            <Select value={reason} onValueChange={setReason} disabled={submitting}>
              <SelectTrigger
                id="danmaku-report-reason"
                className="w-full"
                aria-label="举报原因"
                aria-invalid={Boolean(error && !reason.trim())}
              >
                <SelectValue placeholder="请选择举报原因" />
              </SelectTrigger>
              <SelectContent>
                <SelectGroup>
                  {DANMAKU_REPORT_REASONS.map((option) => (
                    <SelectItem key={option.value} value={option.value}>
                      {option.label}
                    </SelectItem>
                  ))}
                </SelectGroup>
              </SelectContent>
            </Select>
          </Field>

          <Field>
            <FieldLabel htmlFor="danmaku-report-description">补充说明（可选）</FieldLabel>
            <Textarea
              id="danmaku-report-description"
              value={description}
              maxLength={DANMAKU_REPORT_DESCRIPTION_MAX}
              placeholder="可以补充具体问题，最多 500 字"
              disabled={submitting}
              aria-invalid={Boolean(error && descriptionLength > DANMAKU_REPORT_DESCRIPTION_MAX)}
              onChange={(event) => setDescription(event.target.value)}
            />
            <p className="text-right text-xs text-muted-foreground">
              {descriptionLength}/{DANMAKU_REPORT_DESCRIPTION_MAX}
            </p>
          </Field>

          {error ? <FieldError>{error}</FieldError> : null}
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
          <Button type="button" disabled={submitting} onClick={() => void handleSubmit()}>
            {submitting ? (
              <LoaderCircle data-icon="inline-start" className="animate-spin" />
            ) : (
              <Flag data-icon="inline-start" />
            )}
            {submitting ? '提交中' : '提交举报'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
