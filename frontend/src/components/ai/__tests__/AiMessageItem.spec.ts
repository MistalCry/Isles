import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import type { AiMessage } from '@/api/ai'
import AiMessageItem from '../AiMessageItem.vue'

function mountItem(content: string, role: AiMessage['role'] = 'ASSISTANT', extra: Partial<AiMessage> = {}) {
  const message: AiMessage = {
    id: 'm', conversationId: 'c', role, content, images: [], sources: [],
    status: 'COMPLETED', model: 'raw-model-identifier', ...extra,
  }
  return mount(AiMessageItem, { props: { message } })
}

describe('AI 回复渲染', () => {
  it('显示列表、代码和链接，保留代码中的 HTML 原文', () => {
    const wrapper = mountItem([
      '**说明** 与 `code`', '', '- 第一条', '- 第二条', '',
      '```html', '<div>内容</div>', '```', '',
      '[外部](https://example.org/path) [站内](/posts/x)',
    ].join('\n'))
    expect(wrapper.get('strong').text()).toBe('说明')
    expect(wrapper.get('code').text()).toBe('code')
    expect(wrapper.findAll('ul li')).toHaveLength(2)
    expect(wrapper.get('pre code').text()).toBe('<div>内容</div>')
    expect(wrapper.findAll('a').map((link) => link.attributes('href')))
      .toEqual(['https://example.org/path', '/posts/x'])
    expect(wrapper.text()).not.toContain('raw-model-identifier')
    wrapper.unmount()
  })

  it('不执行内联 HTML，不加载模型插入的图片，过滤危险链接', () => {
    const wrapper = mountItem([
      '[bad](javascript:alert%281%29) [bad](data:text/html,x) [bad](//example.org)',
      '![hidden](https://example.org/pixel)',
      '<img src=x onerror=alert(1)><svg onload=alert(1)></svg>',
      '<script>alert(1)</script>',
    ].join('\n\n'))
    const content = wrapper.get('.ai-message__markdown')
    expect(content.find('script,svg,img,[onerror],[onload],a[href]').exists()).toBe(false)
    expect(content.text()).toContain('bad')
    wrapper.unmount()
  })

  it('用户输入始终按纯文本显示', () => {
    const wrapper = mountItem('**原文** <img src="x">', 'USER')
    expect(wrapper.get('.ai-message__content').text()).toBe('**原文** <img src="x">')
    expect(wrapper.find('img,strong').exists()).toBe(false)
    wrapper.unmount()
  })

  it('仅思考内容到达、正文尚未开始时显示等待指示而不是无内容', async () => {
    const wrapper = mountItem('', 'ASSISTANT', { status: 'STREAMING', reasoningContent: '正在思考' })
    await wrapper.setProps({ streaming: true })
    expect(wrapper.find('.ai-message__typing').exists()).toBe(true)
    expect(wrapper.text()).not.toContain('无内容')
    wrapper.unmount()
  })
})

describe('内联引用与来源折叠', () => {
  const sources = [
    { id: 's1', title: 'Steam 在线人数创新高', channelName: '游戏频道', url: '/posts/p1' },
    { id: 's2', title: '外部报道标题', channelName: null, url: 'https://example.org/news' },
    { id: 's3', title: '第三条来源', channelName: null, url: '/posts/p3' },
    { id: 's4', title: '第四条来源', channelName: null, url: '/posts/p4' },
    { id: 's5', title: '第五条来源', channelName: null, url: '/posts/p5' },
  ]

  it('[n] 渲染为显示来源标题的链接并带序号角标，站内同窗、外部新窗', () => {
    const wrapper = mountItem('在线冲到新高 [1]，外部也报道了 [2]。', 'ASSISTANT', { sources })
    const citations = wrapper.findAll('a.ai-citation')
    expect(citations).toHaveLength(2)
    expect(citations[0].attributes('href')).toBe('/posts/p1')
    expect(citations[0].attributes('target')).toBeUndefined()
    expect(citations[0].text()).toContain('Steam 在线人数创新高')
    expect(citations[0].get('sup').text()).toBe('1')
    expect(citations[0].attributes('title')).toContain('Steam 在线人数创新高')
    expect(citations[1].attributes('href')).toBe('https://example.org/news')
    expect(citations[1].attributes('target')).toBe('_blank')
    expect(wrapper.text()).not.toContain('[1]')
    wrapper.unmount()
  })

  it('代码块、行内代码、[1,2] 与无对应来源的 [9] 不误转', () => {
    const wrapper = mountItem(
      ['正文 [9] 与列表 [1,2] 不变', '', '`code [1]`', '', '```', 'block [1]', '```'].join('\n'),
      'ASSISTANT',
      { sources },
    )
    expect(wrapper.findAll('a.ai-citation')).toHaveLength(0)
    expect(wrapper.text()).toContain('[9]')
    expect(wrapper.text()).toContain('[1,2]')
    wrapper.unmount()
  })

  it('按后端 citation 编号映射：[W1] 是网页来源、[1] 是帖子，不按数组下标猜', () => {
    const numbered = [
      { id: 'p1', title: '站内帖子甲', channelName: '游戏频道', url: '/posts/p1', citation: '1' },
      { id: 'web-W1', title: '网页报道乙', channelName: 'web', url: 'https://example.org/b', citation: 'W1' },
    ]
    const wrapper = mountItem('网页说冲到新高 [W1]，站内也在聊 [1]，不存在的 [2] 保持原文。', 'ASSISTANT', {
      sources: numbered,
    })
    const citations = wrapper.findAll('a.ai-citation')
    expect(citations).toHaveLength(2)
    expect(citations[0].attributes('href')).toBe('https://example.org/b')
    expect(citations[0].text()).toContain('网页报道乙')
    expect(citations[0].get('sup').text()).toBe('W1')
    expect(citations[1].attributes('href')).toBe('/posts/p1')
    expect(wrapper.text()).toContain('[2]')
    // 来源列表徽标与内联编号一致
    expect(wrapper.findAll('.ai-source__index').map((badge) => badge.text())).toEqual(['1', 'W1'])
    wrapper.unmount()
  })

  it('来源默认只显示被引用的三条，未引用的折叠，展开后标注未引用', async () => {
    const wrapper = mountItem('回答 [1] [2] [3]', 'ASSISTANT', { sources })
    expect(wrapper.findAll('.ai-source')).toHaveLength(3)
    expect(wrapper.findAll('.ai-source--uncited')).toHaveLength(0)
    const toggle = wrapper.get('.ai-sources__toggle')
    await toggle.trigger('click')
    expect(wrapper.findAll('.ai-source')).toHaveLength(5)
    expect(wrapper.findAll('.ai-source--uncited')).toHaveLength(2)
    await wrapper.get('.ai-sources__toggle').trigger('click')
    expect(wrapper.findAll('.ai-source')).toHaveLength(3)
    wrapper.unmount()
  })

  it('只引用一条时默认只露该条，弱相关未引用来源不冒充依据', async () => {
    const wrapper = mountItem('回答 [2]', 'ASSISTANT', { sources })
    const visible = wrapper.findAll('.ai-source')
    expect(visible).toHaveLength(1)
    expect(visible[0].text()).toContain('外部报道标题')
    wrapper.unmount()
  })

  it('sources 整体替换后引用胶囊标题同步刷新，与重载一致', async () => {
    const wrapper = mountItem('回答 [1]', 'ASSISTANT', {
      sources: [{ id: 'p1', title: '旧标题', channelName: null, url: '/posts/p1', citation: '1' }],
    })
    expect(wrapper.get('a.ai-citation').text()).toContain('旧标题')
    await wrapper.setProps({
      message: {
        id: 'm', conversationId: 'c', role: 'ASSISTANT', content: '回答 [1]', images: [],
        status: 'COMPLETED',
        sources: [{ id: 'p1', title: '落库标题', channelName: null, url: '/posts/p1', citation: '1' }],
      },
    })
    expect(wrapper.get('a.ai-citation').text()).toContain('落库标题')
    expect(wrapper.get('.ai-source__name').text()).toBe('落库标题')
    wrapper.unmount()
  })

  it('来源默认只显示三条，点开全部再收起', async () => {
    const wrapper = mountItem('回答 [1] [2] [3]', 'ASSISTANT', { sources })
    expect(wrapper.findAll('.ai-source')).toHaveLength(3)
    const toggle = wrapper.get('.ai-sources__toggle')
    await toggle.trigger('click')
    expect(wrapper.findAll('.ai-source')).toHaveLength(5)
    await wrapper.get('.ai-sources__toggle').trigger('click')
    expect(wrapper.findAll('.ai-source')).toHaveLength(3)
    wrapper.unmount()
  })

  it('流式思考默认露最新三行尾随区，展开后全显', async () => {
    const wrapper = mountItem('', 'ASSISTANT', {
      status: 'STREAMING',
      reasoningContent: '第一行\n第二行\n第三行\n第四行',
    })
    await wrapper.setProps({ streaming: true })
    const tail = wrapper.get('.reasoning-content')
    expect(tail.classes()).toContain('reasoning-content--tail')
    expect(tail.text()).toContain('第四行')
    await wrapper.get('.reasoning-toggle').trigger('click')
    expect(wrapper.get('.reasoning-content').classes()).not.toContain('reasoning-content--tail')
    wrapper.unmount()
  })
})
