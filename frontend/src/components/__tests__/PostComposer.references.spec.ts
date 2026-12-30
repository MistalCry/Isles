import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import type { Post } from '@/types/models'

const mocks = vi.hoisted(() => ({
  createChannelPost: vi.fn(),
  getChannelPosts: vi.fn(),
  searchPosts: vi.fn(),
}))

const authState = vi.hoisted(() => ({
  currentUser: { id: 'u1', username: 'author', nickname: '作者' } as
    | { id: string; username: string; nickname?: string }
    | null,
  accessToken: 'token',
  isAuthenticated: true,
  displayName: '作者',
}))

vi.mock('@/api', () => ({
  channelsApi: {
    getBoards: vi.fn().mockResolvedValue([]),
    createChannelPost: mocks.createChannelPost,
    getMentionCandidates: vi.fn().mockResolvedValue([]),
  },
  mediaApi: {
    uploadMedia: vi.fn(),
    validateMediaFile: vi.fn(() => null),
    isPreviewUnsupported: vi.fn(() => false),
  },
}))

vi.mock('@/api/channels', () => ({ getChannelPosts: mocks.getChannelPosts }))
vi.mock('@/api/search', () => ({ searchPosts: mocks.searchPosts }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => authState }))

import PostComposer from '@/components/PostComposer.vue'

function makePost(id: string, title: string): Post {
  return {
    id,
    channelId: 'ch1',
    channel: { id: 'ch1', name: '测试频道' },
    author: { id: 'u1', username: 'author', nickname: '作者' },
    title,
    content: '被引用帖子的正文',
    contentFormat: 'PLAIN',
    createdAt: '2026-12-29T10:00:00Z',
    likeCount: 0,
    commentCount: 0,
  } as Post
}

function mountComposer() {
  return mount(PostComposer, {
    props: {
      channelId: 'ch1',
      boards: [{ id: 'b1', channelId: 'ch1', name: '综合' }],
    },
  })
}

describe('PostComposer 发帖引用', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.createChannelPost.mockResolvedValue({ id: 'new-post', title: '正文' })
    mocks.getChannelPosts.mockResolvedValue({
      items: [makePost('p1', '后续进展帖')],
      nextCursor: null,
    })
    authState.currentUser = { id: 'u1', username: 'author', nickname: '作者' }
    authState.isAuthenticated = true
  })

  it('发帖时把所选可见帖子以 referencePostIds 提交', async () => {
    const wrapper = mountComposer()
    await flushPromises()

    const addButton = wrapper.findAll('button').find((button) => button.text().includes('添加引用'))
    await addButton!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-ref-picker__item').trigger('click')
    await wrapper.get('.post-composer__quick-input').setValue('正文内容')

    const publish = wrapper.findAll('button').find((button) => button.text().trim() === '发布')
    await publish!.trigger('click')
    await flushPromises()

    expect(mocks.createChannelPost).toHaveBeenCalledWith(
      'ch1',
      expect.objectContaining({
        boardId: 'b1',
        content: '正文内容',
        referencePostIds: ['p1'],
      }),
    )
  })

  it('移除全部引用后创建载荷不再携带 referencePostIds', async () => {
    const wrapper = mountComposer()
    await flushPromises()

    const addButton = wrapper.findAll('button').find((button) => button.text().includes('添加引用'))
    await addButton!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-ref-picker__item').trigger('click')
    await wrapper.get('.post-ref-picker__chip-remove').trigger('click')
    await wrapper.get('.post-composer__quick-input').setValue('正文内容')

    const publish = wrapper.findAll('button').find((button) => button.text().trim() === '发布')
    await publish!.trigger('click')
    await flushPromises()

    const payload = mocks.createChannelPost.mock.calls[0]?.[1] as Record<string, unknown>
    expect(payload).toBeTruthy()
    expect(payload).not.toHaveProperty('referencePostIds')
  })
})
