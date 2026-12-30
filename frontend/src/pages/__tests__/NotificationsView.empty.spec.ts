import { flushPromises, mount } from '@vue/test-utils'
import { ref } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import NotificationsView from '../NotificationsView.vue'

// P1-3：通知页空状态必须有下一步动作，不能整页空白。
const push = vi.fn()
const replace = vi.fn()
const store = vi.hoisted(() => ({
  items: null as unknown,
  loading: null as unknown,
  error: null as unknown,
  unreadCount: null as unknown,
  hasMore: null as unknown,
  fetchNotifications: vi.fn().mockResolvedValue(undefined),
  markRead: vi.fn(),
  markAllRead: vi.fn(),
  loadMore: vi.fn(),
}))
vi.mock('@/stores/notifications', () => ({ useNotificationStore: () => store }))
vi.mock('@/api', () => ({ channelsApi: { getChannel: vi.fn() } }))
vi.mock('vue-router', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vue-router')>()),
  useRoute: () => ({ query: {} }),
  useRouter: () => ({ push, replace }),
}))

beforeEach(() => {
  store.items = ref([])
  store.loading = ref(false)
  store.error = ref(null)
  store.unreadCount = ref(0)
  store.hasMore = ref(false)
  push.mockClear()
  replace.mockClear()
})

describe('NotificationsView 空状态（P1-3）', () => {
  it('无通知时展示去热门讨论与去发现频道两个下一步', async () => {
    const view = mount(NotificationsView)
    await flushPromises()
    const buttons = view.findAll('button')
    const hotButton = buttons.find((b) => b.text().includes('热门讨论'))
    const exploreButton = buttons.find((b) => b.text().includes('去发现频道'))
    expect(hotButton).toBeTruthy()
    expect(exploreButton).toBeTruthy()
    await hotButton!.trigger('click')
    expect(push).toHaveBeenCalledWith({ name: 'hot' })
    await exploreButton!.trigger('click')
    expect(push).toHaveBeenCalledWith({ name: 'search' })
    view.unmount()
  })
})
