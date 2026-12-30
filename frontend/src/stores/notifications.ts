import { t } from '@/i18n'
import { ref } from 'vue'
import { defineStore } from 'pinia'
import { notificationsApi } from '@/api'
import { resolveErrorMessage } from '@/api/client'
import { toNotification } from '@/api/adapters'
import type { NotificationItem, NotificationQuery } from '@/types/models'

/**
 * 通知中心状态：列表、未读角标、已读；实时消息由 stores/realtime 转发到 handleIncoming。
 */
export const useNotificationStore = defineStore('notifications', () => {
  const items = ref<NotificationItem[]>([])
  const loading = ref(false)
  const error = ref<string | null>(null)
  const unreadCount = ref(0)
  const hasMore = ref(false)

  let cursor: string | null = null
  let activeQuery: NotificationQuery = {}
  let requestSeq = 0
  let unreadSeq = 0
  let session = 0

  async function fetchNotifications(query: NotificationQuery = {}, reset = true): Promise<void> {
    if (reset) {
      activeQuery = { ...query }
      cursor = null
      items.value = []
      hasMore.value = false
      error.value = null
    }
    const seq = ++requestSeq
    loading.value = true
    try {
      const page = await notificationsApi.listNotifications({
        ...activeQuery,
        cursor: reset ? null : cursor,
      })
      if (seq !== requestSeq) return
      // 请求期间新到的通知排在快照前面，避免推送被覆盖或重复。
      const seen = new Set(items.value.map(item => item.id))
      items.value = [...items.value, ...page.items.filter(item => !seen.has(item.id))]
      cursor = page.nextCursor ?? null
      hasMore.value = Boolean(cursor)
      error.value = null
      void refreshUnread()
    } catch (err) {
      if (seq !== requestSeq) return
      error.value = resolveErrorMessage(err, t('notification.loadFailed'))
    } finally {
      if (seq === requestSeq) loading.value = false
    }
  }

  async function loadMore(): Promise<void> {
    if (!hasMore.value || loading.value) return
    await fetchNotifications(activeQuery, false)
  }

  async function refreshUnread(): Promise<void> {
    const seq = ++unreadSeq
    const count = await notificationsApi.getUnreadCount()
    if (seq === unreadSeq) unreadCount.value = count
  }

  /**
   * 断线重连后的权威校正：未读数始终重取；通知列表已加载过则整体重取，
   * 覆盖系统群发等未写入事件日志的通知。
   */
  async function resync(): Promise<void> {
    await refreshUnread()
    if (items.value.length > 0 || cursor !== null || Object.keys(activeQuery).length > 0) {
      await fetchNotifications(activeQuery, true)
    }
  }

  async function markRead(id: string): Promise<void> {
    const target = items.value.find((item) => item.id === id)
    if (!target || target.read) return
    await notificationsApi.markNotificationRead(id)
    if (target.read || !items.value.includes(target)) return
    target.read = true
    unreadSeq++
    unreadCount.value = Math.max(0, unreadCount.value - 1)
    if (activeQuery.unreadOnly) {
      items.value = items.value.filter(item => item.id !== id)
      if (!items.value.length && hasMore.value) await loadMore()
    }
  }

  async function markAllRead(): Promise<void> {
    const owner = session
    const query = activeQuery
    await notificationsApi.markAllNotificationsRead(query.channelId)
    if (owner !== session) return
    if (query === activeQuery) await fetchNotifications(query)
    else await refreshUnread()
  }

  /** 实时通知（/user/queue/notifications）：兼容裸通知对象与 { notification } 包装。 */
  function handleIncoming(payload: unknown): void {
    const raw = (payload ?? {}) as Record<string, unknown>
    // 好友关系事件与 NOTIFICATION 共用队列；关系 ID 不是可标记已读的通知 ID。
    if (typeof raw.type === 'string' && raw.type.startsWith('FRIEND_')) return
    const source = raw.notification ?? raw.data ?? payload
    const item = toNotification(source)
    if (!item.id || items.value.some(existing => existing.id === item.id)) return
    if (!item.read) {
      unreadSeq++
      unreadCount.value += 1
    }
    if (activeQuery.channelId && item.channelId !== activeQuery.channelId) return
    if (activeQuery.type && item.type !== activeQuery.type) return
    if (activeQuery.unreadOnly && item.read) return
    items.value = [item, ...items.value]
  }

  function clear(): void {
    session++
    unreadSeq++
    activeQuery = {}
    items.value = []
    unreadCount.value = 0
    hasMore.value = false
    cursor = null
    error.value = null
    loading.value = false
    requestSeq += 1
  }

  return {
    items,
    loading,
    error,
    unreadCount,
    hasMore,
    fetchNotifications,
    loadMore,
    refreshUnread,
    resync,
    markRead,
    markAllRead,
    handleIncoming,
    clear,
  }
})
