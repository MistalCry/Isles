import { t } from '@/i18n'
import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { dmApi } from '@/api'
import { resolveErrorMessage } from '@/api/client'
import { toDmMessage } from '@/api/adapters'
import type { DmConversation, DmMessage } from '@/types/models'
import type { SendDmMessagePayload } from '@/api/dm'

/**
 * 私信状态：会话列表、当前会话消息、未读数。
 * 实时消息（/user/queue/dm）由 stores/realtime 转给 handleIncoming；断线后 REST 补拉。
 */
export const useDmStore = defineStore('dm', () => {
  const conversations = ref<DmConversation[]>([])
  const loading = ref(false)
  const error = ref<string | null>(null)
  const hasMore = ref(false)
  const unreadCount = ref(0)
  const currentConversationId = ref('')

  const messages = ref<DmMessage[]>([])
  const messagesLoading = ref(false)
  const messagesError = ref<string | null>(null)
  const messagesHasMore = ref(false)
  const sending = ref(false)

  let conversationCursor: string | null = null
  let messageCursor: string | null = null
  let conversationSeq = 0
  let messageSeq = 0
  let unreadSeq = 0
  let session = 0

  const currentConversation = computed(
    () => conversations.value.find((item) => item.id === currentConversationId.value) ?? null,
  )

  async function fetchConversations(reset = true): Promise<void> {
    loading.value = true
    error.value = null
    if (reset) {
      conversationCursor = null
    }
    const seq = ++conversationSeq
    try {
      const page = await dmApi.getConversations(reset ? null : conversationCursor)
      if (seq !== conversationSeq) return
      const active = currentConversation.value
      const combined = reset ? page.items : [...conversations.value, ...page.items]
      if (active && !combined.some(item => item.id === active.id)) combined.push(active)
      conversations.value = [...new Map(combined.map(item => [item.id, item])).values()]
      conversationCursor = page.nextCursor ?? null
      hasMore.value = Boolean(conversationCursor)
      void refreshUnread()
    } catch (err) {
      if (seq !== conversationSeq) return
      error.value = resolveErrorMessage(err, t('dm.share.loadFailed'))
    } finally {
      if (seq === conversationSeq) loading.value = false
    }
  }

  async function loadMoreConversations(): Promise<void> {
    if (!hasMore.value || loading.value) return
    await fetchConversations(false)
  }

  async function refreshUnread(): Promise<void> {
    const seq = ++unreadSeq
    const count = await dmApi.getUnreadCount()
    if (seq === unreadSeq) unreadCount.value = count
  }

  async function setMuted(id: string, muted: boolean): Promise<void> {
    const owner = session
    const updated = await dmApi.setConversationMuted(id, muted)
    if (owner !== session) return
    const target = conversations.value.find(item => item.id === id)
    if (target) target.muted = updated.muted
    await refreshUnread()
  }

  async function createConversation(userId: string): Promise<DmConversation> {
    const owner = session
    const conversation = await dmApi.createConversation(userId)
    if (owner === session) upsertConversation(conversation)
    return conversation
  }

  /** 打开与指定用户的会话：已存在直接复用，否则创建。 */
  async function openConversationWithUser(userId: string): Promise<DmConversation> {
    const existing = conversations.value.find((item) => item.peer.id === userId)
    if (existing) return existing
    return createConversation(userId)
  }

  function upsertConversation(conversation: DmConversation): void {
    const index = conversations.value.findIndex((item) => item.id === conversation.id)
    if (index >= 0) {
      conversations.value[index] = { ...conversations.value[index], ...conversation }
    } else {
      conversations.value = [conversation, ...conversations.value]
    }
    conversations.value = [...conversations.value].sort(
      (a, b) => new Date(b.updatedAt ?? 0).getTime() - new Date(a.updatedAt ?? 0).getTime(),
    )
  }

  async function loadMessages(conversationId: string, reset = true): Promise<void> {
    currentConversationId.value = conversationId
    messagesLoading.value = true
    messagesError.value = null
    if (reset) {
      messages.value = []
      messageCursor = null
      messagesHasMore.value = false
    }
    const seq = ++messageSeq
    try {
      // 深链接可能指向列表第一页之外的会话。先拿到会话再加载并标记已读。
      if (!currentConversation.value) {
        const detail = await dmApi.getConversation(conversationId)
        if (seq !== messageSeq) return
        if (!currentConversation.value) upsertConversation(detail)
      }
      const page = await dmApi.getMessages(conversationId, reset ? null : messageCursor)
      if (seq !== messageSeq) return
      // reset 拉取期间可能收到 WS 推送（已 append 到本地）：以服务端列表打底，
      // 再把「本地有、服务端没有」的在途消息补在后面，否则刚收到的消息会凭空消失。
      messages.value = reset ? mergeInFlight(page.items, messages.value) : [...page.items, ...messages.value]
      messageCursor = page.nextCursor ?? null
      messagesHasMore.value = Boolean(messageCursor)
      if (reset) {
        void markConversationRead(conversationId)
      }
    } catch (err) {
      if (seq !== messageSeq) return
      messagesError.value = resolveErrorMessage(err, t('dm.loadFailed'))
    } finally {
      if (seq === messageSeq) messagesLoading.value = false
    }
  }

  async function loadOlderMessages(): Promise<void> {
    if (!messagesHasMore.value || messagesLoading.value || !currentConversationId.value) return
    await loadMessages(currentConversationId.value, false)
  }

  async function sendMessage(conversationId: string, payload: SendDmMessagePayload): Promise<DmMessage> {
    const owner = session
    sending.value = true
    try {
      const message = await dmApi.sendMessage(conversationId, payload)
      if (owner !== session) return message
      appendMessage(message)
      const conversation = conversations.value.find((item) => item.id === conversationId)
      if (conversation) {
        upsertConversation({ ...conversation, lastMessage: message, updatedAt: message.createdAt })
      }
      return message
    } finally {
      if (owner === session) sending.value = false
    }
  }

  async function markConversationRead(conversationId: string): Promise<void> {
    const owner = session
    try {
      await dmApi.markConversationRead(conversationId)
    } catch {
      if (owner === session) void fetchConversations()
      return
    }
    if (owner !== session) return
    if (currentConversation.value?.id === conversationId) currentConversation.value.unreadCount = 0
    void refreshUnread()
  }

  function closeConversation(): void {
    messageSeq++
    currentConversationId.value = ''
    messages.value = []
    messagesLoading.value = false
    messagesError.value = null
    messagesHasMore.value = false
    messageCursor = null
  }

  function appendMessage(message: DmMessage): void {
    if (!message.id || messages.value.some((item) => item.id === message.id)) return
    if (message.conversationId === currentConversationId.value) {
      messages.value = [...messages.value, message]
    }
  }

  /**
   * 合并「拉取期间新到的消息」：服务端列表打底，本地独有的按到达顺序追加在末尾。
   * 消息列表是「旧 → 新」排列，所以新消息放后面才是正确位置。
   */
  function mergeInFlight(serverItems: DmMessage[], localItems: DmMessage[]): DmMessage[] {
    if (localItems.length === 0) return serverItems
    const serverIds = new Set(serverItems.map((item) => item.id))
    const inFlight = localItems.filter((item) => item.id && !serverIds.has(item.id))
    return inFlight.length === 0 ? serverItems : [...serverItems, ...inFlight]
  }

  /**
   * 实时私信：兼容裸消息与 { message } 包装；不在会话列表的会话触发补拉。
   * replay=true 表示断线补拉：会话列表与未读已先以服务端为准，这里只补当前会话消息。
   */
  function handleIncoming(payload: unknown, options: { replay?: boolean } = {}): void {
    const raw = (payload ?? {}) as Record<string, unknown>
    const source = raw.message ?? raw.data ?? payload
    if (raw.type === 'DM_READ') {
      const receipt = source as { conversationId: string; readerId: string; readAt: string }
      if (!receipt || receipt.conversationId !== currentConversationId.value) return
      for (const item of messages.value) {
        if (item.senderId !== receipt.readerId && Date.parse(item.createdAt) <= Date.parse(receipt.readAt)) {
          item.read = true
        }
      }
      return
    }
    const message = toDmMessage(source)
    if (!message.id) {
      void fetchConversations(true)
      return
    }
    if (!message.conversationId) return
    const conversation = conversations.value.find((item) => item.id === message.conversationId)
    if (!conversation) {
      if (options.replay) {
        // 首次列表可能未包含该会话：补拉一次列表；消息会在下次打开会话时由服务端历史带回。
        void fetchConversations(true)
      } else {
        void fetchConversations(true).then(() => handleIncoming(payload))
      }
      return
    }
    const fromPeer = message.senderId === conversation.peer.id
    const duplicate = conversation.lastMessage?.id === message.id
    if (message.conversationId === currentConversationId.value) {
      appendMessage(message)
      if (!options.replay && fromPeer && !duplicate && (!messagesLoading.value || messageCursor)) {
        void markConversationRead(message.conversationId)
      }
    } else if (!options.replay && fromPeer && !duplicate && !message.read) {
      conversation.unreadCount += 1
      if (!conversation.muted) {
        unreadSeq++
        unreadCount.value += 1
      }
    }
    if (!options.replay) {
      upsertConversation({ ...conversation, lastMessage: message, updatedAt: message.createdAt })
    }
  }

  function clear(): void {
    session++
    unreadSeq++
    closeConversation()
    loading.value = false
    sending.value = false
    conversations.value = []
    unreadCount.value = 0
    error.value = null
    hasMore.value = false
    conversationCursor = null
    conversationSeq += 1
  }

  return {
    conversations,
    currentConversation,
    currentConversationId,
    loading,
    error,
    hasMore,
    unreadCount,
    messages,
    messagesLoading,
    messagesError,
    messagesHasMore,
    sending,
    fetchConversations,
    loadMoreConversations,
    refreshUnread,
    createConversation,
    openConversationWithUser,
    loadMessages,
    loadOlderMessages,
    sendMessage,
    setMuted,
    closeConversation,
    markConversationRead,
    handleIncoming,
    clear,
  }
})
