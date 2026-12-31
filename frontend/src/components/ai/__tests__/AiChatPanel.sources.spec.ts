import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { defineComponent } from 'vue'

// 来源引用回归（用户实测）：工具模式下后端先推 meta（关键词兜底来源），检索完成后再推 sources（真实命中）。
// 前端必须让 sources 事件「整体替换」meta 里的兜底来源；只有没收到 sources 事件时（关闭工具调用）才回落到 meta。
const mocks = vi.hoisted(() => ({
  streamChat: vi.fn(),
  createConversation: vi.fn(),
  listConversations: vi.fn(),
  listMessages: vi.fn(),
  getAiStatus: vi.fn(),
  listAiModels: vi.fn(),
}))

vi.mock('@/api/ai', () => ({
  getAiStatus: mocks.getAiStatus,
  listAiModels: mocks.listAiModels,
  listConversations: mocks.listConversations,
  listMessages: mocks.listMessages,
  createConversation: mocks.createConversation,
  streamChat: mocks.streamChat,
  stopMessage: vi.fn().mockResolvedValue(undefined),
  deleteConversation: vi.fn(),
  renameConversation: vi.fn(),
  regenerateChat: vi.fn(),
  editAndResend: vi.fn(),
}))

vi.mock('@/stores/auth', () => ({
  useAuthStore: () => ({ isAuthenticated: true }),
}))

import AiChatPanel from '@/components/ai/AiChatPanel.vue'

const META_SOURCES = [{ postId: '01POSTMETA0000000000000000', title: '关键词兜底来源' }]
const TOOL_SOURCES = [{ postId: '01POSTTOOL0000000000000000', title: '工具真实命中来源' }]

/** 把消息对象上的 sources 标题渲染出来，便于断言「界面最终用了哪批来源」 */
const AiMessageItemStub = defineComponent({
  name: 'AiMessageItem',
  props: { message: Object, streaming: Boolean },
  template: `<div class="msg-stub" :data-role="message.role" :data-id="message.id">
    <span class="msg-stub__content">{{ message.content }}</span>
    <span class="msg-stub__sources">{{ (message.sources || []).map((s) => s.title).join('|') }}</span>
  </div>`,
})

function baseMocks() {
  mocks.getAiStatus.mockResolvedValue({ configured: true, message: null })
  mocks.listAiModels.mockResolvedValue([
    {
      id: '01MODEL000000000000000000',
      name: 'mock',
      model: 'mock-chat',
      enabled: true,
      isDefault: true,
      visionEnabled: false,
      reasoningEnabled: false,
    },
  ])
  mocks.listConversations.mockResolvedValue({ items: [], nextCursor: null })
  mocks.createConversation.mockResolvedValue({ id: '01CONV0000000000000000000', scope: 'GLOBAL' })
  mocks.listMessages.mockResolvedValue({ items: [], nextCursor: null })
}

async function mountPanel(realMessage = false) {
  const wrapper = mount(AiChatPanel, {
    props: { scope: 'GLOBAL' },
    global: {
      stubs: {
        AiMessageItem: realMessage ? false : AiMessageItemStub,
        AiSessionSidebar: true,
        'el-scrollbar': { template: '<div><slot /></div>' },
        'el-drawer': { template: '<div><slot /></div>' },
        'el-dropdown': { template: '<div><slot /></div>' },
        'el-dropdown-menu': { template: '<div><slot /></div>' },
        'el-dropdown-item': { template: '<div><slot /></div>' },
        'el-tooltip': { template: '<div><slot /></div>' },
        'el-select': { template: '<div><slot /></div>' },
        'el-option': { template: '<span />' },
        'el-empty': { template: '<div />' },
        'el-skeleton': { template: '<div />' },
      },
    },
  })
  await flushPromises()
  return wrapper
}

/** 输入内容并点发送，触发一次流式问答 */
async function ask(wrapper: Awaited<ReturnType<typeof mountPanel>>, text: string) {
  await wrapper.find('.el-input-stub').setValue(text)
  const send = wrapper.findAll('button').find((item) => item.text().includes('发送'))
  if (!send) throw new Error('未找到发送按钮')
  await send.trigger('click')
  await flushPromises()
}

function sourcesText(wrapper: Awaited<ReturnType<typeof mountPanel>>): string {
  return wrapper.findAll('.msg-stub__sources').map((item) => item.text()).join('||')
}

describe('AiChatPanel 来源引用', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    localStorage.clear()
    baseMocks()
  })

  afterEach(() => {
    localStorage.clear()
  })

  it('全站使用通用对话，频道助手展示频道范围并保留真实来源和可读模型名', async () => {
    const wrapper = await mountPanel(true)
    expect(wrapper.text()).toContain('可以聊日常问题')
    expect(wrapper.get('.el-input-stub').attributes('placeholder')).toContain('问个问题')
    await wrapper.setProps({ scope: 'CHANNEL_ASSISTANT', channelId: 'channel' })
    await flushPromises()
    expect(wrapper.text()).toContain('优先参考本频道')
    expect(wrapper.text()).not.toContain('可以聊日常问题')
    mocks.streamChat.mockImplementation(async (_id, _payload, handlers) => {
      const meta = { messageId: 'reply', conversationId: 'c', sources: [], deepThinking: false }
      handlers.onMeta({ ...meta, model: 'first-unavailable' })
      handlers.onMeta({ ...meta, model: 'mock-chat' })
      handlers.onDelta('**频道')
      await flushPromises()
      handlers.onDelta('回答**')
      handlers.onSources({ sources: [{ id: 's', title: '频道帖子', url: '/posts/s' }] })
      handlers.onDone({ messageId: 'reply', aborted: false, status: 'COMPLETED' })
    })
    await ask(wrapper, '测试提问')
    expect(mocks.createConversation).toHaveBeenCalledWith(expect.objectContaining({
      scope: 'CHANNEL_ASSISTANT', channelId: 'channel',
    }))
    expect(wrapper.findAll('.ai-message--assistant')).toHaveLength(1)
    expect(wrapper.get('.ai-message__markdown strong').text()).toBe('频道回答')
    expect(wrapper.get('.ai-message--assistant .ai-message__head').text()).toContain('mock')
    expect(wrapper.text()).not.toContain('mock-chat')
    expect(wrapper.text()).not.toContain('first-unavailable')
    expect(wrapper.get('.ai-sources').text()).toContain('频道帖子')
    wrapper.unmount()
  })

  it('切换到其他频道后中止旧流并忽略迟到的片段', async () => {
    let late!: () => void
    const wrapper = await mountPanel()
    mocks.streamChat.mockImplementation((_id, _payload, handlers, signal) => new Promise<void>(resolve => {
      handlers.onMeta({ messageId: 'old', conversationId: 'old', sources: [] })
      late = () => {
        expect(signal.aborted).toBe(true)
        handlers.onMeta({ messageId: 'old', conversationId: 'old', sources: [] })
        handlers.onDelta('旧频道回答')
        resolve()
      }
    }))
    await ask(wrapper, '旧频道问题')
    await wrapper.setProps({ scope: 'CHANNEL', channelId: 'another' })
    await flushPromises()
    late()
    await flushPromises()
    expect(wrapper.text()).not.toContain('旧频道回答')
    wrapper.unmount()
  })

  it('工具模式：sources 事件整体替换 meta 兜底来源', async () => {
    mocks.streamChat.mockImplementation(async (_id, _payload, handlers) => {
      handlers.onMeta({
        conversationId: '01CONV0000000000000000000',
        messageId: '01MSG0000000000000000000',
        model: 'mock-chat',
        sources: META_SOURCES,
        deepThinking: false,
      })
      handlers.onSources?.({ sources: TOOL_SOURCES, toolRounds: 1 })
      handlers.onDelta('回答正文')
      handlers.onDone({ messageId: '01MSG0000000000000000000', aborted: false, status: 'COMPLETED' })
    })

    const wrapper = await mountPanel()
    await ask(wrapper, '工具模式提问')

    const text = sourcesText(wrapper)
    expect(text).toContain('工具真实命中来源')
    expect(text).not.toContain('关键词兜底来源')
  })

  it('done 携带落库最终来源时原子覆盖先前批次，完成帧与重载一致', async () => {
    mocks.streamChat.mockImplementation(async (_id, _payload, handlers) => {
      handlers.onMeta({
        conversationId: '01CONV0000000000000000000',
        messageId: '01MSG0000000000000000004',
        model: 'mock-chat',
        sources: META_SOURCES,
        deepThinking: false,
      })
      handlers.onSources?.({
        sources: [{ id: 'p1', title: '流式批次旧标题', url: '/posts/p1', citation: '1' }],
        toolRounds: 1,
      })
      handlers.onDelta('回答 [1]')
      handlers.onDone({
        messageId: '01MSG0000000000000000004',
        aborted: false,
        status: 'COMPLETED',
        sources: [{ id: 'p1', title: '落库最终标题', url: '/posts/p1', citation: '1' }],
      })
    })

    const wrapper = await mountPanel()
    await ask(wrapper, '完成帧标题提问')

    const text = sourcesText(wrapper)
    expect(text).toContain('落库最终标题')
    expect(text).not.toContain('流式批次旧标题')
    expect(text).not.toContain('关键词兜底来源')
  })

  it('正例：完全没收到 sources 事件时，回填 meta 的关键词来源', async () => {
    mocks.streamChat.mockImplementation(async (_id, _payload, handlers) => {
      handlers.onMeta({
        conversationId: '01CONV0000000000000000000',
        messageId: '01MSG0000000000000000001',
        model: 'mock-chat',
        sources: META_SOURCES,
        deepThinking: false,
      })
      handlers.onDelta('回答正文')
      handlers.onDone({ messageId: '01MSG0000000000000000001', aborted: false, status: 'COMPLETED' })
    })

    const wrapper = await mountPanel()
    await ask(wrapper, '非工具模式提问')

    expect(sourcesText(wrapper)).toContain('关键词兜底来源')
  })

  it('没收到 sources 事件且 meta 也没有来源：保持空，不凭空造引用', async () => {
    mocks.streamChat.mockImplementation(async (_id, _payload, handlers) => {
      handlers.onMeta({
        conversationId: '01CONV0000000000000000000',
        messageId: '01MSG0000000000000000003',
        model: 'mock-chat',
        sources: [],
        deepThinking: false,
      })
      handlers.onDelta('回答正文')
      handlers.onDone({ messageId: '01MSG0000000000000000003', aborted: false, status: 'COMPLETED' })
    })

    const wrapper = await mountPanel()
    await ask(wrapper, '没有任何来源的提问')

    // 用户消息也渲染了 sources 容器，这里逐条断言都为空
    const nodes = wrapper.findAll('.msg-stub__sources')
    expect(nodes.length).toBeGreaterThan(0)
    expect(nodes.every((node) => node.text() === '')).toBe(true)
  })

  // D2 已修：面板记录「是否收到过 sources 事件」，收到即以其为准（哪怕空数组），
  // 只有完全没收到事件时才回填 meta 的关键词兜底。
  it('0 命中（sources 事件为空数组）：不应回填 meta 兜底来源', async () => {
    mocks.streamChat.mockImplementation(async (_id, _payload, handlers) => {
      handlers.onMeta({
        conversationId: '01CONV0000000000000000000',
        messageId: '01MSG0000000000000000002',
        model: 'mock-chat',
        sources: META_SOURCES,
        deepThinking: false,
      })
      handlers.onSources?.({ sources: [], toolRounds: 1 })
      handlers.onDelta('没有找到相关帖子')
      handlers.onDone({ messageId: '01MSG0000000000000000002', aborted: false, status: 'COMPLETED' })
    })

    const wrapper = await mountPanel()
    await ask(wrapper, '没有命中任何帖子的提问')

    expect(sourcesText(wrapper)).not.toContain('关键词兜底来源')
  })
})


describe('AiChatPanel 编辑重发回归', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    localStorage.clear()
    baseMocks()
  })

  it('meta 回填真实提问 id 后，乐观消息不再是 local- 临时 id', async () => {
    mocks.streamChat.mockImplementation(async (_id, _payload, handlers) => {
      handlers.onMeta({
        conversationId: '01CONV0000000000000000000',
        messageId: '01MSG0000000000000000009',
        userMessageId: '01USER0000000000000000009',
        model: 'mock-chat',
        sources: [],
        deepThinking: false,
      })
      handlers.onDelta('回答正文')
      handlers.onDone({ messageId: '01MSG0000000000000000009', aborted: false, status: 'COMPLETED' })
    })
    const wrapper = await mountPanel()
    await ask(wrapper, '刚发送就编辑的问题')
    const userStub = wrapper.findAll('.msg-stub').find((node) => node.attributes('data-role') === 'USER')
    expect(userStub?.attributes('data-id')).toBe('01USER0000000000000000009')
    wrapper.unmount()
  })
})
