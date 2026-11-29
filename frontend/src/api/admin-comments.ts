import { apiMutator } from '@/lib/axios'

export interface AdminCommentListVO {
  id: string
  content: string
  userId: string
  nickname: string
  videoId: string
  videoTitle: string | null
  parentId: string | null
  deleted: boolean
  createdAt: string
}

export interface AdminCommentContextVO {
  id: string
  userId: string
  nickname: string
  content: string
  deleted: boolean
  createdAt: string
}

export interface AdminCommentDetailVO {
  id: string
  content: string
  userId: string
  nickname: string
  avatarUrl: string | null
  videoId: string
  videoTitle: string | null
  deleted: boolean
  createdAt: string
  parent: AdminCommentContextVO | null
  replies: AdminCommentContextVO[]
}

export interface AdminCommentOperationVO {
  id: string
  commentId: string
  contentType: string
  action: string
  reason: string
  operatorId: string
  operatorNickname: string | null
  createdAt: string
}

export interface AdminCommentPage {
  list: AdminCommentListVO[]
  page: number
  size: number
  total: number
  hasMore: boolean
}

export interface AdminCommentQuery {
  page: number
  size: number
  commentId?: number
  userId?: number
  videoId?: number
  keyword?: string
  status?: 'ACTIVE' | 'DELETED'
  sort?: 'asc' | 'desc'
}

/** 管理员评论分页列表，仅管理员可访问。 */
export const listAdminComments = (params: AdminCommentQuery) =>
  apiMutator<AdminCommentPage>({ url: '/admin/comments', method: 'GET', params })

/** 管理员评论详情及上下文。 */
export const getAdminComment = (id: number) =>
  apiMutator<AdminCommentDetailVO>({ url: `/admin/comments/${id}`, method: 'GET' })

/** 管理员删除评论：删除原因必填，操作人由后端从 JWT 获取。 */
export const deleteAdminComment = (id: number, reason: string) =>
  apiMutator<void>({
    url: `/admin/comments/${id}`,
    method: 'DELETE',
    data: { reason },
  })

/** 查询指定评论的管理员操作记录。 */
export const listAdminCommentOperations = (id: number) =>
  apiMutator<AdminCommentOperationVO[]>({
    url: `/admin/comments/${id}/operations`,
    method: 'GET',
  })
