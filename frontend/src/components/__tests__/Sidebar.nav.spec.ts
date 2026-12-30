import { mount } from '@vue/test-utils'
import { nextTick, reactive } from 'vue'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { setLocale } from '@/i18n'
import { useAuthStore } from '@/stores/auth'
import Sidebar from '../Sidebar.vue'

const routeState = vi.hoisted(() => ({
  current: null as null | { name: string; params: Record<string, string>; meta: { navKey?: string } },
}))

vi.mock('vue-router', async (importOriginal) => ({
  ...(await importOriginal<typeof import('vue-router')>()),
  useRoute: () => routeState.current,
  useRouter: () => ({ push: vi.fn() }),
}))

vi.mock('@/api/channels', () => ({
  getMyChannels: vi.fn().mockResolvedValue([]),
}))

vi.mock('@/composables/useAdminAccess', async () => {
  const { ref } = await import('vue')
  return {
    useAdminAccess: () => ({ isAdmin: ref(false), ensure: vi.fn(), reset: vi.fn() }),
  }
})

const ElDropdownStub = {
  name: 'ElDropdown',
  props: ['trigger', 'placement', 'popperClass'],
  emits: ['command'],
  template: '<div class="el-dropdown-stub"><slot /><slot name="dropdown" /></div>',
}
const ElDropdownItemStub = {
  name: 'ElDropdownItem',
  props: ['command', 'divided'],
  template:
    '<button class="el-dropdown-item-stub" :data-command="command" :data-divided="divided ? \'1\' : undefined"><slot /></button>',
}

function setRoute(name: string, navKey?: string): void {
  routeState.current = reactive({ name, params: {}, meta: { navKey } })
}

async function mountSidebar(authenticated = false) {
  const wrapper = mount(Sidebar, {
    attachTo: document.body,
    global: {
      stubs: {
        ProfileEditDialog: true,
        CreateChannelDialog: true,
        UserAvatar: true,
        ElBadge: true,
        ElDropdown: ElDropdownStub,
        ElDropdownMenu: { template: '<div class="el-dropdown-menu-stub"><slot /></div>' },
        ElDropdownItem: ElDropdownItemStub,
      },
    },
  })
  const auth = useAuthStore()
  if (!authenticated) {
    auth.accessToken = null
    auth.currentUser = null
    await nextTick()
  }
  if (authenticated) {
    auth.accessToken = 'test-token'
    auth.currentUser = {
      id: 'u1',
      username: 'mistalcry',
      nickname: 'MistalCry',
      signature: '',
      avatarUrl: null,
    } as never
    await nextTick()
  }
  return wrapper
}

afterEach(() => {
  setLocale('zh-CN')
})

describe('侧边栏导航高亮', () => {
  it.each([
    ['feed', 'feed'],
    ['hot', 'hot'],
    ['search', 'search'],
    ['notifications', 'notifications'],
    ['ai', 'ai'],
  ])('%s 页只高亮自己的主导航项', async (name, navKey) => {
    setRoute(name, navKey)
    const wrapper = await mountSidebar(true)
    const active = wrapper.findAll('.nav-item.is-active')
    expect(active).toHaveLength(1)
    expect(active[0].attributes('aria-current')).toBe('page')
    wrapper.unmount()
  })

  it('我的频道页不高亮热门，只高亮查看全部频道', async () => {
    setRoute('my-channels', 'my-channels')
    const wrapper = await mountSidebar(true)
    expect(wrapper.findAll('.nav-item.is-active')).toHaveLength(0)
    expect(wrapper.find('.section-more.is-active').exists()).toBe(true)
    wrapper.unmount()
  })

  it('私信页不高亮通知，只高亮查看全部私信', async () => {
    setRoute('messages', 'messages')
    const wrapper = await mountSidebar(true)
    expect(wrapper.findAll('.nav-item.is-active')).toHaveLength(0)
    const active = wrapper.findAll('.section-more.is-active')
    expect(active).toHaveLength(1)
    wrapper.unmount()
  })

  it('频道页不高亮搜索', async () => {
    setRoute('channel', 'channels')
    const wrapper = await mountSidebar(true)
    expect(wrapper.findAll('.nav-item.is-active')).toHaveLength(0)
    wrapper.unmount()
  })

  it.each([
    ['post', 'none'],
    ['friends', 'none'],
    ['manage', 'none'],
  ])('%s 页明确不高亮任何主导航', async (name, navKey) => {
    setRoute(name, navKey)
    const wrapper = await mountSidebar(true)
    expect(wrapper.findAll('.nav-item.is-active')).toHaveLength(0)
    expect(wrapper.findAll('[aria-current="page"]')).toHaveLength(0)
    wrapper.unmount()
  })

  it('我的帖子页只高亮我的帖子', async () => {
    setRoute('my-posts', 'my-posts')
    const wrapper = await mountSidebar(true)
    const active = wrapper.findAll('.nav-item.is-active')
    expect(active).toHaveLength(1)
    expect(active[0].text()).toContain('我的帖子')
    wrapper.unmount()
  })

  it('点击主导航后按钮失焦，不留焦点残留', async () => {
    setRoute('feed', 'feed')
    const wrapper = await mountSidebar(true)
    const hot = wrapper.findAll('.nav-item').find((item) => item.text().includes('热门'))
    expect(hot).toBeTruthy()
    const el = hot!.element as HTMLElement
    el.focus()
    expect(document.activeElement).toBe(el)
    await hot!.trigger('click')
    expect(document.activeElement).not.toBe(el)
    wrapper.unmount()
  })
})

describe('语言切换单行入口', () => {
  it('游客也可见，当前语言打勾标记，切换后入口文案更新', async () => {
    setRoute('hot', 'hot')
    const wrapper = await mountSidebar(false)
    const entry = wrapper.find('.language-entry')
    expect(entry.exists()).toBe(true)
    expect(entry.text()).toContain('简体中文')

    const items = wrapper.findAll('.el-dropdown-item-stub')
    expect(items.map((item) => item.attributes('data-command'))).toEqual(['zh-CN', 'en-US'])
    expect(items[0].classes()).toContain('is-current-language')
    expect(items[1].classes()).not.toContain('is-current-language')

    const dropdown = wrapper.findComponent(ElDropdownStub)
    dropdown.vm.$emit('command', 'en-US')
    await nextTick()
    expect(wrapper.find('.language-entry').text()).toContain('English')
    wrapper.unmount()
  })

  it('用户菜单不再平铺语言项，且有分组分隔', async () => {
    setRoute('feed', 'feed')
    const wrapper = await mountSidebar(true)
    const commands = wrapper
      .findAll('.el-dropdown-item-stub')
      .map((item) => item.attributes('data-command'))
    expect(commands).not.toContain('lang-zh-CN')
    expect(commands).not.toContain('lang-en-US')
    const divided = wrapper
      .findAllComponents(ElDropdownItemStub)
      .filter((item) => item.props('divided') !== undefined)
      .map((item) => item.props('command'))
    expect(divided).toContain('profile')
    // 用户菜单向右展开，不遮挡上方语言行；语言菜单向上展开
    const placements = wrapper.findAllComponents(ElDropdownStub).map((d) => d.props('placement'))
    expect(placements).toContain('right-end')
    expect(placements).toContain('top-start')
    expect(divided).toContain('logout')
    wrapper.unmount()
  })
})

