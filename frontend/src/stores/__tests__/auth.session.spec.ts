import { beforeEach, expect, it, vi } from 'vitest'
import { useAuthStore } from '../auth'
import { pinia } from '@/stores'
import { getAccessToken, getSessionVersion } from '@/api/token'
import { refreshForRetry } from '@/api/client'

const api = vi.hoisted(() => ({ refreshAccessToken: vi.fn(), login: vi.fn() }))
vi.mock('@/api', () => ({ authApi: api }))

const auth = useAuthStore(pinia)
beforeEach(async () => {
  vi.clearAllMocks()
  auth.clearSession()
  api.login.mockResolvedValue({ accessToken: 'current', user: { id: 'user' } })
  await auth.login({ username: 'sample', password: 'sample' })
})

it('401 和直接刷新共享一次令牌换发，迟到的旧令牌请求复用结果', async () => {
  const version = getSessionVersion()
  api.refreshAccessToken.mockResolvedValue('fresh')
  const calls = await Promise.all([
    auth.refresh(), auth.refresh(), refreshForRetry(version, 'Bearer current'),
  ])
  expect(calls).toEqual(['fresh', 'fresh', 'fresh'])
  expect(api.refreshAccessToken).toHaveBeenCalledOnce()
})

it('旧账号刷新结果和请求不能进入新会话', async () => {
  const version = getSessionVersion()
  let finish!: (value: string) => void
  api.refreshAccessToken.mockReturnValueOnce(new Promise(done => { finish = done }))
  const pending = auth.refresh()
  auth.clearSession()
  api.login.mockResolvedValueOnce({ accessToken: 'other', user: { id: 'other' } })
  await auth.login({ username: 'other', password: 'sample' })
  finish('stale')
  expect(await pending).toBeNull()
  expect(await refreshForRetry(version, 'Bearer current')).toBeNull()
  expect(getAccessToken()).toBe('other')
})
