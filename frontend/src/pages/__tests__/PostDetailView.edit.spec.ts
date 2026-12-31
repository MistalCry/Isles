import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { defineComponent, reactive } from 'vue'
import type { Post } from '@/types/models'
import { AppError } from '@/api/client'

const api = vi.hoisted(() => ({
  getPost: vi.fn(),
  updatePost: vi.fn(),
  likePost: vi.fn(),
  unlikePost: vi.fn(),
  countPostShare: vi.fn(),
  getChannel: vi.fn(),
  getChannelPosts: vi.fn(),
  searchPosts: vi.fn(),
}))

const routerMock = vi.hoisted(() => ({
  push: vi.fn(),
  replace: vi.fn(),
  back: vi.fn(),
  currentRoute: { value: { fullPath: '/posts/p1' } },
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
  useRouter: () => routerMock,
}))

vi.mock('@/api', () => ({
  postsApi: {
    getPost: api.getPost,
    updatePost: api.updatePost,
    likePost: api.likePost,
    unlikePost: api.unlikePost,
    countPostShare: api.countPostShare,
  },
  channelsApi: { getChannel: api.getChannel },
  commentsApi: { getComments: vi.fn().mockResolvedValue({ items: [], nextCursor: null }) },
  manageApi: { submitReport: vi.fn() },
  mediaApi: {
    uploadMedia: vi.fn(),
    validateMediaFile: vi.fn(() => null),
    isPreviewUnsupported: vi.fn(() => false),
  },
}))
vi.mock('@/api/channels', () => ({ getChannelPosts: api.getChannelPosts }))
vi.mock('@/api/search', () => ({ searchPosts: api.searchPosts }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => authState }))
vi.mock('@/composables/useAdminAccess', () => ({
  useAdminAccess: () => ({ isAdmin: { value: false }, ensure: vi.fn().mockResolvedValue(undefined) }),
}))

import PostDetailView from '@/pages/PostDetailView.vue'

const DialogStub = defineComponent({
  name: 'ElDialog',
  props: { modelValue: Boolean, title: String },
  emits: ['update:modelValue'],
  template: '<div v-if="modelValue" class="el-dialog-stub"><slot /><slot name="footer" /></div>',
})

const stubs = {
  'el-dialog': DialogStub,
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
    title: '原标题',
    content: '原正文',
    contentFormat: 'PLAIN',
    createdAt: '2026-12-29T10:00:00Z',
    editedAt: '2026-12-30T09:00:00Z',
    references: [
      { id: 'p2', title: '引用目标帖', excerpt: '引用摘要', available: true },
      { id: 'p3', title: '不可用引用', excerpt: '不应出现', available: false },
    ],
    likeCount: 1,
    commentCount: 2,
    media: [],
    ...overrides,
  } as Post
}

async function mountDetail() {
  const wrapper = mount(PostDetailView, { global: { stubs } })
  await flushPromises()
  return wrapper
}

function findButton(wrapper: ReturnType<typeof mount>, text: string) {
  return wrapper.findAll('button').find((button) => button.text().trim() === text)
}

describe('PostDetailView 编辑与引用', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    routeState.params.id = 'p1'
    routeState.query = {}
    routeState.hash = ''
    api.getPost.mockResolvedValue(makePost())
    api.getChannel.mockResolvedValue({ id: 'ch1', name: '测试频道', isJoined: true })
    api.getChannelPosts.mockResolvedValue({ items: [], nextCursor: null })
    api.searchPosts.mockResolvedValue({ items: [], nextCursor: null })
    authState.currentUser = { id: 'u1', username: 'author', nickname: '作者' }
    authState.isAuthenticated = true
  })

  it('作者展示编辑时间与引用卡片，编辑正文时不提交 referencePostIds（保留原引用）', async () => {
    api.updatePost.mockResolvedValue(makePost({ content: '更新后的正文', editedAt: '2026-12-30T10:00:00Z' }))
    const wrapper = await mountDetail()

    expect(wrapper.get('.post-detail__edited').text()).toContain('编辑于')
    expect(wrapper.get('.post-ref--available').text()).toContain('引用目标帖')
    expect(wrapper.text()).not.toContain('不应出现')

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    expect(wrapper.find('.el-dialog-stub').exists()).toBe(true)

    await wrapper.get('.post-detail__edit-body .el-input-stub').setValue('更新后的正文')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()

    expect(api.updatePost).toHaveBeenCalledTimes(1)
    const payload = api.updatePost.mock.calls[0]?.[1] as Record<string, unknown>
    expect(api.updatePost.mock.calls[0]?.[0]).toBe('p1')
    expect(payload).toMatchObject({
      title: '原标题',
      content: '更新后的正文',
      contentFormat: 'PLAIN',
      coverUrl: '',
      media: [],
    })
    // 后端未提供 contentVersion（旧响应）时不发送该字段，保持旧客户端兼容
    expect(payload).not.toHaveProperty('contentVersion')
    expect(payload).not.toHaveProperty('referencePostIds')
    expect(wrapper.get('.post-detail__content').text()).toContain('更新后的正文')
  })

  it('移除引用后以 referencePostIds 提交剩余 ID，全部移除时发送空数组', async () => {
    api.updatePost.mockResolvedValue(makePost({ references: [] }))
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-ref-picker__chip-remove').trigger('click')
    await flushPromises()
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()

    expect((api.updatePost.mock.calls[0]?.[1] as Record<string, unknown>).referencePostIds).toEqual(['p3'])
  })

  it('删除全部引用时发送空数组，并在保存后同步移除引用区块', async () => {
    api.updatePost.mockResolvedValue(makePost({ references: [] }))
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-ref-picker__chip-remove').trigger('click')
    await flushPromises()
    await wrapper.get('.post-ref-picker__chip-remove').trigger('click')
    await flushPromises()
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()

    expect((api.updatePost.mock.calls[0]?.[1] as Record<string, unknown>).referencePostIds).toEqual([])
    expect(wrapper.find('.post-references').exists()).toBe(false)
  })

  it('保存失败时展示内联错误并保留弹窗，可重试成功', async () => {
    api.updatePost
      .mockRejectedValueOnce(new AppError({ code: 'FORBIDDEN', message: '只能编辑自己的帖子', status: 403 }))
      .mockResolvedValueOnce(makePost({ content: '重试后的正文' }))
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-detail__edit-body .el-input-stub').setValue('重试后的正文')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()

    expect(wrapper.get('.post-detail__edit-error').text()).toBe('无权编辑这篇帖子')
    expect(wrapper.find('.el-dialog-stub').exists()).toBe(true)
    expect(wrapper.get('.post-detail__content').text()).toContain('原正文')

    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()
    expect(api.updatePost).toHaveBeenCalledTimes(2)
    expect(wrapper.find('.post-detail__edit-error').exists()).toBe(false)
  })

  it('编辑时通过选择器新增可见帖子引用并随保存提交', async () => {
    api.getPost.mockResolvedValue(makePost({ references: [] }))
    api.getChannelPosts.mockResolvedValue({
      items: [makePost({ id: 'p4', title: '可引用帖', content: '可引用内容' })],
      nextCursor: null,
    })
    api.updatePost.mockResolvedValue(
      makePost({
        references: [{ id: 'p4', title: '可引用帖', excerpt: '可引用内容', available: true }],
      }),
    )
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    const addReference = wrapper.findAll('button').find((button) => button.text().includes('添加引用'))
    await addReference!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-ref-picker__item').trigger('click')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()

    expect((api.updatePost.mock.calls[0]?.[1] as Record<string, unknown>).referencePostIds).toEqual(['p4'])
    expect(wrapper.get('.post-ref--available').text()).toContain('可引用帖')
  })

  it('清空标题时提交空字符串，由后端清除标题', async () => {
    api.updatePost.mockResolvedValue(makePost({ title: null }))
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.el-dialog-stub .el-input-stub').setValue('')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()

    expect((api.updatePost.mock.calls[0]?.[1] as Record<string, unknown>).title).toBe('')
  })

  it('非作者不显示编辑入口', async () => {
    authState.currentUser = { id: 'other-user', username: 'other', nickname: '其他用户' }
    const wrapper = await mountDetail()
    expect(findButton(wrapper, '编辑')).toBeUndefined()
  })

  it('连续编辑两次会同步最新的正文与编辑时间', async () => {
    api.updatePost
      .mockResolvedValueOnce(makePost({ content: '第一次编辑', editedAt: '2026-12-30T09:30:00Z' }))
      .mockResolvedValueOnce(makePost({ content: '第二次编辑', editedAt: '2026-12-30T10:30:00Z' }))
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-detail__edit-body .el-input-stub').setValue('第一次编辑')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()
    expect(wrapper.get('.post-detail__content').text()).toContain('第一次编辑')

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-detail__edit-body .el-input-stub').setValue('第二次编辑')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()

    expect(api.updatePost).toHaveBeenCalledTimes(2)
    expect((api.updatePost.mock.calls[1]?.[1] as Record<string, unknown>).content).toBe('第二次编辑')
    expect(wrapper.get('.post-detail__content').text()).toContain('第二次编辑')
    expect(wrapper.get('.post-detail__edited').text()).toContain('编辑于')
  })

  it('从我的帖子带 edit=1 进入时自动打开编辑弹窗', async () => {
    routeState.query = { edit: '1' }
    api.getPost.mockResolvedValue(makePost({ contentVersion: 3 }))
    api.updatePost.mockResolvedValue(makePost({ contentVersion: 4 }))
    const wrapper = await mountDetail()
    expect(wrapper.find('.el-dialog-stub').exists()).toBe(true)
    expect((wrapper.get('.post-detail__edit-body .el-input-stub').element as HTMLInputElement).value).toBe('原正文')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()
    expect((api.updatePost.mock.calls[0]?.[1] as Record<string, unknown>).contentVersion).toBe(3)
  })

  it('打开编辑时保存 contentVersion 并随 PATCH 回传，连续编辑使用最新版本', async () => {
    api.getPost.mockResolvedValue(makePost({ contentVersion: 4 }))
    api.updatePost
      .mockResolvedValueOnce(makePost({ content: '第一次编辑', contentVersion: 5 }))
      .mockResolvedValueOnce(makePost({ content: '第二次编辑', contentVersion: 6 }))
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-detail__edit-body .el-input-stub').setValue('第一次编辑')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()
    expect((api.updatePost.mock.calls[0]?.[1] as Record<string, unknown>).contentVersion).toBe(4)

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-detail__edit-body .el-input-stub').setValue('第二次编辑')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()
    expect((api.updatePost.mock.calls[1]?.[1] as Record<string, unknown>).contentVersion).toBe(5)
  })

  it('旧页面提交遇 409：保留草稿与弹窗，不自动重试或覆盖，查看最新内容后由用户决定载入', async () => {
    api.getPost.mockReset()
    api.getPost
      .mockResolvedValueOnce(makePost({ content: '页面旧正文', contentVersion: 2 }))
      .mockResolvedValue(
        makePost({
          content: 'AI 追加后的最新正文',
          contentVersion: 5,
          editedAt: '2026-12-31T10:00:00Z',
        }),
      )
    api.updatePost.mockRejectedValue(
      new AppError({ code: 'CONFLICT', message: '帖子已被修改，请刷新后重试', status: 409 }),
    )
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    await wrapper.get('.post-detail__edit-body .el-input-stub').setValue('我的草稿')
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()

    // 409 后不自动重试、不自动拉取、不覆盖草稿
    expect(api.updatePost).toHaveBeenCalledTimes(1)
    expect(api.getPost).toHaveBeenCalledTimes(1)
    expect(wrapper.get('.post-detail__edit-conflict').text()).toContain('帖子已有更新')
    expect(wrapper.get('.post-detail__edit-conflict').text()).toContain('你的修改仍保留在草稿中')
    expect((wrapper.get('.post-detail__edit-body .el-input-stub').element as HTMLInputElement).value).toBe('我的草稿')
    expect(wrapper.get('.post-detail__content').text()).toContain('页面旧正文')
    expect(wrapper.find('.el-dialog-stub').exists()).toBe(true)

    // 用户主动查看最新内容：只对照展示，草稿保持不动
    await findButton(wrapper, '查看最新内容')!.trigger('click')
    await flushPromises()
    expect(api.getPost).toHaveBeenCalledTimes(2)
    expect(wrapper.get('.post-detail__edit-latest').text()).toContain('AI 追加后的最新正文')
    expect((wrapper.get('.post-detail__edit-body .el-input-stub').element as HTMLInputElement).value).toBe('我的草稿')
    expect(api.updatePost).toHaveBeenCalledTimes(1)

    // 用户明确选择载入最新内容后才替换草稿并更新基准版本
    await findButton(wrapper, '载入最新内容替换草稿')!.trigger('click')
    await flushPromises()
    expect((wrapper.get('.post-detail__edit-body .el-input-stub').element as HTMLInputElement).value).toBe(
      'AI 追加后的最新正文',
    )
    expect(wrapper.find('.post-detail__edit-conflict').exists()).toBe(false)

    api.updatePost.mockResolvedValue(makePost({ content: 'AI 追加后的最新正文', contentVersion: 6 }))
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()
    expect(api.updatePost).toHaveBeenCalledTimes(2)
    expect((api.updatePost.mock.calls[1]?.[1] as Record<string, unknown>).contentVersion).toBe(5)
  })

  it('满 10 条手动引用与多次后续进展共存：选择器只管理手动引用，保存不清除后续帖', async () => {
    const manualReferences = Array.from({ length: 10 }, (_, index) => ({
      id: `m${index + 1}`,
      title: `手动引用 ${index + 1}`,
      excerpt: `手动摘要 ${index + 1}`,
      available: true,
    }))
    const followUpReferences = [
      { id: 'f3', title: '第三次后续进展', available: true, createdAt: '2026-12-30T10:00:00Z' },
      { id: 'f2', title: '第二次后续进展', available: true, createdAt: '2026-12-29T10:00:00Z' },
      { id: 'f1', title: '第一次后续进展', available: true, createdAt: '2026-12-28T10:00:00Z' },
    ]
    api.getPost.mockResolvedValue(
      makePost({ references: manualReferences, followUpReferences, contentVersion: 1 }),
    )
    api.updatePost.mockResolvedValue(
      makePost({ references: manualReferences.slice(0, 9), followUpReferences, contentVersion: 2 }),
    )
    const wrapper = await mountDetail()

    await findButton(wrapper, '编辑')!.trigger('click')
    await flushPromises()
    const dialog = wrapper.get('.el-dialog-stub')
    expect(dialog.findAll('.post-ref-picker__chip')).toHaveLength(10)
    expect(dialog.text()).toContain('手动引用 10')
    expect(dialog.text()).not.toContain('后续进展')
    expect(dialog.text()).not.toContain('第三次后续进展')
    const addButton = dialog.findAll('button').find((button) => button.text().includes('添加引用'))!
    expect(addButton.attributes('disabled')).toBeDefined()
    expect(addButton.attributes('title')).toContain('已达到 10 篇手动引用上限')

    // 移除一条手动引用后保存：只提交手动引用 ID，后续帖保持独立
    await dialog.get('.post-ref-picker__chip-remove').trigger('click')
    await flushPromises()
    await findButton(wrapper, '保存')!.trigger('click')
    await flushPromises()
    const payload = api.updatePost.mock.calls[0]?.[1] as Record<string, unknown>
    expect(payload.referencePostIds).toEqual([
      'm2',
      'm3',
      'm4',
      'm5',
      'm6',
      'm7',
      'm8',
      'm9',
      'm10',
    ])
    expect(payload).not.toHaveProperty('followUpReferences')
    expect(JSON.stringify(payload)).not.toContain('f1')

    // 保存后详情仍展示三次后续进展（未被普通编辑清除）
    const followUpGroup = wrapper.get('.post-references__group--follow-up')
    expect(followUpGroup.findAll('.post-ref--follow-up')).toHaveLength(3)
    expect(followUpGroup.text()).toContain('第三次后续进展')
  })

  it('作者看下架帖时评论区显示下架状态而非加载失败', async () => {
    api.getPost.mockResolvedValue(makePost({ status: 'HIDDEN' } as Partial<Post>))
    const wrapper = await mountDetail()
    expect(wrapper.find('.post-detail__hidden-comments').exists()).toBe(true)
    expect(wrapper.text()).not.toContain('加载失败')
    expect(wrapper.findComponent({ name: 'CommentSection' }).exists()).toBe(false)
  })
})
