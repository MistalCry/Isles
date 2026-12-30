import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { reactive, ref } from 'vue'
import type { Post } from '@/types/models'
import { AppError } from '@/api/client'
import type { PostEditHistoryEntry } from '@/api/posts'

const api = vi.hoisted(() => ({
  getPost: vi.fn(),
  updatePost: vi.fn(),
  likePost: vi.fn(),
  unlikePost: vi.fn(),
  countPostShare: vi.fn(),
  getEditHistory: vi.fn(),
  getChannel: vi.fn(),
}))

const adminState = vi.hoisted(() => ({
  isAdmin: false,
  ensure: vi.fn().mockResolvedValue(undefined),
}))

const authState = vi.hoisted(() => ({
  currentUser: { id: 'u1', username: 'author', nickname: '作者' } as
    | { id: string; username: string; nickname?: string }
    | null,
  accessToken: 'token',
  isAuthenticated: true,
  displayName: '作者',
}))

const routeState = reactive({
  params: { id: 'p1' } as Record<string, string>,
  query: {} as Record<string, string>,
  hash: '',
})

vi.mock('vue-router', () => ({
  useRoute: () => routeState,
  useRouter: () => ({ push: vi.fn(), replace: vi.fn(), back: vi.fn() }),
}))

vi.mock('@/api', () => ({
  postsApi: {
    getPost: api.getPost,
    updatePost: api.updatePost,
    likePost: api.likePost,
    unlikePost: api.unlikePost,
    countPostShare: api.countPostShare,
    getEditHistory: api.getEditHistory,
  },
  channelsApi: { getChannel: api.getChannel },
}))

vi.mock('@/stores/auth', () => ({ useAuthStore: () => authState }))
vi.mock('@/composables/useAdminAccess', () => ({
  useAdminAccess: () => ({
    isAdmin: ref(adminState.isAdmin),
    ensure: adminState.ensure,
  }),
}))

import PostDetailView from '@/pages/PostDetailView.vue'

const stubs = {
  CommentSection: true,
  RichTextEditor: true,
  ImageCropUpload: true,
  ReportDialog: true,
  ShareToDmDialog: true,
  MediaViewer: true,
  UserCardPopover: { template: '<div><slot /></div>' },
}

function makePost(overrides: Partial<Post> = {}): Post {
  return {
    id: 'p1',
    channelId: 'ch1',
    channel: { id: 'ch1', name: '测试频道' },
    author: { id: 'u1', username: 'author', nickname: '作者' },
    title: '标题',
    content: '正文',
    contentFormat: 'PLAIN',
    createdAt: '2026-12-29T10:00:00Z',
    editedAt: '2026-12-30T09:00:00Z',
    likeCount: 0,
    commentCount: 0,
    media: [],
    ...overrides,
  } as Post
}

const historyEntries: PostEditHistoryEntry[] = [
  {
    version: 3,
    editorName: '群岛助手',
    editType: 'AI_FOLLOW_UP',
    createdAt: '2026-12-30T09:00:00Z',
    title: '标题（已更新）',
    content: '进展回填后的正文',
  },
  {
    version: 2,
    editorName: '作者',
    editType: 'AUTHOR',
    createdAt: '2026-12-29T12:00:00Z',
    title: '标题',
    content: '作者改过的正文',
  },
]

async function mountDetail() {
  const wrapper = mount(PostDetailView, { global: { stubs } })
  await flushPromises()
  return wrapper
}

describe('PostDetailView 编辑历史', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    adminState.isAdmin = false
    adminState.ensure.mockResolvedValue(undefined)
    authState.currentUser = { id: 'u1', username: 'author', nickname: '作者' }
    authState.isAuthenticated = true
    api.getPost.mockResolvedValue(makePost())
    api.getChannel.mockResolvedValue({ id: 'ch1', name: '测试频道', isJoined: true })
    api.getEditHistory.mockResolvedValue(historyEntries)
  })

  it('作者可点击「编辑于」打开抽屉，列出版本、类型标签与正文', async () => {
    const wrapper = await mountDetail()

    const entry = wrapper.get('button.post-detail__edited--link')
    expect(entry.text()).toContain('编辑于')
    await entry.trigger('click')
    await flushPromises()

    expect(api.getEditHistory).toHaveBeenCalledWith('p1')
    const items = wrapper.findAll('.post-detail__history-item')
    expect(items).toHaveLength(2)
    expect(items[0].text()).toContain('AI 进展回填')
    expect(items[0].text()).toContain('版本 3')
    expect(items[0].text()).toContain('群岛助手')
    expect(items[0].text()).toContain('标题（已更新）')
    expect(items[0].text()).toContain('进展回填后的正文')
    expect(items[1].text()).toContain('作者编辑')
    expect(items[1].text()).toContain('版本 2')
  })

  it('普通读者只看到纯文本「编辑于」，无可点入口', async () => {
    authState.currentUser = { id: 'reader', username: 'reader', nickname: '读者' }
    const wrapper = await mountDetail()

    expect(wrapper.find('button.post-detail__edited--link').exists()).toBe(false)
    expect(wrapper.get('span.post-detail__edited').text()).toContain('编辑于')
    expect(api.getEditHistory).not.toHaveBeenCalled()
  })

  it('平台管理员（非作者）也可打开编辑历史', async () => {
    authState.currentUser = { id: 'admin1', username: 'admin', nickname: '管理员' }
    adminState.isAdmin = true
    const wrapper = await mountDetail()

    const entry = wrapper.get('button.post-detail__edited--link')
    await entry.trigger('click')
    await flushPromises()
    expect(wrapper.findAll('.post-detail__history-item')).toHaveLength(2)
  })

  it('接口 403 时降级为空状态，不报错', async () => {
    api.getEditHistory.mockRejectedValue(
      new AppError({ code: 'FORBIDDEN', message: '无权查看', status: 403 }),
    )
    const wrapper = await mountDetail()

    await wrapper.get('button.post-detail__edited--link').trigger('click')
    await flushPromises()

    expect(wrapper.findAll('.post-detail__history-item')).toHaveLength(0)
    expect(wrapper.get('.post-detail__history').text()).toContain('暂无编辑历史')
    expect(wrapper.find('.el-alert-stub').exists()).toBe(false)
  })

  it('快照格式与现帖不同时按快照自己的 contentFormat 渲染', async () => {
    // 现帖为 PLAIN；快照一是 HTML（应渲染标签），快照二是 PLAIN（应转义标签）
    api.getEditHistory.mockResolvedValue([
      {
        version: 3,
        editorName: '作者',
        editType: 'AUTHOR',
        createdAt: '2026-12-30T09:00:00Z',
        title: '标题',
        content: '<p><strong>旧版富文本</strong></p>',
        contentFormat: 'HTML',
      },
      {
        version: 2,
        editorName: '作者',
        editType: 'AUTHOR',
        createdAt: '2026-12-29T12:00:00Z',
        title: '标题',
        content: '<b>纯文本快照</b>',
        contentFormat: 'PLAIN',
      },
    ] satisfies PostEditHistoryEntry[])
    const wrapper = await mountDetail()

    await wrapper.get('button.post-detail__edited--link').trigger('click')
    await flushPromises()

    const bodies = wrapper.findAll('.post-detail__history-body')
    expect(bodies).toHaveLength(2)
    expect(bodies[0].html()).toContain('<strong>旧版富文本</strong>')
    expect(bodies[0].html()).not.toContain('&lt;strong&gt;')
    expect(bodies[1].html()).toContain('&lt;b&gt;纯文本快照&lt;/b&gt;')
    expect(bodies[1].find('b').exists()).toBe(false)
  })

  it('快照缺 contentFormat 时回退按现帖格式渲染', async () => {
    api.getPost.mockResolvedValue(makePost({ contentFormat: 'HTML', content: '<p>正文</p>' }))
    api.getEditHistory.mockResolvedValue([
      {
        version: 2,
        editorName: '作者',
        editType: 'AUTHOR',
        createdAt: '2026-12-29T12:00:00Z',
        title: '标题',
        content: '<p><em>无格式字段的快照</em></p>',
      },
    ] satisfies PostEditHistoryEntry[])
    const wrapper = await mountDetail()

    await wrapper.get('button.post-detail__edited--link').trigger('click')
    await flushPromises()

    const body = wrapper.get('.post-detail__history-body')
    expect(body.html()).toContain('<em>无格式字段的快照</em>')
    expect(body.html()).not.toContain('&lt;em&gt;')
  })

  it('无历史时显示空状态文案', async () => {
    api.getEditHistory.mockResolvedValue([])
    const wrapper = await mountDetail()

    await wrapper.get('button.post-detail__edited--link').trigger('click')
    await flushPromises()

    expect(wrapper.get('.post-detail__history').text()).toContain('暂无编辑历史')
  })
})
