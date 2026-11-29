import { Construction } from 'lucide-react'
import AdminPageHeader from '@/components/admin/AdminPageHeader'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'

/**
 * 尚未开发的管理模块占位页，明确说明当前不具备管理能力。
 */
export default function AdminPlaceholderPage({
  title,
  description,
  features,
}: {
  title: string
  description: string
  features: string[]
}) {
  return (
    <div className="flex flex-col gap-5">
      <AdminPageHeader title={title} description={description} />
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-base">
            <Construction className="size-4" aria-hidden="true" />
            模块建设中
          </CardTitle>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          <p className="text-sm text-muted-foreground">
            该管理模块尚未开放，本次仅完成管理员后台基础框架，不提供任何实际管理操作。
          </p>
          <div className="flex flex-col gap-2">
            <span className="text-sm font-medium">后续规划能力</span>
            <ul className="flex list-disc flex-col gap-1 pl-5 text-sm text-muted-foreground">
              {features.map((feature) => (
                <li key={feature}>{feature}</li>
              ))}
            </ul>
          </div>
          <Alert>
            <AlertTitle>数据与权限说明</AlertTitle>
            <AlertDescription>
              所有管理接口都必须经过后端角色校验，前端菜单隐藏仅用于界面提示。
            </AlertDescription>
          </Alert>
        </CardContent>
      </Card>
    </div>
  )
}
