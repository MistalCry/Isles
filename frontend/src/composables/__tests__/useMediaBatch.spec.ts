import { describe, expect, it, vi } from 'vitest'
import { effectScope } from 'vue'
import { useMediaBatch } from '../useMediaBatch'

const upload = vi.hoisted(() => vi.fn())
vi.mock('@/api', () => ({ mediaApi: {
  uploadMedia: upload, validateMediaFile: () => null, isPreviewUnsupported: () => false,
} }))
vi.mock('@/api/client', () => ({ resolveErrorMessage: () => 'upload failed' }))
vi.mock('element-plus', () => ({ ElMessage: { warning: vi.fn(), error: vi.fn() } }))
vi.mock('vue-i18n', () => ({ useI18n: () => ({ t: (key: string) => key }) }))

function fixture() {
  upload.mockReset()
  const scope = effectScope()
  const urls: string[] = []
  const state = scope.run(() => useMediaBatch(() => urls.length, item => urls.push(item.url), () => false))!
  function pick(...names: string[]) {
    return state.handleFiles({ target: { files: names.map(name => new File(['x'], name)) } } as unknown as Event)
  }
  return { scope, urls, state, pick }
}

describe('ordered media queue', () => {
  it('blocks submission through a failure and resumes in place', async () => {
    const { state, urls, pick, scope } = fixture()
    upload.mockImplementation(async (file: File) => ({ url: file.name }))
      .mockResolvedValueOnce({ url: '1' }).mockRejectedValueOnce(new Error('network'))
    const batch = pick('1', '2', '3')
    expect(state.pending.value).toBe(true)
    await batch
    expect(state.failedUpload.value && state.pending.value).toBe(true)
    expect(urls).toEqual(['1'])
    await state.retryUpload()
    expect(state.pending.value).toBe(false)
    expect(urls).toEqual(['1', '2', '3'])
    scope.stop()
  })
  it('rejects stale results after switching posts', async () => {
    const { state, urls, pick, scope } = fixture()
    let resolveOld!: (value: { url: string }) => void
    const old = new Promise<{ url: string }>(resolve => { resolveOld = resolve })
    upload.mockReturnValueOnce(old).mockResolvedValueOnce({ url: 'new' })
    const first = pick('old')
    state.resetUploads()
    await pick('new')
    resolveOld({ url: 'old' })
    await first
    expect(urls).toEqual(['new'])
    scope.stop()
  })
  it('shares the nine item limit across batches', async () => {
    const { urls, pick, scope } = fixture()
    upload.mockImplementation(async (file: File) => ({ url: file.name }))
    await pick('1', '2')
    await pick('3', '4', '5', '6', '7', '8', '9', '10')
    expect(urls).toEqual(['1','2','3','4','5','6','7','8','9'])
    expect(upload).toHaveBeenCalledTimes(9)
    scope.stop()
  })
})
