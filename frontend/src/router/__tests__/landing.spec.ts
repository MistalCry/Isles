import { beforeEach, describe, expect, it, vi } from 'vitest'
import router from '@/router'

const session = vi.hoisted(() => ({ bootstrap: vi.fn(), isAuthenticated: false }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => session }))
vi.mock('@/pages/FeedView.vue', () => ({ default: { template: '<div />' } }))
vi.mock('@/pages/HotView.vue', () => ({ default: { template: '<div />' } }))

describe('首页按恢复后的会话分流', () => {
  beforeEach(() => {
    session.bootstrap.mockReset()
    session.isAuthenticated = false
  })

  it('游客直接看到热门，保留入口参数和锚点', async () => {
    await router.push('/?from=invite#topic')
    expect(router.currentRoute.value.fullPath).toBe('/hot?from=invite#topic')
  })

  it('等待 Cookie 恢复，已登录时进入动态', async () => {
    session.bootstrap.mockImplementation(async () => {
      await Promise.resolve()
      session.isAuthenticated = true
    })
    await router.push('/')
    expect(router.currentRoute.value.name).toBe('feed')
  })

  it('直接访问动态或热门不被首页规则改写', async () => {
    await router.push('/feed?explicit=1')
    expect(router.currentRoute.value.name).toBe('feed')
    session.isAuthenticated = true
    await router.push('/hot')
    expect(router.currentRoute.value.name).toBe('hot')
  })
})
