import { mount, flushPromises } from '@vue/test-utils'
import { afterEach, expect, it, vi } from 'vitest'
import RoleEditorDialog from '../manage/RoleEditorDialog.vue'
import { toChannelRoleItem, toChannelSummary } from '@/api/adapters'
import { setLocale } from '@/i18n'
import { canManageChannelSummary, isBoardAdminRole, resolveChannelPermissions, firstManageSection, canOpenSection } from '@/utils/channelPermissions'

const updateRole = vi.hoisted(() => vi.fn())
vi.mock('@/api', () => ({ manageApi: { updateRole } }))
vi.mock('element-plus', () => ({ ElMessage: { success: vi.fn() } }))

afterEach(() => {
  setLocale('zh-CN')
  vi.clearAllMocks()
})

function open(role: ReturnType<typeof toChannelRoleItem>) {
  return mount(RoleEditorDialog, {
    props: { modelValue: true, channelId: 'c', role, boards: [{ id: 'b', name: 'test' } as never] },
    global: { stubs: {
      ElForm: { template: '<div><slot /></div>' },
      ElFormItem: { template: '<div><slot /></div>' },
      'el-select': {
        emits: ['update:modelValue'],
        template: '<select class="scope-select" @change="$emit(\'update:modelValue\', undefined)" />',
      },
      ElCheckbox: true,
    } },
  })
}

it('英文界面也识别系统角色，明确空权限不回退默认权限', () => {
  setLocale('en-US')
  const channel = toChannelSummary({ id: 'c', myRoleName: '超级管理员', joined: true, myPermissions: [] })
  expect(canManageChannelSummary(channel)).toBe(false)
  expect(resolveChannelPermissions(channel).size).toBe(0)
  expect(canManageChannelSummary({ ...channel, myPermissions: null })).toBe(true)
  expect(isBoardAdminRole(toChannelRoleItem({ name: '子板块管理员', system: true }))).toBe(true)
})

it('无统计权限的板块管理员默认进入内容管理，不触发数据中心请求', () => {
  const permissions = new Set(['channel.content.manage'])
  expect(firstManageSection(permissions)).toBe('content')
  expect(canOpenSection('home', permissions)).toBe(false)
  expect(canOpenSection('data', permissions)).toBe(false)
  expect(canOpenSection('profile', permissions)).toBe(false)
})

it('清空自定义角色的板块范围时显式提交空串', async () => {
  const wrapper = open(toChannelRoleItem({ id: 'r', name: 'custom', scopeBoardId: 'b' }))
  await wrapper.get('.scope-select').trigger('change')
  await wrapper.findAll('button')[1].trigger('click')
  await flushPromises()
  expect(updateRole).toHaveBeenCalledWith('c', 'r', expect.objectContaining({ scopeBoardId: '' }))
  wrapper.unmount()
})

it('系统子板块管理员必须指定板块', async () => {
  const wrapper = open(toChannelRoleItem({ id: 'r', name: '子板块管理员', system: true }))
  await wrapper.findAll('button')[1].trigger('click')
  expect(wrapper.text()).toContain('待绑定板块')
  expect(updateRole).not.toHaveBeenCalled()
  wrapper.unmount()
})
