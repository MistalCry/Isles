import { describe, expect, it, vi } from 'vitest'

// 「运行一次」要跑完整模型调用，必须单独放宽超时；这里锁住参数，防止以后被
// 顺手改回全局 20 秒（用户实测过：后端成功、前端报连接失败）。
const mocks = vi.hoisted(() => ({ post: vi.fn(), put: vi.fn(), get: vi.fn(), delete: vi.fn() }))

vi.mock('@/api/client', () => ({
  http: { post: mocks.post, put: mocks.put, get: mocks.get, delete: mocks.delete },
}))

import {
  getAgentSwitches,
  isRequestTimeout,
  listAdminAgentFollowUps,
  runAdminAgentNow,
  RUN_NOW_TIMEOUT_MS,
  toAgentUser,
  updateAdminAgent,
} from '@/pages/admin/agentApi'

describe('runAdminAgentNow（超时单独放宽）', () => {
  it('用 180 秒超时且静默，避免全局 20 秒把成功当失败', async () => {
    mocks.post.mockResolvedValue({ data: { status: 'SUCCESS', run: { id: 'r1' } } })
    const result = await runAdminAgentNow('01AGENT')
    expect(mocks.post).toHaveBeenCalledWith(
      '/admin/agents/01AGENT/run-now',
      undefined,
      { timeout: RUN_NOW_TIMEOUT_MS, silent: true },
    )
    expect(RUN_NOW_TIMEOUT_MS).toBe(180_000)
    expect(result.status).toBe('SUCCESS')
    expect(result.run?.id).toBe('r1')
  })

  it('isRequestTimeout 认 axios 的超时码（包在 AppError.cause 里）', () => {
    expect(isRequestTimeout({ cause: { code: 'ECONNABORTED' } })).toBe(true)
    expect(isRequestTimeout({ cause: { code: 'ETIMEDOUT' } })).toBe(true)
    expect(isRequestTimeout({ cause: { code: 'ERR_NETWORK' } })).toBe(false)
    expect(isRequestTimeout(new Error('boom'))).toBe(false)
    expect(isRequestTimeout(null)).toBe(false)
  })
})

describe('updateAdminAgent（头像字段）', () => {
  it('传了 avatarUrl 就随人设一起提交', async () => {
    mocks.put.mockResolvedValue({ data: { id: 'p1', userId: 'u1' } })
    await updateAdminAgent('u1', { displayName: '小助手', avatarUrl: '/media/agent.png', profile: {} })
    expect(mocks.put.mock.calls[0][1]).toMatchObject({ avatarUrl: '/media/agent.png' })
  })

  it('没传 avatarUrl 时不覆盖已有头像', async () => {
    mocks.put.mockResolvedValue({ data: { id: 'p1', userId: 'u1' } })
    await updateAdminAgent('u1', { displayName: '小助手', profile: {} })
    expect(mocks.put.mock.calls[0][1]).not.toHaveProperty('avatarUrl')
  })

  it('avatarUrl 为 null 表示清空', async () => {
    mocks.put.mockResolvedValue({ data: { id: 'p1', userId: 'u1' } })
    await updateAdminAgent('u1', { displayName: '小助手', avatarUrl: null, profile: {} })
    expect(mocks.put.mock.calls[0][1]).toHaveProperty('avatarUrl', null)
  })
})

describe('updateAdminAgent（模型字段）', () => {
  it('选了模型就下发 modelConfigId', async () => {
    mocks.put.mockResolvedValue({ data: { id: 'p1', userId: 'u1' } })
    await updateAdminAgent('u1', { displayName: '小助手', modelConfigId: 'm-2', profile: {} })
    expect(mocks.put.mock.calls[0][1]).toHaveProperty('modelConfigId', 'm-2')
  })

  it('跟随默认时下发 null（不是空串）', async () => {
    mocks.put.mockResolvedValue({ data: { id: 'p1', userId: 'u1' } })
    await updateAdminAgent('u1', { displayName: '小助手', modelConfigId: null, profile: {} })
    expect(mocks.put.mock.calls[0][1]).toHaveProperty('modelConfigId', null)
  })

  it('没改过就不下发（undefined），避免覆盖别处改的模型', async () => {
    mocks.put.mockResolvedValue({ data: { id: 'p1', userId: 'u1' } })
    await updateAdminAgent('u1', { displayName: '小助手', profile: {} })
    expect(mocks.put.mock.calls[0][1]).not.toHaveProperty('modelConfigId')
  })
})

describe('toAgentUser（模型字段）', () => {
  it('兼容 camelCase / snake_case，缺省为 null', () => {
    expect(toAgentUser({ id: 'u1', modelName: 'Qwen3 8B', modelConfigId: 'm-1' })).toMatchObject({
      modelName: 'Qwen3 8B',
      modelConfigId: 'm-1',
    })
    expect(toAgentUser({ id: 'u2', model_name: 'Qwen3 8B', model_config_id: 'm-2' })).toMatchObject({
      modelName: 'Qwen3 8B',
      modelConfigId: 'm-2',
    })
    // 跟随默认：后端不给字段，页面显示「跟随默认」
    expect(toAgentUser({ id: 'u3' })).toMatchObject({ modelName: null, modelConfigId: null })
  })
})

describe('getAgentSwitches（事件跟进全局开关）', () => {
  it('按后端返回透传 followUpEnabled；旧后端缺省保持 null，失败返回 null', async () => {
    mocks.get.mockResolvedValueOnce({
      data: { enabled: true, dailyPostLimit: 5, dailyTokenBudget: 100, followUpEnabled: false },
    })
    expect((await getAgentSwitches())?.followUpEnabled).toBe(false)

    mocks.get.mockResolvedValueOnce({
      data: { enabled: true, dailyPostLimit: 5, dailyTokenBudget: 100, followUpEnabled: true },
    })
    expect((await getAgentSwitches())?.followUpEnabled).toBe(true)

    mocks.get.mockResolvedValueOnce({
      data: { enabled: true, dailyPostLimit: 5, dailyTokenBudget: 100 },
    })
    expect((await getAgentSwitches())?.followUpEnabled).toBeNull()

    mocks.get.mockRejectedValueOnce(new Error('403'))
    expect(await getAgentSwitches()).toBeNull()
  })
})

describe('listAdminAgentFollowUps（后端 TaskView 协议）', () => {
  it('按 userId 读取 follow-ups 并映射任务状态、来源、关联帖与检查记录', async () => {
    mocks.get.mockResolvedValueOnce({
      data: {
        items: [
          {
            id: 't1',
            agent_id: 'u1',
            channel_id: 'ch1',
            root_post_id: 'r1',
            title: '事件标题',
            search_topic: '检索主题',
            horizon: 'long',
            status: 'tracking',
            expires_at: '2027-01-05T08:00:00Z',
            next_check_at: '2026-12-31T20:00:00Z',
            last_checked_at: '2026-12-30T20:00:00Z',
            last_check_outcome: 'PROGRESS',
            progress_count: 2,
            last_progress_at: '2026-12-30T20:00:00Z',
            last_follow_post_id: 'f2',
            sources: [
              {
                url: 'https://example.com/news',
                title: 'Example 报道',
                publisher: 'example.com',
                used_count: 3,
              },
            ],
            posts: [
              { post_id: 'r1', kind: 'root', created_at: '2026-12-28T08:00:00Z' },
              { post_id: 'f2', kind: 'follow_up', created_at: '2026-12-30T08:00:00Z' },
            ],
            recent_checks: [
              {
                id: 'c1',
                checked_at: '2026-12-30T20:00:00Z',
                local_date: '2026-12-30',
                outcome: 'progress',
                follow_post_id: 'f2',
                summary: '确认新进展',
                tokens_in: 120,
                tokens_out: 40,
              },
            ],
          },
        ],
        nextCursor: 'cursor-1',
      },
    })

    const page = await listAdminAgentFollowUps('u1')

    expect(mocks.get).toHaveBeenCalledWith('/admin/agents/u1/follow-ups')
    expect(page.nextCursor).toBe('cursor-1')
    expect(page.items[0]).toMatchObject({
      id: 't1',
      agentId: 'u1',
      channelId: 'ch1',
      rootPostId: 'r1',
      title: '事件标题',
      searchTopic: '检索主题',
      horizon: 'LONG',
      status: 'TRACKING',
      lastCheckOutcome: 'PROGRESS',
      progressCount: 2,
      lastFollowPostId: 'f2',
    })
    expect(page.items[0].sources[0]).toMatchObject({
      url: 'https://example.com/news',
      title: 'Example 报道',
      publisher: 'example.com',
      usedCount: 3,
    })
    expect(page.items[0].posts).toEqual([
      { postId: 'r1', kind: 'ROOT', createdAt: '2026-12-28T08:00:00Z' },
      { postId: 'f2', kind: 'FOLLOW_UP', createdAt: '2026-12-30T08:00:00Z' },
    ])
    expect(page.items[0].recentChecks[0]).toMatchObject({
      id: 'c1',
      localDate: '2026-12-30',
      outcome: 'PROGRESS',
      followPostId: 'f2',
      summary: '确认新进展',
      tokensIn: 120,
      tokensOut: 40,
    })
  })
})

describe('updateAdminAgent（timezone 写入）', () => {
  it('后端支持写入 timezone：提交时清理首尾空白', async () => {
    mocks.put.mockResolvedValue({ data: { id: 'p1', userId: 'u1' } })
    await updateAdminAgent('u1', {
      displayName: '小助手',
      profile: { timezone: ' Asia/Shanghai ' },
    })
    expect(mocks.put.mock.calls[0][1]).toHaveProperty('timezone', 'Asia/Shanghai')
  })

  it('未提交 timezone 时不下发，避免覆盖已有配置', async () => {
    mocks.put.mockResolvedValue({ data: { id: 'p1', userId: 'u1' } })
    await updateAdminAgent('u1', { displayName: '小助手', profile: {} })
    expect(mocks.put.mock.calls[0][1]).not.toHaveProperty('timezone')
  })
})

describe('toAgentUser（时区与活跃时段）', () => {
  it('读取后端 AgentView 顶层的 timezone / activeHours', () => {
    const agent = toAgentUser({
      id: 'p1',
      userId: 'u1',
      displayName: '岛上小助手',
      timezone: 'Asia/Shanghai',
      activeHours: [[20, 24], [0, 1]],
    })
    expect(agent?.profile.timezone).toBe('Asia/Shanghai')
    expect(agent?.profile.activeHours).toEqual([[20, 24], [0, 1]])
  })

  it('兼容嵌套 profile 的 timezone 与 active_hours', () => {
    const agent = toAgentUser({
      id: 'p1',
      userId: 'u1',
      profile: { timezone: 'Asia/Tokyo', active_hours: '20-24,0-1' },
    })
    expect(agent?.profile.timezone).toBe('Asia/Tokyo')
    expect(agent?.profile.activeHours).toEqual([[20, 24], [0, 1]])
  })
})
