#!/usr/bin/env node
/**
 * 多人语音带宽估算（优化 5，离线模型，不发真实媒体）。
 *
 * 现状：VoiceRoomView.vue 为 P2P mesh，每个上麦者向其余 N-1 个参与者各发一路 Opus 音频；
 * SFU（LiveKit）：发布者只上行 1 路，由媒体服务器分发给订阅者。
 *
 * 规划值：单路语音 48kbps + 约 25% RTP/UDP/RTCP 开销 = 60kbps；可用 VOICE_STREAM_KBPS 覆盖。
 * 该脚本只做带宽/连接数估算，不能替代真实 2/4/8 人弱网、CPU、丢包与 TURN 可达性测试。
 */
import assert from 'node:assert/strict'

const streamKbps = Number(process.env.VOICE_STREAM_KBPS || 60)
assert.ok(Number.isFinite(streamKbps) && streamKbps > 0, 'VOICE_STREAM_KBPS must be a positive number')
const seats = (process.env.VOICE_SEATS || '2,4,6,8,12,20')
  .split(',')
  .map(Number)
  .filter((n) => Number.isInteger(n) && n >= 2)
assert.ok(seats.length > 0, 'VOICE_SEATS must contain integers >= 2')

function mesh(n, speakers = n) {
  return {
    speakerUpKbps: (n - 1) * streamKbps,
    listenerDownKbps: speakers * streamKbps,
    connections: (speakers * (speakers - 1)) / 2 + speakers * (n - speakers),
  }
}

function sfu(n, speakers = n) {
  return {
    publisherUpKbps: streamKbps,
    subscriberDownKbps: speakers * streamKbps,
    serverIngressKbps: speakers * streamKbps,
    serverEgressKbps: speakers * (n - 1) * streamKbps,
  }
}

function recommendation(n) {
  if (n <= 4) return 'P2P 足够（需保证 TURN 可用）'
  if (n <= 8) return 'P2P 可用；移动/弱网或上行吃紧时评估 SFU'
  return '建议 SFU（LiveKit），并核算服务器出口带宽'
}

console.log(`单路语音规划带宽=${streamKbps}kbps（含约 25% 协议开销）；假设全部为可发言麦位（最坏情况）`)
console.log('人数 | Mesh 每上麦者上行/下载 | Mesh 连接数 | SFU 发布者上行/订阅者下载 | SFU 服务器入/出口 | 建议')
console.log('--- | --- | --- | --- | --- | ---')
for (const n of seats) {
  const m = mesh(n)
  const s = sfu(n)
  console.log(
    `${n} | ${m.speakerUpKbps}/${m.listenerDownKbps}kbps | ${m.connections} | ` +
      `${s.publisherUpKbps}/${s.subscriberDownKbps}kbps | ` +
      `${s.serverIngressKbps}/${s.serverEgressKbps}kbps | ${recommendation(n)}`,
  )
}

const mixed = [8, 4]
const m = mesh(mixed[0], mixed[1])
const s = sfu(mixed[0], mixed[1])
console.log(
  `\n混合示例：${mixed[0]} 人房间、${mixed[1]} 人上麦、${mixed[0] - mixed[1]} 人旁听 → ` +
    `Mesh 上麦者上行 ${m.speakerUpKbps}kbps、旁听下载 ${m.listenerDownKbps}kbps；` +
    `SFU 上麦者上行 ${s.publisherUpKbps}kbps、旁听下载 ${s.subscriberDownKbps}kbps、` +
    `服务器出口 ${s.serverEgressKbps}kbps`,
)

console.log(
  '\n结论：2–4 人优先 P2P（省服务器带宽）；5–8 人 P2P 仍可行但需监控上行/连接数；9 人以上（含当前 UI 上限 12）建议 LiveKit SFU。' +
    '当前客户端仅配置 STUN，无 TURN；公网/对称 NAT/移动弱网下 P2P 可能无法建立，接入 TURN 或 LiveKit 内置 TURN 前不应承诺稳定多人通话。',
)
