import { flushPromises, shallowMount } from '@vue/test-utils'
import { reactive } from 'vue'
import { expect, it, vi } from 'vitest'
import SearchView from '../SearchView.vue'

const query = reactive({ scope: 'channel', q: 'AI', channelId: 'a' })
const api = vi.hoisted(() => ({ searchAll: vi.fn(), getChannel: vi.fn() }))
vi.mock('@/api', () => ({ searchApi: api, channelsApi: api }))
vi.mock('vue-router', async importOriginal => ({
  ...(await importOriginal<typeof import('vue-router')>()),
  useRoute: () => ({ query }),
}))

it('切换频道时同一关键词重新查询，旧响应不能覆盖频道名和计数', async () => {
  let stale!: (value: unknown) => void
  const old = new Promise(resolve => { stale = resolve })
  const result = (count: number) => ({ channels: [], posts: [{ id: 'p1', title: 'AI', likeCount: count }], channelTotal: 0, postTotal: 1 })
  api.getChannel.mockReturnValueOnce(old.then(() => ({ name: 'Old channel' }))).mockResolvedValue({ name: 'New channel' })
  api.searchAll.mockReturnValueOnce(old.then(() => result(0))).mockResolvedValue(result(7))
  const view = shallowMount(SearchView, {
    global: { stubs: { PostCard: { props: ['post'], template: '<div>posts={{post.likeCount}}</div>' } } },
  })
  query.channelId = 'b'
  await flushPromises()
  stale(null)
  await flushPromises()
  expect(api.searchAll).toHaveBeenLastCalledWith('AI', { scope: 'channel', channelId: 'b' })
  expect(view.text()).toContain('New channel')
  expect(view.text()).toContain('posts=7')
  view.unmount()
})
