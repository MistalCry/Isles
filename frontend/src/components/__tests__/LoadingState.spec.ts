import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import LoadingState from '@/components/LoadingState.vue'

describe('LoadingState', () => {
  it('按 rows 渲染卡片式骨架行', () => {
    const wrapper = mount(LoadingState, { props: { rows: 4 } })
    expect(wrapper.findAll('.loading-state__row')).toHaveLength(4)
    expect(wrapper.findAll('.loading-state__avatar')).toHaveLength(4)
  })

  it('tip 不再渲染为可见文字，只保留给读屏（骨架+文字双提示去重）', () => {
    const wrapper = mount(LoadingState, { props: { rows: 2, tip: '正在加载…' } })
    expect(wrapper.find('.loading-state__tip').exists()).toBe(false)
    expect(wrapper.find('.loading-state').attributes('aria-label')).toBe('正在加载…')
    expect(wrapper.find('.loading-state__sr-only').text()).toBe('正在加载…')
  })

  it('无 tip 时不写 aria-label', () => {
    const wrapper = mount(LoadingState)
    expect(wrapper.find('.loading-state').attributes('aria-label')).toBeUndefined()
    expect(wrapper.findAll('.loading-state__row')).toHaveLength(3)
  })
})
