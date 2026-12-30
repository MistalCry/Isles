import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, expect, it, vi } from 'vitest'
import { useRealtimeStore } from '../realtime'

const ws = vi.hoisted(() => ({
  subscribe: vi.fn(),
  fetchConversations: vi.fn(),
  refreshUnread: vi.fn(),
  resync: vi.fn(),
  loadMessages: vi.fn(),
  markConversationRead: vi.fn(),
  handleIncoming: vi.fn(),
  currentConversationId: '',
  onConnect: () => {},
  onWebSocketClose: () => {},
}))
const eventsApi = vi.hoisted(() => ({
  getEvents: vi.fn(),
}))
const auth = vi.hoisted(() => ({
  accessToken: 'token',
  currentUser: { id: 'u1' } as { id: string } | null,
}))
vi.mock('@/api', () => ({ realtimeApi: eventsApi }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => auth }))
vi.mock('@/stores/dm', () => ({ useDmStore: () => ws }))
vi.mock('@/stores/notifications', () => ({ useNotificationStore: () => ws }))
vi.mock('@stomp/stompjs', () => ({
  ReconnectionTimeMode: { EXPONENTIAL: 1 },
  Client: class {
    connected = true
    subscribe = ws.subscribe
    constructor(options: object) { Object.assign(ws, options) }
    activate() { ws.onConnect() }
    deactivate() {}
  },
}))

function page(events: unknown[], nextCursor: number, hasMore = false, expired = false) {
  return { events, nextCursor, hasMore, expired }
}

beforeEach(() => {
  setActivePinia(createPinia())
  sessionStorage.clear()
  ws.subscribe.mockReset()
  ws.fetchConversations.mockReset().mockResolvedValue(undefined)
  ws.refreshUnread.mockReset().mockResolvedValue(undefined)
  ws.resync.mockReset().mockResolvedValue(undefined)
  ws.loadMessages.mockReset().mockResolvedValue(undefined)
  ws.markConversationRead.mockReset().mockResolvedValue(undefined)
  ws.handleIncoming.mockReset()
  ws.currentConversationId = ''
  eventsApi.getEvents.mockReset()
  auth.currentUser = { id: 'u1' }
})

it('重连时恢复连接前后登记的订阅，并在离开后停止恢复', () => {
  eventsApi.getEvents.mockResolvedValue(page([], 0))
  const store = useRealtimeStore()
  const cancelFirst = store.subscribe('/topic/first', vi.fn())
  store.connect()
  const cancelLast = store.subscribe('/topic/last', vi.fn())
  ws.onWebSocketClose()
  ws.onConnect()
  const count = (id: string) => ws.subscribe.mock.calls.filter(([topic]) => topic === id).length
  expect(count('/topic/first')).toBe(2)
  expect(count('/topic/last')).toBe(2)
  cancelFirst()
  cancelLast()
  ws.onWebSocketClose()
  ws.onConnect()
  expect(count('/topic/first')).toBe(2)
  expect(count('/topic/last')).toBe(2)
  store.disconnect()
  ws.onConnect()
  expect(store.connected).toBe(false)
})

it('首次连接初始化游标并全量刷新，不重放历史事件', async () => {
  eventsApi.getEvents.mockResolvedValue(page([], 30))
  const store = useRealtimeStore()

  await store.syncAfterReconnect()

  expect(eventsApi.getEvents).toHaveBeenCalledWith()
  expect(ws.fetchConversations).toHaveBeenCalledWith(true)
  expect(ws.refreshUnread).toHaveBeenCalled()
  expect(ws.resync).toHaveBeenCalled()
  expect(ws.handleIncoming).not.toHaveBeenCalled()
  expect(store.lastEventSeq).toBe(30)
  expect(sessionStorage.getItem('isles:realtime:cursor:u1')).toBe('30')
})

it('重连后按游标增量补拉并分发 DM 与通知，游标推进且持久化', async () => {
  sessionStorage.setItem('isles:realtime:cursor:u1', '10')
  const dmEvent = { id: 'e1', type: 'DM_MESSAGE', seq: 11, data: { conversationId: 'c1', senderId: 'u2' } }
  const dmRead = { id: 'e2', type: 'DM_READ', seq: 12, data: { conversationId: 'c1', readerId: 'u2' } }
  const note = { id: 'e3', type: 'NOTIFICATION', seq: 13, data: { id: 'n1' } }
  eventsApi.getEvents.mockResolvedValue(page([dmEvent, dmRead, note], 13))
  const store = useRealtimeStore()

  await store.syncAfterReconnect()

  expect(eventsApi.getEvents).toHaveBeenCalledWith(10, 200)
  expect(ws.handleIncoming).toHaveBeenCalledWith(dmEvent, { replay: true })
  expect(ws.handleIncoming).toHaveBeenCalledWith(dmRead, { replay: true })
  expect(ws.handleIncoming).toHaveBeenCalledWith(note)
  expect(ws.fetchConversations).toHaveBeenCalledWith(true)
  expect(store.lastEventSeq).toBe(13)
  expect(sessionStorage.getItem('isles:realtime:cursor:u1')).toBe('13')
})

it('WebSocket 与补拉重复投递按事件 ID 去重，但仍推进游标', async () => {
  sessionStorage.setItem('isles:realtime:cursor:u1', '10')
  const dmEvent = { id: 'e1', type: 'DM_MESSAGE', seq: 11, data: { conversationId: 'c1', senderId: 'u2' } }
  eventsApi.getEvents.mockResolvedValue(page([dmEvent], 11))
  const store = useRealtimeStore()
  await store.syncAfterReconnect()
  expect(ws.handleIncoming).toHaveBeenCalledTimes(1)

  store.handleRealtimeEvent(dmEvent)
  expect(ws.handleIncoming).toHaveBeenCalledTimes(1)

  store.handleRealtimeEvent({ id: 'e9', type: 'DM_MESSAGE', seq: 20, data: { conversationId: 'c1', senderId: 'u2' } })
  expect(ws.handleIncoming).toHaveBeenCalledTimes(2)
  expect(store.lastEventSeq).toBe(20)
  expect(sessionStorage.getItem('isles:realtime:cursor:u1')).toBe('20')
})

it('游标过期时更新到最新游标并全量重载当前会话', async () => {
  sessionStorage.setItem('isles:realtime:cursor:u1', '5')
  ws.currentConversationId = 'c1'
  eventsApi.getEvents.mockResolvedValue(page([], 99, false, true))
  const store = useRealtimeStore()

  await store.syncAfterReconnect()

  expect(ws.fetchConversations).toHaveBeenCalledWith(true)
  expect(ws.loadMessages).toHaveBeenCalledWith('c1')
  expect(store.lastEventSeq).toBe(99)
  expect(sessionStorage.getItem('isles:realtime:cursor:u1')).toBe('99')
})

it('切换账号后丢弃迟到的补拉结果', async () => {
  sessionStorage.setItem('isles:realtime:cursor:u1', '10')
  let resolveEvents: (value: unknown) => void = () => {}
  eventsApi.getEvents.mockReturnValue(new Promise(resolve => { resolveEvents = resolve }))
  const store = useRealtimeStore()
  const pending = store.syncAfterReconnect()
  await Promise.resolve()
  auth.currentUser = { id: 'u2' }
  resolveEvents(page([{ id: 'e1', type: 'DM_MESSAGE', seq: 11, data: { conversationId: 'c1', senderId: 'u2' } }], 11))
  await pending

  expect(ws.handleIncoming).not.toHaveBeenCalled()
  expect(sessionStorage.getItem('isles:realtime:cursor:u1')).toBe('10')
})
