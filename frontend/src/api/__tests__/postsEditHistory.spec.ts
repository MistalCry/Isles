import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  patch: vi.fn(),
  delete: vi.fn(),
}))

vi.mock('@/api/client', () => ({ http: mocks }))

import { getEditHistory } from '../posts'

describe('getEditHistory', () => {
  beforeEach(() => {
    mocks.get.mockReset()
  })

  it('静默请求 /posts/{id}/edit-history 并原样返回数组', async () => {
    const entries = [
      {
        version: 2,
        editorName: '作者',
        editType: 'AUTHOR',
        createdAt: '2026-12-30T09:00:00Z',
        title: '标题',
        content: '正文',
        contentFormat: 'HTML',
      },
    ]
    mocks.get.mockResolvedValue({ data: entries })

    await expect(getEditHistory('p 1')).resolves.toEqual(entries)
    expect(mocks.get).toHaveBeenCalledWith('/posts/p%201/edit-history', { silent: true })
  })

  it('403/404 时静默返回空数组，不抛错', async () => {
    mocks.get.mockRejectedValueOnce({ status: 403 })
    await expect(getEditHistory('p1')).resolves.toEqual([])

    mocks.get.mockRejectedValueOnce({ status: 404 })
    await expect(getEditHistory('p1')).resolves.toEqual([])
  })

  it('其他错误照常抛出，由 UI 内联提示', async () => {
    mocks.get.mockRejectedValue({ status: 500 })
    await expect(getEditHistory('p1')).rejects.toEqual({ status: 500 })
  })

  it('非数组响应收敛为空数组', async () => {
    mocks.get.mockResolvedValue({ data: null })
    await expect(getEditHistory('p1')).resolves.toEqual([])
  })
})
