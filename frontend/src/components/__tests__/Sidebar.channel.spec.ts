import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { nextTick } from 'vue'
import { expect, it, vi } from 'vitest'
import { useChannelStore } from '@/stores/channel'
import type { ChannelSummary } from '@/types/models'
import Sidebar from '../Sidebar.vue'

vi.mock('vue-router', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vue-router')>()),
  useRoute: () => ({ name: 'channel', params: { id: 'new' } }),
}))

it('频道详情晚到时只定位当前路由的频道', async () => {
  const wrapper = mount(Sidebar, {
    global: {
      stubs: {
        ProfileEditDialog: true, CreateChannelDialog: true, UserAvatar: true,
        ElBadge: true, ElDropdown: true, ElDropdownMenu: true, ElDropdownItem: true,
      },
    },
  })
  const channel = useChannelStore()
  channel.setCurrentChannel({ id: 'old', name: 'Old' })
  await nextTick()
  const scroll = vi.spyOn(Element.prototype, 'scrollIntoView').mockImplementation(() => {})
  try {
    expect(wrapper.find('.channel-item.is-active').exists()).toBe(false)
    channel.setCurrentChannel({ id: 'new', name: 'New' })
    await nextTick()
    expect(wrapper.get('.channel-item.is-active').text()).toBe('New')
    expect(scroll).toHaveBeenCalledWith({ block: 'nearest' })
  } finally {
    scroll.mockRestore()
    wrapper.unmount()
  }
})

it('清空账号后不复用旧的频道请求，旧结果不能覆盖新账号', async () => {
  const channel = useChannelStore(createPinia())
  const api = await import('@/api/channels')
  const get = vi.spyOn(api, 'getMyChannels')
  let finish!: (items: ChannelSummary[]) => void
  get.mockReturnValueOnce(new Promise(resolve => { finish = resolve }))
  get.mockResolvedValueOnce([{ id: 'new', name: 'New' }])
  try {
    const pending = channel.fetchMyChannels()
    channel.clear()
    const current = channel.fetchMyChannels()
    expect(get).toHaveBeenCalledTimes(2)
    await current
    finish([{ id: 'old', name: 'Old' }])
    await pending
    expect(channel.myChannels.map(item => item.id)).toEqual(['new'])
  } finally {
    get.mockRestore()
  }
})
