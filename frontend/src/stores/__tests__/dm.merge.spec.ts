import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

// 私信「拉取覆盖推送」（docs/13 P0-5）：
// loadMessages(reset) 期间收到 WS 推送时，旧快照不能把刚到的消息抹掉。
const mocks = vi.hoisted(() => ({
  getMessages: vi.fn(),
  getConversations: vi.fn(),
  getConversation: vi.fn(),
  setConversationMuted: vi.fn(),
  getUnreadCount: vi.fn(),
  markConversationRead: vi.fn(),
}))

vi.mock('@/api', () => ({
  dmApi: {
    getMessages: mocks.getMessages,
    getConversations: mocks.getConversations,
    getConversation: mocks.getConversation,
    setConversationMuted: mocks.setConversationMuted,
    getUnreadCount: mocks.getUnreadCount,
    markConversationRead: mocks.markConversationRead,
    sendMessage: vi.fn(),
    createConversation: vi.fn(),
  },
}))

import { useDmStore } from '@/stores/dm'

function deferred<T>() {
  let resolve!: (value: T) => void
  const promise = new Promise<T>((res) => {
    resolve = res
  })
  return { promise, resolve }
}

function message(id: string, content: string) {
  return {
    id,
    conversationId: 'conv-1',
    senderId: 'peer',
    content,
    createdAt: '2026-11-17T10:00:00.000Z',
  }
}

beforeEach(() => {
  vi.clearAllMocks()
  setActivePinia(createPinia())
  mocks.getUnreadCount.mockResolvedValue(0)
  mocks.markConversationRead.mockResolvedValue(undefined)
  mocks.getConversations.mockResolvedValue({ items: [], nextCursor: null })
})

describe('dm store：reset 拉取与 WS 推送', () => {
  it('只有对方的消息增加未读，免打扰会话保留局部未读，重复推送不累计', async () => {
    const store = useDmStore()
    store.conversations = [{ id: 'conv-1', peer: { id: 'peer' }, unreadCount: 0 } as never]
    store.handleIncoming({ type: 'DM_MESSAGE', data: message('m1', '一') })
    store.handleIncoming({ type: 'DM_MESSAGE', data: message('m1', '一') })
    store.handleIncoming({ message: { ...message('m2', '二'), senderId: 'self' } })
    expect(store.unreadCount).toBe(1)
    expect(store.conversations[0].unreadCount).toBe(1)
    mocks.setConversationMuted.mockResolvedValueOnce({ muted: true })
    await store.setMuted('conv-1', true)
    expect(mocks.setConversationMuted).toHaveBeenCalledWith('conv-1', true)
    store.handleIncoming({ message: message('m3', '三') })
    expect(store.unreadCount).toBe(0)
    expect(store.conversations[0].unreadCount).toBe(2)
  })

  it('活跃会话自动已读，离开后新消息不再自动已读', () => {
    const store = useDmStore()
    store.conversations = [{ id: 'conv-1', peer: { id: 'peer' }, unreadCount: 0 } as never]
    store.currentConversationId = 'conv-1'
    store.handleIncoming({ message: message('m1', '一') })
    expect(mocks.markConversationRead).toHaveBeenCalledWith('conv-1')
    store.closeConversation()
    store.handleIncoming({ message: message('m2', '二') })
    expect(mocks.markConversationRead).toHaveBeenCalledTimes(1)
    expect(store.unreadCount).toBe(1)
  })

  it('已读回执只更新对方已读时间之前的本人消息，不重置列表', () => {
    const store = useDmStore()
    store.currentConversationId = 'conv-1'
    store.messages = [
      { ...message('m1', '一'), senderId: 'me', read: false },
      { ...message('m2', '二'), senderId: 'me', createdAt: '2026-11-17T10:01:00Z', read: false },
      { ...message('m3', '三'), read: false },
    ] as never
    store.handleIncoming({
      type: 'DM_READ',
      data: { readerId: 'peer', conversationId: 'conv-1', readAt: '2026-11-17T10:00:30Z' },
    })
    expect(store.messages.map(m => m.read)).toEqual([true, false, false])
    expect(mocks.getConversations).not.toHaveBeenCalled()
  })

  it('深链接的会话在首屏外，重拉首屏后仍可见', async () => {
    const store = useDmStore()
    mocks.getConversation.mockResolvedValueOnce({ id: 'conv-1', peer: { id: 'peer' }, unreadCount: 2 })
    mocks.getMessages.mockResolvedValueOnce({ items: [], nextCursor: null })
    await store.loadMessages('conv-1')
    await store.fetchConversations()
    expect(store.currentConversation?.id).toBe('conv-1')
    expect(store.currentConversation?.unreadCount).toBe(0)
  })

  it('退出登录后迟到的未读数不污染新账号', async () => {
    const store = useDmStore()
    const deferredCount = deferred<number>()
    mocks.getUnreadCount.mockReturnValueOnce(deferredCount.promise)
    const loading = store.refreshUnread()
    store.clear()
    deferredCount.resolve(10)
    await loading
    expect(store.unreadCount).toBe(0)
  })
  it('拉取期间收到的推送消息不会被旧快照抹掉', async () => {
    const pending = deferred<unknown>()
    mocks.getMessages.mockReturnValueOnce(pending.promise)

    const store = useDmStore()
    store.conversations = [{ id: 'conv-1', peer: { id: 'peer' }, unreadCount: 0 } as never]

    const loading = store.loadMessages('conv-1', true)
    // 请求还没回来，推送先到
    store.handleIncoming({ message: message('m-new', '刚收到的新消息') })

    pending.resolve({ items: [message('m-old', '更早的一条')], nextCursor: null })
    await loading

    const contents = store.messages.map((item) => item.content)
    expect(contents).toContain('更早的一条')
    expect(contents).toContain('刚收到的新消息')
    // 新消息排在末尾（消息列表是「旧 → 新」）
    expect(contents[contents.length - 1]).toBe('刚收到的新消息')
  })

  it('服务端已包含该消息时不会重复', async () => {
    const pending = deferred<unknown>()
    mocks.getMessages.mockReturnValueOnce(pending.promise)

    const store = useDmStore()
    store.conversations = [{ id: 'conv-1', peer: { id: 'peer' }, unreadCount: 0 } as never]

    const loading = store.loadMessages('conv-1', true)
    store.handleIncoming({ message: message('m-1', '同一条消息') })

    pending.resolve({ items: [message('m-1', '同一条消息')], nextCursor: null })
    await loading

    expect(store.messages.filter((item) => item.id === 'm-1')).toHaveLength(1)
  })
})
