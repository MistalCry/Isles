import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  cancelActivitySignup,
  listChannelActivities,
  listManageActivities,
  signupActivity,
} from '@/api/activities'
import { http } from '@/api/client'

vi.mock('@/api/client', () => ({ http: { get: vi.fn(), post: vi.fn(), delete: vi.fn() } }))

const activity = { id: 'a1', title: 'test', startAt: '2028-01-01T00:00:00Z', status: 'PUBLISHED' }

describe('频道活动请求', () => {
  beforeEach(() => vi.resetAllMocks())

  it('频道页主动筛选已发布，管理员也不展示草稿', async () => {
    vi.mocked(http.get).mockResolvedValue({ data: { items: [activity] } })
    await listChannelActivities('c1')
    expect(http.get).toHaveBeenCalledWith('/channels/c1/activities', {
      params: { page: 1, size: 50, status: 'PUBLISHED' },
    })
  })

  it('管理页一次获取各状态和分页总数，已取消活动仍可删除', async () => {
    const cancelled = { ...activity, status: 'CANCELLED' }
    vi.mocked(http.get).mockResolvedValue({ data: { items: [cancelled], total: 51 } })
    const result = await listManageActivities('c1', 2, 50)
    expect(http.get).toHaveBeenCalledTimes(1)
    expect(http.get).toHaveBeenCalledWith('/channels/c1/activities', { params: { page: 2, size: 50 } })
    expect(result).toMatchObject({ items: [{ publishState: 'CANCELLED' }], total: 51 })
  })

  it('管理页保留请求失败，供界面展示重试', async () => {
    vi.mocked(http.get).mockRejectedValue(new Error('offline'))
    await expect(listManageActivities('c1')).rejects.toThrow('offline')
  })

  it('报名与取消直接使用服务端的计数和状态，兼容重复提交', async () => {
    vi.mocked(http.post).mockResolvedValue({ data: { ...activity, goingCount: 7, signedUp: true } })
    vi.mocked(http.delete).mockResolvedValue({ data: { ...activity, goingCount: 3, signedUp: false } })
    expect(await signupActivity('a1')).toMatchObject({ signupCount: 7, signedUp: true })
    expect(await cancelActivitySignup('a1')).toMatchObject({ signupCount: 3, signedUp: false })
  })
})
