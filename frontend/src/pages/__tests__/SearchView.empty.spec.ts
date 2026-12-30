import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia, type Pinia } from 'pinia'
import { reactive } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import SearchView from '../SearchView.vue'
import { useAuthStore } from '@/stores/auth'

// P1-3：搜索页未输入/无结果时不能只有居中空卡片，
// 必须有下一步动作（去热门讨论），登录用户另有推荐频道填充。
const query = reactive<Record<string, string>>({})
const push = vi.fn()
const api = vi.hoisted(() => ({
  searchAll: vi.fn(),
  searchChannels: vi.fn(),
  searchPosts: vi.fn(),
  getChannel: vi.fn(),
  getRecommendations: vi.fn(),
}))
vi.mock('@/api', () => ({
  searchApi: api,
  channelsApi: api,
  feedApi: { getRecommendations: api.getRecommendations },
}))
vi.mock('vue-router', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vue-router')>()),
  useRoute: () => ({ query }),
  useRouter: () => ({ push, replace: vi.fn() }),
}))

let pinia: Pinia

function mountView() {
  return mount(SearchView, {
    global: {
      plugins: [pinia],
      stubs: {
        SearchPanel: true,
        PostCard: true,
        ChannelCard: {
          props: ['channel'],
          template: '<div class="channel-card-stub">{{ channel.name }}</div>',
        },
      },
    },
  })
}

function login(): void {
  const auth = useAuthStore()
  auth.accessToken = 'test-token'
  auth.currentUser = { id: 'u1', username: 'tester', nickname: '测试员' } as never
}

beforeEach(() => {
  for (const key of Object.keys(query)) delete query[key]
  push.mockClear()
  api.searchAll.mockReset()
  api.getRecommendations.mockReset()
  pinia = createPinia()
  setActivePinia(pinia)
})

describe('SearchView 空状态（P1-3）', () => {
  it('游客未输入关键词：有去热门讨论的下一步，不请求推荐', async () => {
    const view = mountView()
    await flushPromises()
    const hotButton = view.findAll('button').find((b) => b.text().includes('热门讨论'))
    expect(hotButton).toBeTruthy()
    await hotButton!.trigger('click')
    expect(push).toHaveBeenCalledWith({ name: 'hot' })
    expect(api.getRecommendations).not.toHaveBeenCalled()
    expect(view.find('.search-discovery').exists()).toBe(false)
    view.unmount()
  })

  it('登录用户未输入关键词：下方展示推荐频道填充', async () => {
    login()
    api.getRecommendations.mockResolvedValue([
      { channel: { id: 'c1', name: '推荐频道甲' }, reason: '活跃' },
    ])
    const view = mountView()
    await flushPromises()
    expect(api.getRecommendations).toHaveBeenCalled()
    const discovery = view.find('.search-discovery')
    expect(discovery.exists()).toBe(true)
    expect(discovery.text()).toContain('频道推荐')
    expect(discovery.text()).toContain('推荐频道甲')
    view.unmount()
  })

  it('登录用户搜索无结果：空状态带热门入口且展示推荐频道', async () => {
    login()
    query.q = '不存在的词'
    api.searchAll.mockResolvedValue({ channels: [], posts: [] })
    api.getRecommendations.mockResolvedValue([
      { channel: { id: 'c2', name: '推荐频道乙' }, reason: '活跃' },
    ])
    const view = mountView()
    await flushPromises()
    expect(view.text()).toContain('推荐频道乙')
    const hotButton = view.findAll('button').find((b) => b.text().includes('热门讨论'))
    expect(hotButton).toBeTruthy()
    view.unmount()
  })
})
