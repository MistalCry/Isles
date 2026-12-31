import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({ get: vi.fn() }))

vi.mock('@/api/client', () => ({ http: { get: mocks.get } }))

import { searchAll, searchChannels, searchPosts } from '@/api/search'

describe('频道内搜索接真范围', () => {
  beforeEach(() => {
    mocks.get.mockReset()
  })

  it('频道范围搜帖子走 /channels/{id}/search 并保留总数', async () => {
    mocks.get.mockResolvedValue({
      data: {
        items: [{ id: 'p1', channelId: 'ch-1', title: '露营', content: '帐篷', createdAt: '2026-12-31T00:00:00Z' }],
        nextCursor: 'o:10',
        total: 9,
      },
    })

    const page = await searchPosts({ q: '露营', scope: 'channel', channelId: 'ch-1', sort: 'latest', limit: 10 })

    expect(mocks.get).toHaveBeenCalledWith('/channels/ch-1/search', {
      params: { q: '露营', sort: 'latest', cursor: undefined, limit: 10 },
      silent: undefined,
    })
    expect(page.items.map((post) => post.id)).toEqual(['p1'])
    expect(page.total).toBe(9)
    expect(page.nextCursor).toBe('o:10')
  })

  it('频道范围不检索频道本身，也不发请求', async () => {
    const page = await searchChannels({ q: '露营', scope: 'channel', channelId: 'ch-1' })
    expect(page).toEqual({ items: [], nextCursor: null, total: 0 })
    expect(mocks.get).not.toHaveBeenCalled()
  })

  it('频道范围综合搜索只查帖子', async () => {
    mocks.get.mockResolvedValue({ data: { items: [], nextCursor: null, total: 0 } })
    const result = await searchAll('露营', { scope: 'channel', channelId: 'ch-1' })
    expect(mocks.get).toHaveBeenCalledTimes(1)
    expect(mocks.get.mock.calls[0][0]).toBe('/channels/ch-1/search')
    expect(result.channelTotal).toBe(0)
    expect(result.postTotal).toBe(0)
  })

  it('全站搜索仍走 /search 且不带 scope 参数', async () => {
    mocks.get.mockResolvedValue({ data: { items: [], nextCursor: null, total: 0 } })
    await searchPosts({ q: '露营', limit: 10 })
    expect(mocks.get).toHaveBeenCalledWith('/search', {
      params: { q: '露营', type: 'post', sort: undefined, cursor: undefined, limit: 10 },
      silent: undefined,
    })
  })
})
