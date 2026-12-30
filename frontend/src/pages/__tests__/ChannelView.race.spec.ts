/* eslint-disable vue/one-component-per-file */
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { defineComponent, reactive } from 'vue'

// 切频道竞态（docs/13 P0-3）：慢网下从 A 切到 B，A 的响应可能后到。
// 页面必须整包丢弃过期响应，否则出现「URL 是 B、内容是 A」。
const mocks = vi.hoisted(() => ({
  getChannel: vi.fn(),
  getPinnedPosts: vi.fn(),
  getBoards: vi.fn(),
  getChannelPosts: vi.fn(),
}))

const routeState = reactive({ params: { id: 'A' } as Record<string, string> })

vi.mock('vue-router', () => ({
  useRoute: () => routeState,
  useRouter: () => ({
    push: vi.fn(),
    replace: vi.fn(),
    currentRoute: { value: { fullPath: '/channels/A' } },
  }),
}))

vi.mock('@/api', () => ({
  channelsApi: {
    getChannel: mocks.getChannel,
    getPinnedPosts: mocks.getPinnedPosts,
    getBoards: mocks.getBoards,
    getChannelPosts: mocks.getChannelPosts,
    joinChannel: vi.fn(),
    leaveChannel: vi.fn(),
  },
}))

vi.mock('@/api/apps', () => ({ listChannelApps: vi.fn().mockResolvedValue([]) }))
vi.mock('@/api/activities', () => ({
  listChannelActivities: vi.fn().mockResolvedValue([]),
  signupActivity: vi.fn(),
  cancelActivitySignup: vi.fn(),
}))

import ChannelView from '@/pages/ChannelView.vue'
import PostComposer from '@/components/PostComposer.vue'

/** 只渲染频道名与置顶帖标题，便于断言「当前到底是哪个频道的数据」 */
const ChannelHeaderStub = defineComponent({
  name: 'ChannelHeader',
  props: { channel: { type: Object, default: null } },
  template: '<div class="channel-header-stub">{{ channel?.name }}</div>',
})

const PostCardStub = defineComponent({
  name: 'PostCard',
  props: { post: { type: Object, default: null } },
  template: '<div class="post-card-stub">{{ post?.title }}</div>',
})

function deferred<T>() {
  let resolve!: (value: T) => void
  const promise = new Promise<T>((res) => {
    resolve = res
  })
  return { promise, resolve }
}

function channel(id: string, name: string) {
  return { id, name, description: '', isJoined: false, memberCount: 0 }
}

let channelCalls: Record<string, ReturnType<typeof deferred<unknown>>>
let pinnedCalls: Record<string, ReturnType<typeof deferred<unknown>>>

async function mountView() {
  const wrapper = mount(ChannelView, {
    global: {
      stubs: {
        ChannelHeader: ChannelHeaderStub,
        PostCard: PostCardStub,
        PostComposer: true,
        SearchPanel: true,
        ChannelAssistantPanel: true,
        ChannelSettingsDialog: true,
      },
    },
  })
  await flushPromises()
  return wrapper
}

beforeEach(() => {
  routeState.params.id = 'A'
  channelCalls = { A: deferred(), B: deferred() }
  pinnedCalls = { A: deferred(), B: deferred() }
  mocks.getChannel.mockImplementation((id: string) => {
    if (!channelCalls[id]) channelCalls[id] = deferred()
    return channelCalls[id].promise
  })
  mocks.getPinnedPosts.mockImplementation((id: string) => {
    if (!pinnedCalls[id]) pinnedCalls[id] = deferred()
    return pinnedCalls[id].promise
  })
  mocks.getBoards.mockResolvedValue([])
  mocks.getChannelPosts.mockResolvedValue({ items: [], nextCursor: null })
})

describe('ChannelView 切频道竞态', () => {
  it('发帖后读取最新总数，较早发帖的迟到计数不能覆盖新值', async () => {
    channelCalls.A.resolve({ ...channel('A', 'A 频道'), postCount: 5 })
    const wrapper = await mountView()
    const count = () => wrapper.get('.channel-about__stats dd').text()
    expect(count()).toBe('5')
    const earlier = deferred<unknown>()
    mocks.getChannel.mockReturnValueOnce(earlier.promise)
    mocks.getChannel.mockResolvedValueOnce({ ...channel('A', 'A 频道'), postCount: 11 })
    const composer = wrapper.getComponent(PostComposer)
    composer.vm.$emit('published', { channelId: 'A', id: 'p1' })
    composer.vm.$emit('published', { channelId: 'A', id: 'p2' })
    await flushPromises()
    expect(count()).toBe('11')
    earlier.resolve({ ...channel('A', 'A 频道'), postCount: 8 })
    await flushPromises()
    expect(count()).toBe('11')
    wrapper.unmount()
  })

  it('A 的响应后到时不会覆盖 B 的频道信息', async () => {
    const wrapper = await mountView()

    // 切到 B（A 的请求还悬着）
    routeState.params.id = 'B'
    await flushPromises()

    // 乱序返回：先 B，后 A
    channelCalls.B.resolve(channel('B', 'B 频道'))
    await flushPromises()
    expect(wrapper.text()).toContain('B 频道')

    channelCalls.A.resolve(channel('A', 'A 频道'))
    await flushPromises()
    expect(wrapper.text()).toContain('B 频道')
    expect(wrapper.text()).not.toContain('A 频道')
  })

  it('P1-1：非成员右栏不再放加入按钮，吸底加入条带移动端专用类', async () => {
    channelCalls.A.resolve(channel('A', 'A 频道'))
    const wrapper = await mountView()
    expect(wrapper.find('.channel-about .join-button').exists()).toBe(false)
    expect(wrapper.find('.channel-about__joined').exists()).toBe(false)
    expect(wrapper.find('.join-prompt--join').exists()).toBe(true)
    wrapper.unmount()
  })

  it('P1-1：已加入时右栏只展示已加入状态标签', async () => {
    channelCalls.A.resolve({ ...channel('A', 'A 频道'), isJoined: true })
    const wrapper = await mountView()
    const tag = wrapper.find('.channel-about__joined')
    expect(tag.exists()).toBe(true)
    expect(tag.text()).toContain('已加入')
    expect(wrapper.find('.channel-about .join-button').exists()).toBe(false)
    wrapper.unmount()
  })

  it('置顶帖同样只认最后一次请求', async () => {
    const wrapper = await mountView()

    routeState.params.id = 'B'
    await flushPromises()

    channelCalls.B.resolve(channel('B', 'B 频道'))
    await flushPromises()

    pinnedCalls.B.resolve([{ id: 'p-b', title: 'B 的置顶' }])
    await flushPromises()
    expect(wrapper.text()).toContain('B 的置顶')

    pinnedCalls.A.resolve([{ id: 'p-a', title: 'A 的置顶' }])
    await flushPromises()
    expect(wrapper.text()).toContain('B 的置顶')
    expect(wrapper.text()).not.toContain('A 的置顶')
  })
})
