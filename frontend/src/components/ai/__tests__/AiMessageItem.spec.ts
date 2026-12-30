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
