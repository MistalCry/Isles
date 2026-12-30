import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import ListFooter from '@/components/ListFooter.vue'

describe('ListFooter 列表底部统一规范', () => {
  it('还有更多时显示加载更多按钮并发出事件', async () => {
    const wrapper = mount(ListFooter, {
      props: { hasMore: true, loadMoreLabel: '加载更多', endLabel: '已经到底啦' },
    })
    const button = wrapper.find('button')
    expect(button.text()).toContain('加载更多')
    await button.trigger('click')
    expect(wrapper.emitted('loadMore')).toHaveLength(1)
  })

  it('已到底时显示到底提示、无按钮', () => {
    const wrapper = mount(ListFooter, {
      props: { hasMore: false, loadMoreLabel: '加载更多', endLabel: '已经到底啦' },
    })
    expect(wrapper.text()).toContain('已经到底啦')
    expect(wrapper.find('button').exists()).toBe(false)
  })

  it('加载更多失败时显示错误与重试，重试发出 loadMore', async () => {
    const wrapper = mount(ListFooter, {
      props: { hasMore: true, error: '网络异常', loadMoreLabel: '加载更多', endLabel: '已经到底啦' },
    })
    expect(wrapper.text()).toContain('网络异常')
    const button = wrapper.find('button')
    expect(button.text()).toContain('重试')
    await button.trigger('click')
    expect(wrapper.emitted('loadMore')).toHaveLength(1)
  })
})
