import { mount, flushPromises } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import ProfileEditDialog from '../ProfileEditDialog.vue'

const mocks = vi.hoisted(() => ({
  prompt: vi.fn(), confirm: vi.fn(), clearSession: vi.fn(), replace: vi.fn(),
  exportMyData: vi.fn(), closeAccount: vi.fn(),
}))
vi.mock('vue-router', async importOriginal => ({
  ...await importOriginal<typeof import('vue-router')>(),
  useRouter: () => ({ replace: mocks.replace }),
}))
vi.mock('element-plus', () => ({ ElMessageBox: mocks, ElMessage: { success: vi.fn() } }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ clearSession: mocks.clearSession }) }))
vi.mock('@/api', () => ({ usersApi: mocks }))
vi.mock('@/api/client', () => ({ resolveErrorMessage: vi.fn() }))

function open() {
  return mount(ProfileEditDialog, {
    props: { modelValue: true },
    global: { stubs: { ImageCropUpload: true, UserAvatar: true, ElForm: true, ElFormItem: true } },
  })
}

describe('个人资料中的账号操作', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.prompt.mockResolvedValue({ value: 'sample password' })
    mocks.confirm.mockResolvedValue('confirm')
    mocks.closeAccount.mockResolvedValue(undefined)
  })
  afterEach(() => vi.restoreAllMocks())

  it('导出文件通过对象 URL 下载，不把密码写进链接', async () => {
    const wrapper = open()
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined)
    const create = vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:test')
    const data = new Blob(['{}'], { type: 'application/x-ndjson' })
    mocks.exportMyData.mockResolvedValue(data)
    await wrapper.get('.account-tools button').trigger('click')
    await flushPromises()
    expect(mocks.exportMyData).toHaveBeenCalledWith('sample password')
    expect(create).toHaveBeenCalledWith(data)
    expect(click).toHaveBeenCalledOnce()
    expect(mocks.clearSession).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('取消第二次确认时不触发注销', async () => {
    const wrapper = open()
    mocks.confirm.mockRejectedValueOnce('cancel')
    await wrapper.findAll('.account-tools button')[1].trigger('click')
    await flushPromises()
    expect(mocks.prompt).toHaveBeenCalledWith(expect.any(String), expect.any(String), expect.objectContaining({ inputType: 'password' }))
    expect(mocks.confirm).toHaveBeenCalledOnce()
    expect(mocks.closeAccount).not.toHaveBeenCalled()
    expect(mocks.clearSession).not.toHaveBeenCalled()
    wrapper.unmount()
  })

  it('只有后端确认注销成功才清除登录态并返回热门页', async () => {
    const wrapper = open()
    mocks.closeAccount.mockRejectedValueOnce(new Error('blocked'))
    const close = wrapper.findAll('.account-tools button')[1]
    await close.trigger('click')
    await flushPromises()
    expect(mocks.clearSession).not.toHaveBeenCalled()
    await close.trigger('click')
    await flushPromises()
    expect(mocks.closeAccount).toHaveBeenCalledWith('sample password')
    expect(mocks.clearSession).toHaveBeenCalledOnce()
    expect(mocks.replace).toHaveBeenCalledWith({ name: 'hot' })
    wrapper.unmount()
  })
})
