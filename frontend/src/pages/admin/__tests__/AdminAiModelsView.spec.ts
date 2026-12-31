import { beforeEach, describe, expect, it, vi } from 'vitest'
import { config, flushPromises, mount } from '@vue/test-utils'
import { formStubs } from '@/test/formStubs'

Object.assign(config.global.stubs!, formStubs)

/**
 * 回归：编辑模型并保存时，toolCallEnabled 必须原样回传。
 *
 * 后端该字段缺省 false，前端一旦漏传，编辑一次就会把已开启的工具调用静默关掉，
 * 而且界面上没有别的地方能打开它——这类「少一个字段」的回归只能靠测试兜住。
 */
const mocks = vi.hoisted(() => ({
  listAdminAiModels: vi.fn(),
  updateAdminAiModel: vi.fn(),
  createAdminAiModel: vi.fn(),
}))

vi.mock('@/pages/admin/adminApi', () => ({
  listAdminAiModels: mocks.listAdminAiModels,
  updateAdminAiModel: mocks.updateAdminAiModel,
  createAdminAiModel: mocks.createAdminAiModel,
  deleteAdminAiModel: vi.fn(),
  testAdminAiModel: vi.fn(),
  testAdminAiConnection: vi.fn(),
  listRemoteModels: vi.fn(),
  getAdminAiStatus: vi.fn(),
}))

import AdminAiModelsView from '@/pages/admin/AdminAiModelsView.vue'

const MODEL = {
  id: '01MODEL000000000000000001',
  name: '本地 Qwen3-VL 8B',
  baseUrl: 'http://localhost:1234/v1',
  model: 'qwen3-vl-8b-instruct',
  visionEnabled: true,
  reasoningEnabled: true,
  toolCallEnabled: true,
  thinkingMode: 'REASONING_EFFORT',
  isDefault: true,
  enabled: true,
  timeoutSeconds: 60,
  maxTokens: 2048,
  apiKeyConfigured: false,
  apiKeyMasked: null,
}

/** 局部桩：让开关可点击并回传布尔，便于断言「双向可控」 */
const stubs = {
  'el-select': {
    name: 'ElSelectStub',
    props: ['modelValue', 'placeholder', 'disabled'],
    emits: ['update:modelValue'],
    template: '<div class="el-select-stub"><slot /></div>',
  },
  'el-switch': {
    props: ['modelValue'],
    emits: ['update:modelValue'],
    template:
      '<button type="button" class="el-switch-stub" :data-on="String(!!modelValue)" @click="$emit(\'update:modelValue\', !modelValue)" />',
  },
}

async function mountView() {
  mocks.listAdminAiModels.mockResolvedValue([MODEL])
  mocks.updateAdminAiModel.mockResolvedValue(MODEL)
  const wrapper = mount(AdminAiModelsView, { global: { stubs } })
  await flushPromises()
  return wrapper
}

function buttonByText(wrapper: Awaited<ReturnType<typeof mountView>>, text: string) {
  const button = wrapper.findAll('button').find((item) => item.text().trim() === text)
  if (!button) throw new Error(`未找到按钮「${text}」`)
  return button
}

describe('AdminAiModelsView 工具调用开关', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('编辑弹窗渲染「支持工具调用」开关，并回填后端值', async () => {
    const wrapper = await mountView()
    await buttonByText(wrapper, '编辑').trigger('click')
    await flushPromises()

    // el-form-item 测试桩不渲染 label 文本，
    // 因此这里断言「说明文案」与开关本身，而不是标签文字。
    expect(wrapper.text()).toContain('开启后模型可自行调用检索工具')
    // 工具调用开关有独立 class，避免和「启用/视觉/深度思考」混淆
    const toolSwitch = wrapper.find('.tool-call-switch')
    expect(toolSwitch.exists()).toBe(true)
    // 回填值来自后端 toolCallEnabled=true
    expect(toolSwitch.attributes('data-on')).toBe('true')
  })

  it('保存时原样回传 toolCallEnabled（不会静默关掉已开启的模型）', async () => {
    const wrapper = await mountView()
    await buttonByText(wrapper, '编辑').trigger('click')
    await flushPromises()
    await buttonByText(wrapper, '保存').trigger('click')
    await flushPromises()

    expect(mocks.updateAdminAiModel).toHaveBeenCalledTimes(1)
    const [id, payload] = mocks.updateAdminAiModel.mock.calls[0]
    expect(id).toBe(MODEL.id)
    expect(payload.toolCallEnabled).toBe(true)
    // 其它能力字段同样不能丢
    expect(payload.visionEnabled).toBe(true)
    expect(payload.reasoningEnabled).toBe(true)
  })

  it('关闭开关后保存回传 false（双向可控）', async () => {
    const wrapper = await mountView()
    await buttonByText(wrapper, '编辑').trigger('click')
    await flushPromises()

    await wrapper.find('.tool-call-switch').trigger('click')
    await flushPromises()
    await buttonByText(wrapper, '保存').trigger('click')
    await flushPromises()

    const [, payload] = mocks.updateAdminAiModel.mock.calls[0]
    expect(payload.toolCallEnabled).toBe(false)
  })
})

describe('AdminAiModelsView 列表筛选与脏标记', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('按关键词与启用状态过滤模型卡片', async () => {
    mocks.listAdminAiModels.mockResolvedValue([
      MODEL,
      {
        ...MODEL,
        id: 'm-2',
        name: '云端 GPT',
        model: 'gpt-x',
        baseUrl: 'https://api.example.com/v1',
        enabled: false,
        isDefault: false,
      },
    ])
    const wrapper = mount(AdminAiModelsView, { global: { stubs } })
    await flushPromises()
    expect(wrapper.findAll('.model-card')).toHaveLength(2)

    const search = wrapper.find('.model-toolbar__search')
    await search.setValue('gpt-x')
    await flushPromises()
    expect(wrapper.findAll('.model-card')).toHaveLength(1)
    expect(wrapper.find('.model-card').text()).toContain('云端 GPT')

    // 状态过滤与关键词叠加：云端 GPT 已停用，切到「启用」后无匹配
    const statusSelect = wrapper
      .findAllComponents({ name: 'ElSelectStub' })
      .find((item) => item.text().includes('全部状态'))!
    // 默认值是 'all' 而非空字符串，否则 EP 下拉会显示无标签的「请选择」
    expect(statusSelect.props('modelValue')).toBe('all')
    statusSelect.vm.$emit('update:modelValue', 'enabled')
    await flushPromises()
    expect(wrapper.findAll('.model-card')).toHaveLength(0)
  })

  it('编辑弹窗改动后出现未保存标记', async () => {
    const wrapper = await mountView()
    await buttonByText(wrapper, '编辑').trigger('click')
    await flushPromises()
    expect(wrapper.find('.dirty-indicator').exists()).toBe(false)

    await wrapper.find('.tool-call-switch').trigger('click')
    await flushPromises()
    expect(wrapper.find('.dirty-indicator').exists()).toBe(true)
  })
})
