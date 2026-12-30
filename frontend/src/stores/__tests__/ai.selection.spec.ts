import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAiStore } from '@/stores/ai'
import { listAiModels, type AiModel } from '@/api/ai'

vi.mock('@/api/ai', () => ({
  getAiStatus: vi.fn().mockResolvedValue({ configured: true }),
  listAiModels: vi.fn(),
}))

const models = [
  { id: 'text', enabled: true, isDefault: true, visionEnabled: false },
  { id: 'local', enabled: true, visionEnabled: true },
  { id: 'vl', enabled: true, visionEnabled: true, isVisionDefault: true },
] as AiModel[]

beforeEach(() => {
  setActivePinia(createPinia())
  localStorage.clear()
  vi.mocked(listAiModels).mockResolvedValue(models)
})

describe('问答模型选择', () => {
  it('旧版的自动记忆不再遮住新平台默认，传图时另用视觉兜底', async () => {
    localStorage.setItem('isles.ai.lastModelId', 'local')
    const store = useAiStore()
    await store.load()
    expect(store.selectedModelId).toBe('text')
    expect(store.canVision).toBe(true)
    expect(store.visionModel?.id).toBe('vl')
    expect(store.selectedModelId).toBe('text')
  })

  it('用户明确选择优先，跟随默认时可再次响应后台变更', async () => {
    const store = useAiStore()
    await store.load()
    store.selectModel('local')
    expect(store.visionModel?.id).toBe('local')
    setActivePinia(createPinia())
    const next = useAiStore()
    await next.load()
    expect(next.selectedModelId).toBe('local')
    next.selectModel(null)
    expect(next.selectedModelId).toBe('text')
    vi.mocked(listAiModels).mockResolvedValue(models.map(m => ({ ...m, isDefault: m.id === 'vl' })))
    await next.load(true)
    expect(next.selectedModelId).toBe('vl')
  })

  it('禁用的视觉兜底不能开放传图，也不能偷偷选择其他本地模型', async () => {
    vi.mocked(listAiModels).mockResolvedValue(models.map(m => ({ ...m, enabled: m.id !== 'vl' })))
    const store = useAiStore()
    await store.load()
    expect(store.canVision).toBe(false)
  })
})
