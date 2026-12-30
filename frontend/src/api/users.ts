import type { PageResult, Post, UpdateProfilePayload, UserCard, UserSummary } from '@/types/models'
import { http } from './client'
import { toPage, toPost, toUserCard, toUserSummary } from './adapters'
import { extractPage } from './normalize'

export async function getUser(id: string): Promise<UserSummary> {
  const { data } = await http.get(`/users/${encodeURIComponent(id)}`)
  return toUserSummary(data)
}

/** 用户卡片：传 channelId 时返回该频道内的加入时间与身份组。 */
export async function getUserCard(id: string, channelId?: string): Promise<UserCard> {
  const { data } = await http.get(`/users/${encodeURIComponent(id)}/card`, {
    params: channelId ? { channelId } : undefined,
  })
  return toUserCard(data)
}

export async function updateMe(payload: UpdateProfilePayload): Promise<UserSummary> {
  const { data } = await http.patch('/users/me', payload)
  return toUserSummary(data)
}

export async function exportMyData(password: string): Promise<Blob> {
  const { data } = await http.post<Blob>('/users/me/export', { password }, {
    responseType: 'blob',
    timeout: 120_000,
  })
  return data
}

export async function closeAccount(password: string): Promise<void> {
  await http.post('/users/me/close', { password })
}

/** 我的帖子：可按频道/状态/关键词过滤，sort 为 latest/oldest/views/comments。 */
export async function getMyPosts(params: {
  page?: number
  size?: number
  channelId?: string | null
  status?: string | null
  keyword?: string | null
  sort?: string | null
} = {}): Promise<PageResult<Post>> {
  const { data } = await http.get('/users/me/posts', {
    params: {
      page: params.page ?? 1,
      size: params.size ?? 20,
      channelId: params.channelId || undefined,
      status: params.status || undefined,
      keyword: params.keyword?.trim() || undefined,
      sort: params.sort || undefined,
    },
  })
  return toPage(extractPage<unknown>(data), toPost)
}
