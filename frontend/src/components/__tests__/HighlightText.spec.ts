import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import HighlightText from '@/components/HighlightText.vue'

describe('HighlightText 搜索关键词高亮', () => {
  it('命中片段用 mark 包裹且大小写不敏感', () => {
    const wrapper = mount(HighlightText, { props: { text: 'Hello 群岛 hello', keyword: 'hello' } })
    const marks = wrapper.findAll('mark')
    expect(marks).toHaveLength(2)
    expect(marks[0].text()).toBe('Hello')
    expect(wrapper.text()).toBe('Hello 群岛 hello')
  })

  it('关键词为空或未命中时原样输出、无 mark', () => {
    const empty = mount(HighlightText, { props: { text: '群岛', keyword: '' } })
    expect(empty.find('mark').exists()).toBe(false)
    expect(empty.text()).toBe('群岛')
    const miss = mount(HighlightText, { props: { text: '群岛', keyword: '海岛' } })
    expect(miss.find('mark').exists()).toBe(false)
  })

  it('特殊字符关键词按字面匹配，不抛错', () => {
    const wrapper = mount(HighlightText, { props: { text: '价格 (1+1)', keyword: '(1+1)' } })
    expect(wrapper.find('mark').text()).toBe('(1+1)')
  })
})
