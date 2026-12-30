import { afterEach, describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import PostReferences from '@/components/PostReferences.vue'
import { setLocale } from '@/i18n'
import type { PostReference } from '@/types/models'

function manualRefs(count: number): PostReference[] {
  return Array.from({ length: count }, (_, index) => ({
    id: `m${index + 1}`,
    title: `引用目标 ${index + 1}`,
    excerpt: `引用摘要 ${index + 1}`,
    available: true,
  }))
}

describe('PostReferences 引用卡片', () => {
  afterEach(() => {
    setLocale('zh-CN')
  })

  it('可见手动引用渲染为可跳转卡片，并展示标题与摘要；普通编辑不标成后续进展', () => {
    const wrapper = mount(PostReferences, {
      props: {
        // 旧版本曾用 editedAt 把任意编辑过的帖子标成「后续进展」，这里锁住不再误标
        editedAt: '2026-12-30T10:00:00Z',
        references: [
          { id: 'p2', title: '引用目标帖', excerpt: '已确认新的进展', available: true },
        ],
      },
    })
    const link = wrapper.get('.post-ref--available')
    expect(link.attributes('data-to')).toContain('p2')
    expect(link.text()).toContain('引用目标帖')
    expect(link.text()).toContain('已确认新的进展')
    expect(wrapper.text()).toContain('引用帖子')
    expect(wrapper.find('.post-references__group--follow-up').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('后续进展')
  })

  it('不可见引用只显示不可用提示，不渲染链接与标题摘要', () => {
    const wrapper = mount(PostReferences, {
      props: {
        references: [
          { id: 'p9', title: '泄露标题', excerpt: '泄露摘要', available: false },
        ],
      },
    })
    const unavailable = wrapper.get('.post-ref--unavailable')
    expect(unavailable.text()).toContain('引用帖子当前不可见或已删除')
    expect(wrapper.find('.post-ref--available').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('泄露标题')
    expect(wrapper.text()).not.toContain('泄露摘要')
  })

  it('仅 followUpReferences 渲染为后续进展，按时间倒序且可跳转', () => {
    const wrapper = mount(PostReferences, {
      props: {
        references: [],
        followUpReferences: [
          { id: 'f1', title: '最早进展', available: true, createdAt: '2026-12-28T10:00:00Z' },
          { id: 'f3', title: '最新进展', available: true, createdAt: '2026-12-30T10:00:00Z' },
          { id: 'f2', title: '中间进展', available: true, createdAt: '2026-12-29T10:00:00Z' },
        ],
      },
    })
    expect(wrapper.get('.post-references__group--follow-up .post-references__title').text()).toBe('后续进展')
    expect(wrapper.text()).toContain('进展 3 条')
    const links = wrapper.findAll('.post-references__group--follow-up .post-ref--available')
    expect(links).toHaveLength(3)
    expect(links.map((link) => link.text())).toEqual(['最新进展', '中间进展', '最早进展'])
    expect(links[0].attributes('data-to')).toContain('f3')
    expect(links[1].attributes('data-to')).toContain('f2')
    expect(links[2].attributes('data-to')).toContain('f1')
    // 后续进展不混入手动引用分组
    expect(wrapper.find('.post-references__group:not(.post-references__group--follow-up)').exists()).toBe(false)
  })

  it('后端未附带时间时保持后端返回的时间倒序顺序', () => {
    const wrapper = mount(PostReferences, {
      props: {
        followUpReferences: [
          { id: 'f3', title: '最新进展', available: true },
          { id: 'f2', title: '中间进展', available: true },
          { id: 'f1', title: '最早进展', available: true },
        ],
      },
    })
    const titles = wrapper.findAll('.post-ref--follow-up .post-ref__title').map((node) => node.text())
    expect(titles).toEqual(['最新进展', '中间进展', '最早进展'])
  })

  it('后续进展缺少或相同 createdAt 时顺序保持稳定（沿用后端倒序）', () => {
    const backendOrder = [
      { id: 'f3', title: '最新进展', available: true },
      { id: 'f2', title: '中间进展', available: true },
      { id: 'f1', title: '最早进展', available: true },
    ]
    const titlesOf = (wrapper: ReturnType<typeof mount>) =>
      wrapper.findAll('.post-ref--follow-up .post-ref__title').map((node) => node.text())

    // 无 createdAt（后端 PostReferenceResponse 实际形态）：保持后端倒序
    const withoutTime = mount(PostReferences, { props: { followUpReferences: backendOrder } })
    expect(titlesOf(withoutTime)).toEqual(['最新进展', '中间进展', '最早进展'])

    // 时间相同：按后端返回顺序稳定展示
    const sameTime = mount(PostReferences, {
      props: {
        followUpReferences: backendOrder.map((item) => ({
          ...item,
          createdAt: '2026-12-30T10:00:00Z',
        })),
      },
    })
    expect(titlesOf(sameTime)).toEqual(['最新进展', '中间进展', '最早进展'])

    // 只有部分项带时间：无法可靠排序时仍保持后端倒序
    const mixedTime = mount(PostReferences, {
      props: {
        followUpReferences: [
          { ...backendOrder[0], createdAt: '2026-12-30T10:00:00Z' },
          backendOrder[1],
          backendOrder[2],
        ],
      },
    })
    expect(titlesOf(mixedTime)).toEqual(['最新进展', '中间进展', '最早进展'])
  })

  it('不可见的后续帖只显示提示，不泄露标题与摘要', () => {
    const wrapper = mount(PostReferences, {
      props: {
        followUpReferences: [
          { id: 'f1', title: '可见后续', available: true },
          { id: 'f9', title: '泄露后续标题', excerpt: '泄露后续摘要', available: false },
        ],
      },
    })
    const unavailable = wrapper.get('.post-references__group--follow-up .post-ref--unavailable')
    expect(unavailable.text()).toContain('后续帖当前不可见或已删除')
    expect(wrapper.text()).not.toContain('泄露后续标题')
    expect(wrapper.text()).not.toContain('泄露后续摘要')
    expect(wrapper.findAll('.post-ref--follow-up')).toHaveLength(1)
  })

  it('连续多次进展与满 10 条手动引用共存，两组互不混合', () => {
    const wrapper = mount(PostReferences, {
      props: {
        references: manualRefs(10),
        followUpReferences: [
          { id: 'f3', title: '第三次进展', available: true, createdAt: '2026-12-30T10:00:00Z' },
          { id: 'f2', title: '第二次进展', available: true, createdAt: '2026-12-29T10:00:00Z' },
          { id: 'f1', title: '第一次进展', available: true, createdAt: '2026-12-28T10:00:00Z' },
        ],
      },
    })
    expect(wrapper.text()).toContain('引用 10 篇')
    expect(wrapper.text()).toContain('进展 3 条')
    const followUpLinks = wrapper.findAll('.post-references__group--follow-up .post-ref--follow-up')
    expect(followUpLinks).toHaveLength(3)
    expect(followUpLinks.map((link) => link.text())).toEqual(['第三次进展', '第二次进展', '第一次进展'])
    const manualGroup = wrapper.get('.post-references__group:not(.post-references__group--follow-up)')
    const manualLinks = manualGroup.findAll('.post-ref--available')
    expect(manualLinks).toHaveLength(10)
    expect(manualLinks.every((link) => !link.classes().includes('post-ref--follow-up'))).toBe(true)
    expect(manualGroup.text()).not.toContain('进展')
  })

  it('没有引用时不渲染区块', () => {
    const wrapper = mount(PostReferences, { props: { references: [], followUpReferences: [] } })
    expect(wrapper.find('.post-references').exists()).toBe(false)
  })

  it('切换英文时引用与后续进展文案同步切换', () => {
    setLocale('en-US')
    const wrapper = mount(PostReferences, {
      props: {
        references: [{ id: 'p2', title: 'Referenced post', available: true }],
        followUpReferences: [{ id: 'f1', title: 'Follow-up post', available: true }],
      },
    })
    expect(wrapper.text()).toContain('Referenced posts')
    expect(wrapper.text()).toContain('Follow-up')
    expect(wrapper.text()).toContain('1 updates')
  })
})
