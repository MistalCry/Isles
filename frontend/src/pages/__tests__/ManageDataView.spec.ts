import { flushPromises, mount } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import { toManageStats } from '@/api/adapters'
import { trendCsv } from '@/utils/statsCsv'
import ManageDataView from '../manage/ManageDataView.vue'

const getManageStats = vi.hoisted(() => vi.fn())
vi.mock('@/api', () => ({ manageApi: { getManageStats } }))

const stats = toManageStats({
  overview: { memberCount: 123, yesterday: { visitUv: 25, activeRate: 0.125 } },
  trend: [{ statDate: '2026-11-15', memberCount: 123, visitUv: 25, newMembers: 3, activeRate: 0.125 }],
  members: {
    roleDistribution: [{ roleName: 'Reader', memberCount: 23 }],
    retention: { day1Eligible: 4, day1Returned: 1, day7Eligible: 0, day7Returned: 0 },
    assistant: { posts: 2, interactions: 7, successful: 4, completed: 5 },
  },
  content: { funnel: { viewCount: 99, likeCount: 8, commentCount: 6, shareCount: 3 } },
})

it('统计 DTO、角色成员数与趋势 CSV 对齐', () => {
  expect(stats.roleDistribution[0]).toEqual({ name: 'Reader', value: 23 })
  expect(stats.overview?.yesterdayVisitors).toBe(25)
  expect(stats.funnel?.viewCount).toBe(99)
  expect(trendCsv(stats.trend)).toContain('2026-11-15,123,3,0,25,0,0,0.125,')
  expect(trendCsv([{ date: '=bad' }])).not.toContain('=bad')
})

it('切换频道和天数后隐藏历史统计，迟到的旧请求不能覆盖新图表或 CSV', async () => {
  let finish!: (value: unknown) => void
  getManageStats.mockResolvedValueOnce(stats)
    .mockReturnValueOnce(new Promise(done => { finish = done }))
    .mockResolvedValueOnce({ ...stats, overview: { memberCount: 456 } })
  const wrapper = mount(ManageDataView, {
    props: { channel: {} as never, channelId: 'a' },
    global: { stubs: {
      ElRadioGroup: { name: 'ElRadioGroup', template: '<div><slot /></div>' },
      ElRadioButton: true,
    } },
  })
  await flushPromises()
  expect(wrapper.text()).toContain('25.0% (1/4)')
  expect(wrapper.text()).toContain('80.0% (4/5)')
  expect(wrapper.text()).toContain('—')
  await wrapper.setProps({ channelId: 'b' })
  expect(wrapper.find('.stat-cards').exists()).toBe(false)
  expect(wrapper.get('button').attributes('disabled')).toBeDefined()
  wrapper.getComponent({ name: 'ElRadioGroup' }).vm.$emit('update:modelValue', 30)
  await flushPromises()
  finish(stats)
  await flushPromises()
  expect(getManageStats).toHaveBeenLastCalledWith('b', 30)
  expect(wrapper.get('.stat-card strong').text()).toBe('456')
  expect(wrapper.get('button').attributes('disabled')).toBeUndefined()
  wrapper.unmount()
})
