import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { defineComponent } from 'vue'
import type { Post, PostReference } from '@/types/models'

const mocks = vi.hoisted(() => ({
  getChannelPosts: vi.fn(),
  searchPosts: vi.fn(),
}))

vi.mock('@/api/channels', () => ({ getChannelPosts: mocks.getChannelPosts }))
vi.mock('@/api/search', () => ({ searchPosts: mocks.searchPosts }))

import PostReferencePicker from '@/components/PostReferencePicker.vue'

const DialogStub = defineComponent({
  name: 'ElDialog',
  props: { modelValue: Boolean, title: String },
  emits: ['update:modelValue'],
  template: '<div v-if="modelValue" class="el-dialog-stub"><slot /><slot name="footer" /></div>',
})

function makePost(id: string, title: string, content = '正文内容'): Post {
  return {
    id,
    channelId: 'ch1',
    channel: { id: 'ch1', name: '测试频道' },
    author: { id: 'u1', username: 'author', nickname: '作者' },
    title,
    content,
    contentFormat: 'PLAIN',
    createdAt: '2026-12-29T10:00:00Z',
    likeCount: 0,
    commentCount: 0,
  } as Post
}

function mountPicker(props: Record<string, unknown> = {}) {
  return mount(PostReferencePicker, {
    props: { channelId: 'ch1', modelValue: [], ...props },
    global: { stubs: { 'el-dialog': DialogStub } },
  })
}

function findButton(wrapper: ReturnType<typeof mount>, text: string) {
  return wrapper.findAll('button').find((button) => button.text().includes(text))
}

describe('PostReferencePicker 引用选择', () => {
  beforeEach(() => {
    mocks.getChannelPosts.mockReset()
    mocks.searchPosts.mockReset()
  })

  it('默认加载本频道最近帖子，排除自身与已选帖子', async () => {
    mocks.getChannelPosts.mockResolvedValue({
      items: [
        makePost('p1', '帖子一', '内容一'),
        makePost('self', '正在编辑的帖子', '自身内容'),
        makePost('p2', '帖子二', '内容二'),
      ],
      nextCursor: null,
    })

    const wrapper = mountPicker({ excludePostId: 'self' })
    await findButton(wrapper, '添加引用')!.trigger('click')
    await flushPromises()

    expect(mocks.getChannelPosts).toHaveBeenCalledWith('ch1', { tab: 'latest', limit: 12, silent: true })
    const items = wrapper.findAll('.post-ref-picker__item')
    expect(items.map((item) => item.text())).toHaveLength(2)
    expect(wrapper.text()).toContain('帖子一')
    expect(wrapper.text()).toContain('帖子二')
    expect(wrapper.text()).not.toContain('正在编辑的帖子')
  })

  it('点击候选后回传引用摘要，已选候选不再出现', async () => {
    mocks.getChannelPosts.mockResolvedValue({
      items: [makePost('p1', '帖子一', '内容一'), makePost('p2', '帖子二', '内容二')],
      nextCursor: null,
    })

    const wrapper = mountPicker()
    await findButton(wrapper, '添加引用')!.trigger('click')
    await flushPromises()

    const first = wrapper.findAll('.post-ref-picker__item')[0]
    await first.trigger('click')
    const emitted = wrapper.emitted('update:modelValue')?.[0]?.[0] as PostReference[]
    expect(emitted).toEqual([
      { id: 'p1', title: '帖子一', excerpt: '内容一', available: true },
    ])

    await wrapper.setProps({ modelValue: emitted })
    expect(wrapper.findAll('.post-ref-picker__item').map((item) => item.text())).toHaveLength(1)
    expect(wrapper.get('.post-ref-picker__chip').text()).toContain('帖子一')
  })

  it('已选引用可移除，不可用引用只展示提示不泄露标题摘要', async () => {
    const selected: PostReference[] = [
      { id: 'p2', title: '可见引用', excerpt: '可见摘要', available: true },
      { id: 'p9', title: '泄露标题', excerpt: '泄露摘要', available: false },
    ]
    const wrapper = mountPicker({ modelValue: selected })

    expect(wrapper.text()).toContain('可见引用')
    expect(wrapper.text()).toContain('引用帖子当前不可见或已删除')
    expect(wrapper.text()).not.toContain('泄露标题')
    expect(wrapper.text()).not.toContain('泄露摘要')

    const removes = wrapper.findAll('.post-ref-picker__chip-remove')
    expect(removes).toHaveLength(2)
    await removes[0].trigger('click')
    expect(wrapper.emitted('update:modelValue')?.[0]?.[0]).toEqual([selected[1]])

    await wrapper.setProps({ modelValue: [selected[1]] })
    await wrapper.get('.post-ref-picker__chip-remove').trigger('click')
    expect(wrapper.emitted('update:modelValue')?.[1]?.[0]).toEqual([])
  })

  it('输入关键词后搜索全站可见帖子（静默请求）', async () => {
    mocks.getChannelPosts.mockResolvedValue({ items: [], nextCursor: null })
    mocks.searchPosts.mockResolvedValue({
      items: [makePost('p3', 'AI 相关帖子', 'AI 摘要')],
      nextCursor: null,
    })

    const wrapper = mountPicker()
    await findButton(wrapper, '添加引用')!.trigger('click')
    await flushPromises()

    const input = wrapper.get('.post-ref-picker__dialog .el-input-stub')
    await input.setValue('AI')
    await input.trigger('keyup.enter')
    await flushPromises()

    expect(mocks.searchPosts).toHaveBeenCalledWith({ q: 'AI', limit: 12, silent: true })
    expect(wrapper.text()).toContain('AI 相关帖子')
    wrapper.unmount()
  })

  it('候选加载失败展示内联错误并可重试', async () => {
    mocks.getChannelPosts
      .mockRejectedValueOnce(new Error('boom'))
      .mockResolvedValueOnce({ items: [makePost('p1', '重试后的帖子')], nextCursor: null })

    const wrapper = mountPicker()
    await findButton(wrapper, '添加引用')!.trigger('click')
    await flushPromises()

    expect(wrapper.get('.post-ref-picker__error').text()).toContain('boom')
    await findButton(wrapper, '重试')!.trigger('click')
    await flushPromises()

    expect(wrapper.find('.post-ref-picker__error').exists()).toBe(false)
    expect(wrapper.text()).toContain('重试后的帖子')
  })

  it('没有候选时展示空态', async () => {
    mocks.getChannelPosts.mockResolvedValue({ items: [], nextCursor: null })
    const wrapper = mountPicker()
    await findButton(wrapper, '添加引用')!.trigger('click')
    await flushPromises()
    expect(wrapper.get('.post-ref-picker__state').text()).toBe('没有找到可引用的帖子')
  })
})
