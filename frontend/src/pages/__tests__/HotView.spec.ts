import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { useChannelStore } from '@/stores/channel'
import { toChannelRecommendation } from '@/api/adapters'
import type { CurrentUser } from '@/types/models'
import HotView from '@/pages/HotView.vue'
import ChannelJoinButton from '@/components/ChannelJoinButton.vue'

const api = vi.hoisted(() => ({
  getHot: vi.fn(),
  getRecommendations: vi.fn(),
  joinChannel: vi.fn(),
  getMyChannels: vi.fn(),
}))

vi.mock('@/api', () => ({ feedApi: api, channelsApi: api }))

function signIn(id: string) {
  const auth = useAuthStore()
  auth.accessToken = 'token-' + id
  auth.currentUser = { id } as CurrentUser
}

function channel(name: string) {
  return toChannelRecommendation({ channelId: 'c', name, memberCount: 5, postCount: 17 })
}

beforeEach(() => {
  vi.clearAllMocks()
  api.getHot.mockResolvedValue({ items: [] })
  api.getRecommendations.mockResolvedValue([channel('B')])
})

afterEach(() => {
  useAuthStore().clearSession()
  useAuthStore().isReady = false
  useChannelStore().clear()
})

describe('HotView 推荐栏', () => {
  it('登录恢复前不误报游客，恢复后仅游客看到登录入口，登录后自动加载', async () => {
    const wrapper = mount(HotView, { shallow: true })
    const auth = useAuthStore()
    const panel = wrapper.get('.recommendation-panel')
    expect(panel.text()).not.toContain('登录')
    auth.isReady = true
    await flushPromises()
    expect(panel.text()).toContain('登录后')
    expect(panel.text()).not.toContain('浏览行为')
    expect(api.getRecommendations).not.toHaveBeenCalled()
    signIn('one')
    await flushPromises()
    expect(api.getRecommendations).toHaveBeenCalledTimes(1)
    expect(panel.text()).not.toContain('登录')
    expect(panel.text()).toContain('5 成员')
    expect(panel.text()).toContain('17 帖子')
    auth.clearSession()
    await flushPromises()
    expect(panel.text()).not.toContain('17 帖子')
    expect(panel.text()).toContain('登录后')
    wrapper.unmount()
  })

  it('切换账户时丢弃晚到的旧推荐，令牌刷新不重载列表', async () => {
    let finish!: (value: unknown) => void
    api.getRecommendations.mockReturnValueOnce(new Promise(resolve => { finish = resolve }))
    const wrapper = mount(HotView, { shallow: true })
    signIn('one')
    await nextTick()
    signIn('two')
    await flushPromises()
    finish([channel('A')])
    useAuthStore().accessToken = 'renewed'
    await flushPromises()
    expect(api.getRecommendations).toHaveBeenCalledTimes(2)
    expect(wrapper.get('.recommendation-item strong').text()).toBe('B')
    wrapper.unmount()
  })

  it('加入后显示服务端返回的最新成员数', async () => {
    const joined = { id: 'c', name: 'B', memberCount: 8, postCount: 18 }
    api.joinChannel.mockResolvedValue(joined)
    api.getMyChannels.mockResolvedValue([joined])
    const wrapper = mount(HotView, { shallow: true })
    signIn('one')
    await flushPromises()
    await wrapper.findComponent(ChannelJoinButton).vm.$emit('join')
    await flushPromises()
    expect(wrapper.get('.recommendation-item').text()).toContain('8 成员')
    expect(wrapper.get('.recommendation-item').text()).toContain('18 帖子')
    wrapper.unmount()
  })
})
