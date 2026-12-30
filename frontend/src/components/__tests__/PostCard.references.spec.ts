import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import type { Post } from '@/types/models'

const mocks = vi.hoisted(() => ({
  getPost: vi.fn(),
  likePost: vi.fn(),
  unlikePost: vi.fn(),
}))

vi.mock('@/api', () => ({
  postsApi: {
    getPost: mocks.getPost,
    likePost: mocks.likePost,
    unlikePost: mocks.unlikePost,
  },
}))

import PostCard from '@/components/PostCard.vue'

function makePost(overrides: Partial<Post> = {}): Post {
  return {
    id: 'p1',
    channelId: 'ch1',
    author: { id: 'u1', username: 'author', nickname: '作者' },
    title: '原标题',
    content: '原文内容',
    contentFormat: 'PLAIN',
    createdAt: '2026-12-29T10:00:00Z',
    likeCount: 0,
    commentCount: 0,
    media: [],
    ...overrides,
  } as Post
}

const stubs = {
  UserCardPopover: { template: '<div><slot /></div>' },
  MediaViewer: true,
  QuickCommentSheet: true,
  ShareToDmDialog: true,
}

describe('PostCard 编辑时间与引用', () => {
  it('展示编辑时间与手动引用卡片，普通编辑不误标为后续进展', () => {
    const wrapper = mount(PostCard, {
      props: {
        post: makePost({
          editedAt: '2026-12-30T10:00:00Z',
          references: [
            { id: 'p2', title: '引用目标帖', excerpt: '有新的实质进展', available: true },
            { id: 'p9', title: '不应出现', excerpt: '不应出现', available: false },
          ],
        }),
      },
      global: { stubs },
    })

    expect(wrapper.get('.post-card__edited').text()).toContain('编辑于')
    expect(wrapper.find('.post-references__group--follow-up').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('后续进展')
    const link = wrapper.get('.post-ref--available')
    expect(link.attributes('data-to')).toContain('p2')
    expect(link.text()).toContain('引用目标帖')
    expect(wrapper.get('.post-ref--unavailable').text()).toContain('引用帖子当前不可见或已删除')
    expect(wrapper.text()).not.toContain('不应出现')
    // 引用随帖子响应内联返回，卡片不再逐条请求详情
    expect(mocks.getPost).not.toHaveBeenCalled()
  })

  it('展示系统追加的后续进展：可跳转，不可见时不泄露内容', () => {
    const wrapper = mount(PostCard, {
      props: {
        post: makePost({
          editedAt: '2026-12-30T10:00:00Z',
          followUpReferences: [
            { id: 'f2', title: '后续进展帖', excerpt: '已确认结果', available: true },
            { id: 'f9', title: '不应出现', excerpt: '不应出现', available: false },
          ],
        }),
      },
      global: { stubs },
    })

    expect(wrapper.get('.post-references__group--follow-up').text()).toContain('后续进展')
    const link = wrapper.get('.post-ref--follow-up.post-ref--available')
    expect(link.attributes('data-to')).toContain('f2')
    expect(link.text()).toContain('后续进展帖')
    expect(wrapper.get('.post-ref--unavailable').text()).toContain('后续帖当前不可见或已删除')
    expect(wrapper.text()).not.toContain('不应出现')
    expect(mocks.getPost).not.toHaveBeenCalled()
  })

  it('手动引用与后续进展同时存在时分组展示', () => {
    const wrapper = mount(PostCard, {
      props: {
        post: makePost({
          references: [{ id: 'p2', title: '手动引用', available: true }],
          followUpReferences: [{ id: 'f1', title: '系统后续', available: true }],
        }),
      },
      global: { stubs },
    })

    expect(wrapper.text()).toContain('引用帖子')
    expect(wrapper.text()).toContain('后续进展')
    expect(wrapper.findAll('.post-ref--available')).toHaveLength(2)
    expect(wrapper.findAll('.post-ref--follow-up')).toHaveLength(1)
  })

  it('未编辑且无引用时不渲染编辑时间与引用区块', () => {
    const wrapper = mount(PostCard, {
      props: { post: makePost() },
      global: { stubs },
    })
    expect(wrapper.find('.post-card__edited').exists()).toBe(false)
    expect(wrapper.find('.post-references').exists()).toBe(false)
  })
})
