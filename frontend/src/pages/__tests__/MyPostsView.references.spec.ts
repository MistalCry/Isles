import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import type { Post } from '@/types/models'

const mocks = vi.hoisted(() => ({
  getMyPosts: vi.fn(),
  push: vi.fn(),
  replace: vi.fn(),
  query: {} as Record<string, string>,
}))

const authState = vi.hoisted(() => ({
  isAuthenticated: true,
  currentUser: { id: 'u1', username: 'author', nickname: '作者' },
}))

vi.mock('@/api', () => ({
  usersApi: { getMyPosts: mocks.getMyPosts },
}))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => authState }))
vi.mock('@/stores/channel', async () => {
  const { ref } = await import('vue')
  return {
    useChannelStore: () => ({ myChannels: ref([]), fetchMyChannels: vi.fn() }),
  }
})
vi.mock('vue-router', () => ({
  useRouter: () => ({ push: mocks.push, replace: mocks.replace }),
  useRoute: () => ({ query: mocks.query }),
}))

import MyPostsView from '@/pages/MyPostsView.vue'

function makePost(): Post {
  return {
    id: 'p1',
    channelId: 'ch1',
    channel: { id: 'ch1', name: '测试频道' },
    author: { id: 'u1', username: 'author', nickname: '作者' },
    title: '我的帖子',
    content: '正文',
    contentFormat: 'PLAIN',
    createdAt: '2026-12-29T10:00:00Z',
    editedAt: '2026-12-30T10:00:00Z',
    references: [
      { id: 'p2', title: '手动引用帖', excerpt: '有进展', available: true },
      { id: 'p9', title: '不应出现', excerpt: '不应出现', available: false },
    ],
    followUpReferences: [
      { id: 'f1', title: '后续进展帖', excerpt: '系统追加的后续', available: true },
      { id: 'f9', title: '泄露后续', excerpt: '泄露后续摘要', available: false },
    ],
    likeCount: 1,
    commentCount: 2,
    media: [],
  } as Post
}

describe('MyPostsView 编辑时间与引用', () => {
  beforeEach(() => {
    mocks.getMyPosts.mockReset()
    mocks.push.mockReset()
    mocks.replace.mockReset()
    mocks.query = {}
    mocks.getMyPosts.mockResolvedValue({ items: [makePost()], total: 1 })
  })

  it('列表展示编辑时间、手动引用与后续进展分组，并保留编辑入口', async () => {
    const wrapper = mount(MyPostsView, {
      global: { stubs: { 'el-pagination': true, 'el-dropdown': true, 'el-dropdown-menu': true, 'el-dropdown-item': true } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('编辑于')
    const manualGroup = wrapper.get('.post-references__group:not(.post-references__group--follow-up)')
    expect(manualGroup.get('.post-ref--available').text()).toContain('手动引用帖')
    expect(manualGroup.get('.post-ref--unavailable').text()).toContain('引用帖子当前不可见或已删除')
    const followUpGroup = wrapper.get('.post-references__group--follow-up')
    expect(followUpGroup.text()).toContain('后续进展')
    expect(followUpGroup.get('.post-ref--follow-up.post-ref--available').text()).toContain('后续进展帖')
    expect(followUpGroup.get('.post-ref--unavailable').text()).toContain('后续帖当前不可见或已删除')
    expect(wrapper.text()).not.toContain('不应出现')
    expect(wrapper.text()).not.toContain('泄露后续')

    // 删除收进溢出菜单，不再常驻红色按钮
    expect(wrapper.findAll('button').some((button) => button.text().trim() === '删除')).toBe(false)

    const edit = wrapper.findAll('button').find((button) => button.text().trim() === '编辑')
    await edit!.trigger('click')
    expect(mocks.push).toHaveBeenCalledWith({
      name: 'post',
      params: { id: 'p1' },
      query: { edit: '1' },
    })
  })
})
