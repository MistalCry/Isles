import { beforeEach, describe, expect, it, vi } from 'vitest'

const mocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  patch: vi.fn(),
  delete: vi.fn(),
}))

vi.mock('@/api/client', () => ({ http: mocks }))

import { searchItemToPost, toPost } from '../adapters'
import { updatePost } from '../posts'

describe('toPost 引用与编辑时间适配', () => {
  it('映射 editedAt 与 references（兼容 available/visible 字段）', () => {
    const post = toPost({
      id: 'p1',
      channelId: 'c1',
      authorId: 'u1',
      content: '正文',
      createdAt: '2026-12-29T10:00:00Z',
      editedAt: '2026-12-30T10:00:00Z',
      references: [
        { id: 'p2', title: '后续帖', excerpt: '有实质进展', available: true },
        { id: 'p3', title: '不应泄露', excerpt: '不应泄露摘要', available: false },
        { id: 'p4', title: '缺省 available', excerpt: '摘要', visible: false },
      ],
    })
    expect(post.editedAt).toBe('2026-12-30T10:00:00Z')
    expect(post.references).toEqual([
      { id: 'p2', title: '后续帖', excerpt: '有实质进展', available: true },
      { id: 'p3', title: null, excerpt: null, available: false },
      { id: 'p4', title: null, excerpt: null, available: false },
    ])
  })

  it('不可见引用即使后端误带标题/摘要也会被剥离', () => {
    const post = toPost({
      id: 'p1',
      channelId: 'c1',
      authorId: 'u1',
      content: '正文',
      createdAt: '2026-12-29T10:00:00Z',
      references: [{ id: 'p2', title: '私密频道标题', excerpt: '私密频道摘要', available: false }],
    })
    expect(post.references?.[0]).toEqual({
      id: 'p2',
      title: null,
      excerpt: null,
      available: false,
    })
  })

  it('旧响应缺少字段时收敛为空数组与空编辑时间', () => {
    const post = toPost({
      id: 'p1',
      channelId: 'c1',
      authorId: 'u1',
      content: '正文',
      createdAt: '2026-12-29T10:00:00Z',
    })
    expect(post.editedAt).toBeNull()
    expect(post.references).toEqual([])
    expect(post.followUpReferences).toEqual([])
    expect(post.contentVersion).toBeUndefined()
  })

  it('映射整数 contentVersion 与 followUpReferences，并剥离不可见后续帖内容', () => {
    const post = toPost({
      id: 'p1',
      channelId: 'c1',
      authorId: 'u1',
      content: '正文',
      createdAt: '2026-12-29T10:00:00Z',
      contentVersion: 7,
      references: [{ id: 'p2', title: '手动引用', excerpt: '手动摘要', available: true }],
      followUpReferences: [
        { id: 'f2', title: '最新后续', excerpt: '最新进展', available: true },
        { id: 'f1', title: '不应泄露', excerpt: '不应泄露摘要', available: false },
      ],
    })
    expect(post.contentVersion).toBe(7)
    expect(post.references).toHaveLength(1)
    expect(post.followUpReferences).toEqual([
      { id: 'f2', title: '最新后续', excerpt: '最新进展', available: true },
      { id: 'f1', title: null, excerpt: null, available: false },
    ])
  })

  it('兼容 content_version 与 follow_up_references，非法版本号收敛为 undefined', () => {
    const snake = toPost({
      id: 'p1',
      channelId: 'c1',
      authorId: 'u1',
      content: '正文',
      createdAt: '2026-12-29T10:00:00Z',
      content_version: 3,
      follow_up_references: [{ id: 'f1', title: '后续', available: true }],
    })
    expect(snake.contentVersion).toBe(3)
    expect(snake.followUpReferences).toEqual([
      { id: 'f1', title: '后续', excerpt: null, available: true },
    ])

    const invalid = toPost({
      id: 'p2',
      channelId: 'c1',
      authorId: 'u1',
      content: '正文',
      createdAt: '2026-12-29T10:00:00Z',
      contentVersion: 'not-a-number',
    })
    expect(invalid.contentVersion).toBeUndefined()
  })

  it('搜索结果同样适配 contentVersion、references 与 followUpReferences', () => {
    const post = searchItemToPost({
      type: 'POST',
      id: 'p1',
      title: '搜索标题',
      summary: '搜索摘要',
      channelId: 'c1',
      channelName: '测试频道',
      authorId: 'u1',
      authorNickname: '作者',
      createdAt: '2026-12-29T10:00:00Z',
      editedAt: '2026-12-30T10:00:00Z',
      contentVersion: 9,
      references: [{ id: 'p2', title: '手动引用', available: true }],
      followUpReferences: [
        { id: 'f2', title: '后续进展', excerpt: '有进展', available: true },
        { id: 'f9', title: '泄露标题', excerpt: '泄露摘要', available: false },
      ],
    })
    expect(post.contentVersion).toBe(9)
    expect(post.editedAt).toBe('2026-12-30T10:00:00Z')
    expect(post.references).toEqual([
      { id: 'p2', title: '手动引用', excerpt: null, available: true },
    ])
    expect(post.followUpReferences).toEqual([
      { id: 'f2', title: '后续进展', excerpt: '有进展', available: true },
      { id: 'f9', title: null, excerpt: null, available: false },
    ])
  })
})

describe('updatePost 请求载荷', () => {
  beforeEach(() => {
    mocks.patch.mockReset()
  })

  it('通过 PATCH /posts/{id} 发送正文、标题与 referencePostIds（空数组表示清除）', async () => {
    mocks.patch.mockResolvedValue({
      data: {
        id: 'p1',
        channelId: 'c1',
        authorId: 'u1',
        content: '更新后的正文',
        createdAt: '2026-12-29T10:00:00Z',
        editedAt: '2026-12-30T10:00:00Z',
        references: [],
      },
    })

    const result = await updatePost('p1', {
      title: '',
      content: '更新后的正文',
      contentFormat: 'PLAIN',
      coverUrl: '',
      media: [],
      referencePostIds: [],
    })

    expect(mocks.patch).toHaveBeenCalledWith('/posts/p1', {
      title: '',
      content: '更新后的正文',
      contentFormat: 'PLAIN',
      coverUrl: '',
      media: [],
      referencePostIds: [],
    })
    expect(result.editedAt).toBe('2026-12-30T10:00:00Z')
    expect(result.references).toEqual([])
  })

  it('带 contentVersion 时原样随 PATCH 回传（乐观并发）', async () => {
    mocks.patch.mockResolvedValue({
      data: {
        id: 'p1',
        channelId: 'c1',
        authorId: 'u1',
        content: '更新后的正文',
        createdAt: '2026-12-29T10:00:00Z',
        contentVersion: 5,
      },
    })

    const result = await updatePost('p1', {
      content: '更新后的正文',
      contentVersion: 4,
    })

    expect(mocks.patch).toHaveBeenCalledWith('/posts/p1', {
      content: '更新后的正文',
      contentVersion: 4,
    })
    expect(result.contentVersion).toBe(5)
  })
})
