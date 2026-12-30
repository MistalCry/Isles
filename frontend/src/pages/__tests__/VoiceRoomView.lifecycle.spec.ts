import { config, mount, flushPromises } from '@vue/test-utils'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import VoiceRoomView from '../VoiceRoomView.vue'
import { formStubs } from '@/test/formStubs'

Object.assign(config.global.stubs!, formStubs)

const api = vi.hoisted(() => ({
  joinVoiceRoom: vi.fn(),
  leaveVoiceRoom: vi.fn(),
  listOpenVoiceRooms: vi.fn(),
  releaseVoiceSeat: vi.fn(),
  takeVoiceSeat: vi.fn(),
}))
const realtime = vi.hoisted(() => ({
  connected: true,
  subscribe: vi.fn(() => vi.fn()),
  connect: vi.fn(),
}))
vi.mock('@/api/voice', () => api)
vi.mock('@/api', () => ({ channelsApi: { getChannel: vi.fn().mockResolvedValue({ name: 'test' }) } }))
vi.mock('@/stores/auth', () => ({ useAuthStore: () => ({ currentUser: { id: 'self' }, isAuthenticated: true }) }))
vi.mock('@/stores/realtime', () => ({ useRealtimeStore: () => realtime }))
vi.mock('element-plus', () => ({ ElMessage: { success: vi.fn(), error: vi.fn() } }))
const room = { id: 'r', channelId: 'c', title: 'test', seats: [{ index: 0 }] }
const occupied = { ...room, seats: [{ index: 0, userId: 'self', user: { nickname: 'self' } }] }
const track = { enabled: true, stop: vi.fn() }
const stream = { getTracks: () => [track], getAudioTracks: () => [track] }
const getUserMedia = vi.fn()

beforeEach(() => {
  vi.clearAllMocks()
  vi.stubGlobal('navigator', { mediaDevices: { getUserMedia } })
  getUserMedia.mockResolvedValue(stream)
  api.listOpenVoiceRooms.mockResolvedValue([room])
  api.joinVoiceRoom.mockResolvedValue(room)
  api.leaveVoiceRoom.mockResolvedValue(undefined)
  api.takeVoiceSeat.mockResolvedValue(occupied)
  api.releaseVoiceSeat.mockResolvedValue(room)
})
afterEach(() => vi.unstubAllGlobals())

it('上麦后下麦停止采音，离开页面注销在房登记', async () => {
  const wrapper = mount(VoiceRoomView)
  await flushPromises()
  await wrapper.get('.voice-seat button').trigger('click')
  await flushPromises()
  expect(api.takeVoiceSeat).toHaveBeenCalledWith('r', 0)
  expect(track.enabled).toBe(true)
  await wrapper.get('.voice-seat button').trigger('click')
  expect(track.stop).toHaveBeenCalledOnce()
  await flushPromises()
  wrapper.unmount()
  expect(api.leaveVoiceRoom).toHaveBeenCalledWith('r')
})

it('离开页面后才完成麦克风授权，立即关闭音轨且不再抢座', async () => {
  let grant!: (value: unknown) => void
  getUserMedia.mockReturnValueOnce(new Promise(done => { grant = done }))
  const wrapper = mount(VoiceRoomView)
  await flushPromises()
  await wrapper.get('.voice-seat button').trigger('click')
  wrapper.unmount()
  grant(stream)
  await flushPromises()
  expect(track.stop).toHaveBeenCalledOnce()
  expect(api.takeVoiceSeat).not.toHaveBeenCalled()
})

it('抢麦失败不保持采音', async () => {
  api.takeVoiceSeat.mockRejectedValueOnce(new Error('occupied'))
  const wrapper = mount(VoiceRoomView)
  await flushPromises()
  await wrapper.get('.voice-seat button').trigger('click')
  await flushPromises()
  expect(track.stop).toHaveBeenCalledOnce()
  wrapper.unmount()
})

it('进房失败不注册信令订阅', async () => {
  api.joinVoiceRoom.mockRejectedValueOnce(new Error('forbidden'))
  const wrapper = mount(VoiceRoomView)
  await flushPromises()
  expect(realtime.subscribe).not.toHaveBeenCalled()
  wrapper.unmount()
})
