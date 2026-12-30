import { http } from './client'

/** 实时事件信封（与后端 RealtimeEvent 对应；seq 仅持久化事件有）。 */
export interface RealtimeEventEnvelope {
  id: string
  type: string
  ts?: string
  version?: number
  data?: unknown
  seq?: number | null
}

export interface RealtimeEventsPage {
  events: RealtimeEventEnvelope[]
  nextCursor: number
  hasMore: boolean
  expired: boolean
}

/**
 * 断线补拉事件（优化 2）。
 * 不传 after 只返回当前最新游标；传 after 返回该游标之后属于当前用户的事件。
 */
export async function getEvents(after?: number | null, limit = 100): Promise<RealtimeEventsPage> {
  const params: { limit: number; after?: number } = { limit }
  if (after !== undefined && after !== null) params.after = after
  const { data } = await http.get('/realtime/events', { params })
  const record = (data ?? {}) as Record<string, unknown>
  return {
    events: Array.isArray(record.events) ? (record.events as RealtimeEventEnvelope[]) : [],
    nextCursor: Number(record.nextCursor) || 0,
    hasMore: Boolean(record.hasMore),
    expired: Boolean(record.expired),
  }
}
