import { beforeEach, expect, it, vi } from 'vitest'
import { useAdminAccess } from '../useAdminAccess'

const getAdminIdentity = vi.hoisted(() => vi.fn())
vi.mock('@/pages/admin/adminApi', () => ({ getAdminIdentity }))
const access = useAdminAccess()

beforeEach(() => access.reset())

it('退出后旧账号的迟到响应不能恢复管理员入口或覆盖下一账号', async () => {
  let resolve!: (data: unknown) => void
  getAdminIdentity.mockReturnValueOnce(new Promise(done => { resolve = done }))
  const old = access.ensure()
  access.reset()
  getAdminIdentity.mockResolvedValueOnce({ userId: 'new', admin: false })
  await access.ensure()
  resolve({ userId: 'old', admin: true })
  await old
  expect(access.isAdmin.value).toBe(false)
  expect(access.identity.value?.userId).toBe('new')
})

it('临时请求错误不缓存成功状态，可重新加载', async () => {
  getAdminIdentity.mockRejectedValueOnce(new Error('offline'))
  await access.ensure()
  expect(access.loaded.value).toBe(false)
  getAdminIdentity.mockResolvedValueOnce({ userId: 'new', admin: true })
  await access.ensure()
  expect(access.isAdmin.value).toBe(true)
})
