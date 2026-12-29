import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({ get: vi.fn() }))

vi.mock('@/api/client', () => ({ http: { get: mocks.get } }))

import { getHotKeywords } from '@/api/search'

describe('getHotKeywords（与后端 /search/hot 契约对齐）', () => {
  beforeEach(() => {
    mocks.get.mockReset()
  })

  it('请求 /search/hot 并解析 items 中的热词', async () => {
    mocks.get.mockResolvedValue({
      data: {
        items: [
          { keyword: 'AI 法草案', searchCount: 176, lastSearchedAt: '2026-12-29T05:00:00Z' },
          { keyword: 'VRChat', searchCount: 156, lastSearchedAt: '2026-12-29T04:00:00Z' },
        ],
        nextCursor: null,
      },
    })

    const result = await getHotKeywords(10)

    expect(mocks.get).toHaveBeenCalledWith('/search/hot', { params: { limit: 10 }, silent: true })
    expect(result.map((item) => item.keyword)).toEqual(['AI 法草案', 'VRChat'])
  })

  it('请求失败时返回空数组，页面不崩', async () => {
    mocks.get.mockRejectedValue(new Error('network'))

    await expect(getHotKeywords()).resolves.toEqual([])
  })
})
