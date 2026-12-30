import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useNotificationStore } from '../notifications'

const api = vi.hoisted(() => ({
  listNotifications: vi.fn(),
  markNotificationRead: vi.fn(),
  markAllNotificationsRead: vi.fn(),
  getUnreadCount: vi.fn(),
}))
vi.mock('@/api', () => ({ notificationsApi: api }))

beforeEach(() => {
  setActivePinia(createPinia())
  api.listNotifications.mockResolvedValue({ items: [] })
  api.getUnreadCount.mockResolvedValue(0)
})

describe('通知中心', () => {
  it('推送遵循频道与类型筛选，好友关系事件与持久通知不重复计数', async () => {
    const store = useNotificationStore()
    await store.fetchNotifications({ channelId: 'a', type: 'MENTION' })
    store.handleIncoming({ type: 'FRIEND_REQUEST', data: { id: '1' } })
    store.handleIncoming({ type: 'NOTIFICATION', data: { id: '2', channelId: 'b', type: 'MENTION' } })
    store.handleIncoming({ id: '3', channelId: 'a', type: 'SYSTEM' })
    store.handleIncoming({ id: '4', channelId: 'a', type: 'MENTION' })
    expect(store.items.map(i => i.id)).toEqual(['4'])
    expect(store.unreadCount).toBe(3)
    await store.markAllRead()
    expect(api.markAllNotificationsRead).toHaveBeenCalledWith('a')
  })

  it('标记失败保留未读，成功后从仅未读列表移除', async () => {
    const store = useNotificationStore()
    await store.fetchNotifications({ unreadOnly: true })
    store.handleIncoming({ id: '1', type: 'SYSTEM' })
    api.markNotificationRead.mockRejectedValueOnce(new Error('offline'))
    await expect(store.markRead('1')).rejects.toThrow('offline')
    expect(store.items[0].read).toBe(false)
    expect(store.unreadCount).toBe(1)
    await store.markRead('1')
    expect(store.items).toHaveLength(0)
    expect(store.unreadCount).toBe(0)
  })
})
