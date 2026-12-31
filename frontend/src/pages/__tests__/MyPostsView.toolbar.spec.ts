import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import type { Post } from '@/types/models'

const mocks = vi.hoisted(() => ({
  getMyPosts: vi.fn(),
  requestPostReview: vi.fn(),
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
  postsApi: { requestPostReview: mocks.requestPostReview },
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

function makePost(overrides: Partial<Post> = {}): Post {
  return {
    id: 'p1',
    channelId: 'ch1',
    channel: { id: 'ch1', name: '测试频道' },
    author: { id: 'u1', username: 'author', nickname: '作者' },
    title: '正常帖子',
    content: '正文',
    contentFormat: 'PLAIN',
    createdAt: '2026-12-29T10:00:00Z',
    likeCount: 1,
    commentCount: 2,
    media: [],
    status: 'PUBLISHED',
    ...overrides,
  } as Post
}

const stubs = {
  'el-pagination': {
    props: ['total', 'currentPage', 'pageSize', 'pageSizes', 'layout'],
    template: '<div class="pager-stub" :data-total="total" :data-layout="layout" />',
  },
  'el-dropdown': true,
  'el-dropdown-menu': true,
  'el-dropdown-item': true,
}

describe('MyPostsView 工具栏与分页', () => {
  beforeEach(() => {
    mocks.getMyPosts.mockReset()
    mocks.push.mockReset()
    mocks.replace.mockReset()
    mocks.query = {}
    mocks.getMyPosts.mockResolvedValue({ items: [makePost()], total: 1 })
  })

  it('从 URL query 恢复筛选/排序/分页并传给接口', async () => {
    mocks.query = { q: '关键词', status: 'HIDDEN', channel: 'ch1', sort: 'views', page: '2', size: '10' }
    mount(MyPostsView, { global: { stubs } })
    await flushPromises()

    expect(mocks.getMyPosts).toHaveBeenCalledWith({
      page: 2,
      size: 10,
      channelId: 'ch1',
      status: 'HIDDEN',
      keyword: '关键词',
      sort: 'views',
    })
  })

  it('非法 query 值回退默认，不传给接口', async () => {
    mocks.query = { status: 'DELETED', sort: 'hot', page: '-3', size: '999' }
    mount(MyPostsView, { global: { stubs } })
    await flushPromises()

    expect(mocks.getMyPosts).toHaveBeenCalledWith({
      page: 1,
      size: 20,
      channelId: undefined,
      status: undefined,
      keyword: undefined,
      sort: 'latest',
    })
  })

  it('总数不超过一页时分页也常显（含总数与每页条数）', async () => {
    const wrapper = mount(MyPostsView, { global: { stubs } })
    await flushPromises()

    const pager = wrapper.get('.pager-stub')
    expect(pager.attributes('data-total')).toBe('1')
    expect(pager.attributes('data-layout')).toContain('total')
    expect(pager.attributes('data-layout')).toContain('sizes')
  })

  it('已下架帖子有醒目标记、原因与编辑/申请复审入口，无查看入口', async () => {
    mocks.getMyPosts.mockResolvedValue({
      items: [
        makePost(),
        makePost({ id: 'p2', title: '被下架的帖子', status: 'HIDDEN', moderationReason: '含违规内容', canRequestReview: true }),
      ],
      total: 2,
    })
    const wrapper = mount(MyPostsView, { global: { stubs } })
    await flushPromises()

    expect(wrapper.text()).toContain('已下架')
    expect(wrapper.text()).toContain('仅你自己可见')
    expect(wrapper.text()).toContain('含违规内容')
    const viewButtons = wrapper.findAll('button').filter((button) => button.text().trim() === '查看')
    const editButtons = wrapper.findAll('button').filter((button) => button.text().trim() === '编辑')
    expect(viewButtons).toHaveLength(1)
    expect(editButtons).toHaveLength(2)
    const reviewButtons = wrapper
      .findAll('button')
      .filter((button) => button.text().includes('申请复审'))
    expect(reviewButtons).toHaveLength(1)
    expect(reviewButtons[0].attributes('disabled')).toBeUndefined()
  })

  it('筛选无结果时空状态带清除筛选，点击后重置并同步 URL', async () => {
    mocks.query = { q: '不存在', status: 'HIDDEN' }
    mocks.getMyPosts.mockResolvedValue({ items: [], total: 0 })
    const wrapper = mount(MyPostsView, { global: { stubs } })
    await flushPromises()

    expect(wrapper.text()).toContain('清除筛选')
    const clear = wrapper.findAll('button').find((button) => button.text().includes('清除筛选'))
    await clear!.trigger('click')
    await flushPromises()

    expect(mocks.replace).toHaveBeenCalledWith({ query: {} })
    expect(mocks.getMyPosts).toHaveBeenLastCalledWith({
      page: 1,
      size: 20,
      channelId: undefined,
      status: undefined,
      keyword: undefined,
      sort: 'latest',
    })
  })

  it('无帖子且无筛选时空状态引导去动态，不显示清除筛选', async () => {
    mocks.getMyPosts.mockResolvedValue({ items: [], total: 0 })
    const wrapper = mount(MyPostsView, { global: { stubs } })
    await flushPromises()

    expect(wrapper.text()).toContain('还没有发过帖子')
    expect(wrapper.text()).not.toContain('清除筛选')
    expect(wrapper.find('.pager-stub').exists()).toBe(false)
  })
})
