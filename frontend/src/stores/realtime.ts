import { t } from '@/i18n'
import { ref } from 'vue'
import { defineStore } from 'pinia'
import { Client, ReconnectionTimeMode, type IMessage, type StompSubscription } from '@stomp/stompjs'
import { realtimeApi } from '@/api'
import type { RealtimeEventEnvelope } from '@/api/realtime'
import { useAuthStore } from './auth'
import { useDmStore } from './dm'
import { useNotificationStore } from './notifications'

const CURSOR_PREFIX = 'isles:realtime:cursor:'
const MAX_SEEN_EVENTS = 500
const MAX_CATCHUP_PAGES = 20
const CATCHUP_PAGE_SIZE = 200

/**
 * WebSocket/STOMP 实时通道（docs/02 §5.4、docs/07）：
 * - 端点 /ws，CONNECT 头携带 Bearer accessToken；
 * - 订阅 /user/queue/dm 与 /user/queue/notifications；
 * - 断线由 stompjs 指数退避重连；重连后按事件游标 seq 增量补拉，事件/消息 ID 去重；
 * - 游标存在 sessionStorage（按用户隔离），页面刷新后也能补拉；过期则全量刷新。
 */
export const useRealtimeStore = defineStore('realtime', () => {
  const connected = ref(false)
  const connecting = ref(false)
  const lastError = ref<string | null>(null)
  const lastConnectedAt = ref<number | null>(null)
  const lastEventSeq = ref(0)

  let client: Client | null = null
  /** 连接建立前登记的订阅：连上后自动补订阅（语音房等场景会在连接中就订阅） */
  const pendingSubscriptions: Array<{
    destination: string
    handler: (body: unknown) => void
    handle?: StompSubscription
  }> = []

  /** 每次同步/断开递增，用于丢弃切换账号或断开后迟到的补拉结果。 */
  let syncRun = 0
  /** 已处理事件 ID（有界），用于 WebSocket 与补拉同时到达时去重。 */
  const seenEventIds = new Set<string>()

  function parseBody(message: IMessage): unknown {
    try {
      return JSON.parse(message.body)
    } catch {
      return null
    }
  }

  function cursorKey(userId: string): string {
    return `${CURSOR_PREFIX}${userId}`
  }

  function loadCursor(userId: string): number | null {
    try {
      const raw = sessionStorage.getItem(cursorKey(userId))
      if (raw === null) return null
      const value = Number(raw)
      return Number.isFinite(value) && value >= 0 ? value : null
    } catch {
      return null
    }
  }

  function persistCursor(userId: string, seq: number): void {
    lastEventSeq.value = seq
    try {
      sessionStorage.setItem(cursorKey(userId), String(seq))
    } catch {
      // 隐私模式/存储不可用时仅保留内存游标
    }
  }

  function advanceCursor(seq: number, userId?: string): void {
    if (!Number.isFinite(seq) || seq <= lastEventSeq.value) return
    const id = userId ?? useAuthStore().currentUser?.id
    lastEventSeq.value = seq
    if (id) {
      try {
        sessionStorage.setItem(cursorKey(id), String(seq))
      } catch {
        // ignore
      }
    }
  }

  function rememberEventId(id: string): boolean {
    if (!id) return true
    if (seenEventIds.has(id)) return false
    seenEventIds.add(id)
    if (seenEventIds.size > MAX_SEEN_EVENTS) {
      const oldest = seenEventIds.values().next().value
      if (oldest) seenEventIds.delete(oldest)
    }
    return true
  }

  /**
   * 处理一条实时事件（WebSocket 或补拉）。
   * replay=true 表示补拉历史：会话列表/未读已先以服务端为准，只补当前会话消息，不重复累加未读。
   */
  function handleRealtimeEvent(payload: unknown, options: { replay?: boolean } = {}): void {
    if (!payload || typeof payload !== 'object') return
    const event = payload as RealtimeEventEnvelope
    if (typeof event.seq === 'number') advanceCursor(event.seq)
    if (event.id && !rememberEventId(event.id)) return
    if (event.type === 'DM_MESSAGE' || event.type === 'DM_READ') {
      useDmStore().handleIncoming(event, options)
    } else if (event.type === 'NOTIFICATION'
      || (typeof event.type === 'string' && event.type.startsWith('FRIEND_'))) {
      useNotificationStore().handleIncoming(event)
    }
  }

  async function fullResync(userId: string, run: number): Promise<void> {
    const dm = useDmStore()
    const notifications = useNotificationStore()
    const stale = () => run !== syncRun || useAuthStore().currentUser?.id !== userId
    await Promise.allSettled([
      dm.fetchConversations(true),
      notifications.refreshUnread(),
      notifications.resync(),
    ])
    if (stale()) return
    // 过期游标无法补拉当前会话缺失的消息，重新加载一次服务端历史。
    if (dm.currentConversationId) await dm.loadMessages(dm.currentConversationId)
  }

  async function syncAfterReconnect(): Promise<void> {
    const auth = useAuthStore()
    const dm = useDmStore()
    const notifications = useNotificationStore()
    const userId = auth.currentUser?.id
    if (!userId) return
    const run = ++syncRun
    const stale = () => run !== syncRun || useAuthStore().currentUser?.id !== userId
    try {
      let cursor = loadCursor(userId)
      if (cursor === null) {
        // 首次连接：只取最新游标并全量刷新，不重放历史事件。
        const init = await realtimeApi.getEvents()
        if (stale()) return
        persistCursor(userId, init.nextCursor)
        await fullResync(userId, run)
        return
      }
      lastEventSeq.value = cursor
      // 先取权威会话列表：未读数、最后一条消息以服务端为准，补拉事件不重复累加未读。
      await dm.fetchConversations(true)
      if (stale()) return
      let expired = false
      let pages = 0
      let currentConversationTouched = false
      while (pages < MAX_CATCHUP_PAGES) {
        const page = await realtimeApi.getEvents(cursor, CATCHUP_PAGE_SIZE)
        if (stale()) return
        if (page.expired) {
          persistCursor(userId, page.nextCursor)
          expired = true
          break
        }
        for (const event of page.events) {
          if (stale()) return
          if (event.type === 'DM_MESSAGE' && event.data && typeof event.data === 'object') {
            const data = event.data as { conversationId?: string; senderId?: string }
            if (data.conversationId && data.conversationId === dm.currentConversationId
              && data.senderId !== userId) {
              currentConversationTouched = true
            }
          }
          handleRealtimeEvent(event, { replay: true })
        }
        cursor = Math.max(cursor, page.nextCursor)
        advanceCursor(cursor, userId)
        if (!page.hasMore) break
        pages += 1
      }
      if (stale()) return
      if (expired) {
        await fullResync(userId, run)
        return
      }
      if (currentConversationTouched && dm.currentConversationId) {
        await dm.markConversationRead(dm.currentConversationId)
      }
      // 通知列表若已加载则整体重取，覆盖系统群发等未进入事件日志的通知；未读以服务端为准。
      await Promise.allSettled([dm.refreshUnread(), notifications.resync()])
    } catch {
      if (stale()) return
      // 网络仍不可用：保留游标，下一次重连继续补拉；先做轻量刷新。
      void dm.fetchConversations(true)
      void notifications.refreshUnread()
    }
  }

  function connect(): void {
    const auth = useAuthStore()
    if (!auth.accessToken || typeof window === 'undefined') return
    const connectHeaders = { Authorization: `Bearer ${auth.accessToken}` }
    if (client) {
      // 令牌刷新后更新重连使用的 CONNECT 头
      client.connectHeaders = connectHeaders
      if (client.active || client.connected) return
    }

    connecting.value = true
    lastError.value = null
    const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
    const brokerURL = `${protocol}://${window.location.host}/ws`

    const connection = new Client({
      brokerURL,
      connectHeaders,
      reconnectDelay: 3000,
      reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
      maxReconnectDelay: 60000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        if (connection !== client) return
        connected.value = true
        lastError.value = null
        connecting.value = false
        lastConnectedAt.value = Date.now()
        connection.subscribe('/user/queue/dm', (message) => {
          if (connection === client) handleRealtimeEvent(parseBody(message))
        })
        connection.subscribe('/user/queue/notifications', (message) => {
          if (connection === client) handleRealtimeEvent(parseBody(message))
        })
        for (const entry of pendingSubscriptions) {
          entry.handle = connection.subscribe(entry.destination, (message) => {
            if (connection === client) entry.handler(parseBody(message))
          })
        }
        void syncAfterReconnect()
      },
      onWebSocketClose: () => {
        if (connection !== client) return
        for (const entry of pendingSubscriptions) entry.handle = undefined
        connected.value = false
      },
      onStompError: (frame) => {
        if (connection !== client) return
        lastError.value = frame.headers?.message || t('realtime.connectFailed')
        connected.value = false
        connecting.value = false
      },
      onWebSocketError: () => {
        if (connection !== client) return
        lastError.value = t('realtime.connectRetrying')
        connecting.value = false
      },
    })
    client = connection
    client.activate()
  }

  /**
   * 订阅任意主题（语音房信令/状态）。
   * 未连接时先登记，CONNECTED 后自动补订阅；返回取消函数。
   */
  function subscribe(destination: string, handler: (body: unknown) => void): () => void {
    const entry = { destination, handler } as (typeof pendingSubscriptions)[number]
    pendingSubscriptions.push(entry)
    if (client?.connected) {
      const connection = client
      entry.handle = connection.subscribe(destination, (message) => {
        if (connection === client) handler(parseBody(message))
      })
    }
    return () => {
      if (client?.connected) entry.handle?.unsubscribe()
      entry.handle = undefined
      const index = pendingSubscriptions.indexOf(entry)
      if (index >= 0) pendingSubscriptions.splice(index, 1)
    }
  }

  /** 发送到 /app/**；未连接时直接丢弃（语音房会提示信令未就绪） */
  function publish(destination: string, body: unknown): boolean {
    if (!client?.connected) return false
    client.publish({ destination, body: JSON.stringify(body) })
    return true
  }

  function disconnect(): void {
    syncRun += 1
    if (client) {
      void client.deactivate()
      client = null
    }
    for (const entry of pendingSubscriptions) entry.handle = undefined
    pendingSubscriptions.length = 0
    connected.value = false
    connecting.value = false
  }

  return {
    connected,
    connecting,
    lastError,
    lastConnectedAt,
    lastEventSeq,
    connect,
    disconnect,
    subscribe,
    publish,
    handleRealtimeEvent,
    syncAfterReconnect,
  }
})
