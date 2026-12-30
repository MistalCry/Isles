import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, expect, it, vi } from 'vitest'
import ChatPanel from '@/components/dm/ChatPanel.vue'

const sendMessage = vi.hoisted(() => vi.fn())
const uploadMedia = vi.hoisted(() => vi.fn())
vi.mock('@/stores/dm', () => ({ useDmStore: () => ({ sendMessage }) }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ currentUser: { id: 'self' } }) }))
vi.mock('@/api', () => ({
  mediaApi: { validateMediaFile: () => null, isPreviewUnsupported: () => false, uploadMedia },
}))

const conversation = { id: 'a', peer: { id: 'peer', username: 'peer' }, unreadCount: 0 }
beforeEach(() => vi.clearAllMocks())

it('上传完成前切换私信不会把原图片误发给新会话', async () => {
  let complete!: (value: unknown) => void
  uploadMedia.mockReturnValueOnce(new Promise(done => { complete = done }))
  const wrapper = mount(ChatPanel, { props: { conversation, messages: [] } })
  const input = wrapper.get('input[type=file]')
  Object.defineProperty(input.element, 'files', { value: [new File(['a'], 'a.png', { type: 'image/png' })] })
  await input.trigger('change')
  expect(uploadMedia).toHaveBeenCalledOnce()
  await wrapper.setProps({ conversation: { ...conversation, id: 'b' } })
  complete({ url: '/a.png' })
  await flushPromises()
  expect(sendMessage).not.toHaveBeenCalled()
  wrapper.unmount()
})

it('文本发送失败保留草稿，原文重试复用客户端 ID，成功后清空', async () => {
  const wrapper = mount(ChatPanel, { props: { conversation, messages: [] } })
  sendMessage.mockRejectedValueOnce(new Error('offline')).mockResolvedValueOnce({})
  const input = wrapper.get<HTMLInputElement>('.el-input-stub')
  await input.setValue('hello')
  await wrapper.get('.chat-panel__send').trigger('click')
  await flushPromises()
  expect(input.element.value).toBe('hello')
  await wrapper.get('.chat-panel__send').trigger('click')
  await flushPromises()
  expect(sendMessage.mock.calls[1]).toEqual(sendMessage.mock.calls[0])
  expect(input.element.value).toBe('')
  wrapper.unmount()
})
