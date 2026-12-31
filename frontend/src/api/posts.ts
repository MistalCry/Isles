import type { ContentFormat, LikeResult, Post, UpdatePostPayload } from '@/types/models'
import { http } from './client'
import { toLikeResult, toPost } from './adapters'

/** 编辑历史条目（后端契约：version 倒序，仅作者本人或平台管理员可看）。 */
export interface PostEditHistoryEntry {
  version: number
  editorName: string
  editType: 'AUTHOR' | 'AI_FOLLOW_UP' | 'ADMIN'
  createdAt: string
  title: string | null
  content: string
  /** 快照时正文格式（PLAIN/HTML），可能与现帖不同；旧数据缺失时回退现帖格式渲染。 */
  contentFormat?: ContentFormat
}

export async function getPost(id: string): Promise<Post> {
  const { data } = await http.get(`/posts/${encodeURIComponent(id)}`)
  return toPost(data)
}

/** 编辑帖子（仅作者）：返回更新后的帖子。 */
export async function updatePost(id: string, payload: UpdatePostPayload): Promise<Post> {
  const { data } = await http.patch(`/posts/${encodeURIComponent(id)}`, payload)
  return toPost(data)
}

export async function likePost(id: string): Promise<LikeResult> {
  const { data } = await http.post(`/posts/${encodeURIComponent(id)}/like`)
  return toLikeResult(data)
}

export async function unlikePost(id: string): Promise<LikeResult> {
  const { data } = await http.delete(`/posts/${encodeURIComponent(id)}/like`)
  return toLikeResult(data)
}

/**
 * 编辑历史（仅作者本人或平台管理员）。
 * 无权限/不存在时静默返回空数组由 UI 降级，不弹全局错误打扰普通读者；
 * 其他错误照常抛出（仍静默，UI 内联提示）。
 */
export async function getEditHistory(id: string): Promise<PostEditHistoryEntry[]> {
  try {
    const { data } = await http.get<PostEditHistoryEntry[]>(
      `/posts/${encodeURIComponent(id)}/edit-history`,
      { silent: true },
    )
    return Array.isArray(data) ? data : []
  } catch (err) {
    const status = (err as { status?: unknown } | null)?.status
    if (status === 403 || status === 404) return []
    throw err
  }
}

/** 下架帖申请二次审核（仅作者）：返回申请记录。 */
export interface PostReviewRequest {
  id: string
  postId: string
  status: string
  rejectReason?: string | null
  requestedAt?: string | null
  decidedAt?: string | null
}

export async function requestPostReview(id: string): Promise<PostReviewRequest> {
  const { data } = await http.post<PostReviewRequest>(`/posts/${encodeURIComponent(id)}/review-request`)
  return data
}

/** 分享计数为后台统计行为，失败不打断用户复制链接。 */
export async function countPostShare(id: string): Promise<void> {
  await http.post(`/posts/${encodeURIComponent(id)}/share`, undefined, { silent: true })
}
