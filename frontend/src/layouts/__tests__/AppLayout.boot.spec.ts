import { describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import AppLayout from '@/layouts/AppLayout.vue'
import { useAuthStore } from '@/stores/auth'

vi.mock('@/components/Sidebar.vue', () => ({
  default: { name: 'Sidebar', template: '<div class="sidebar-stub" />' },
}))
vi.mock('@/components/ThemeToggle.vue', () => ({
  default: { name: 'ThemeToggle', template: '<div class="theme-toggle-stub" />' },
}))
vi.mock('@/components/AnnouncementBanner.vue', () => ({
  default: { name: 'AnnouncementBanner', template: '<div class="announcement-banner-stub" />' },
}))
vi.mock('@/components/AnnouncementDialog.vue', () => ({
  default: { name: 'AnnouncementDialog', template: '<div class="announcement-dialog-stub" />' },
}))

const stubs = {
  'el-badge': { template: '<span class="el-badge-stub"><slot /></span>' },
}

describe('AppLayout 会话恢复门控', () => {
  it('isReady 前不渲染 Sidebar 与主区内容，只显示骨架占位（防登录态闪烁）', async () => {
    const wrapper = mount(AppLayout, { global: { stubs } })
    const auth = useAuthStore()
    auth.isReady = false
    await nextTick()

    expect(wrapper.find('.sidebar-stub').exists()).toBe(false)
    expect(wrapper.find('.app-layout__sidebar-skeleton').exists()).toBe(true)
    expect(wrapper.find('.app-layout__boot .loading-state').exists()).toBe(true)
    expect(wrapper.find('.announcement-banner-stub').exists()).toBe(false)

    auth.isReady = true
    await nextTick()

    expect(wrapper.find('.sidebar-stub').exists()).toBe(true)
    expect(wrapper.find('.app-layout__sidebar-skeleton').exists()).toBe(false)
    expect(wrapper.find('.app-layout__boot').exists()).toBe(false)
  })

  it('isReady 后直接渲染 Sidebar，无骨架', async () => {
    const wrapper = mount(AppLayout, { global: { stubs } })
    useAuthStore().isReady = true
    await nextTick()
    expect(wrapper.find('.sidebar-stub').exists()).toBe(true)
    expect(wrapper.find('.app-layout__sidebar-skeleton').exists()).toBe(false)
  })
})
