import { describe, expect, it } from 'vitest'
import { searchItemToChannel, searchItemToPost, toChannel, toChannelRecommendation, toChannelSummary, toPost } from '@/api/adapters'
import { formatReportedCount, viewCountHint } from '@/utils/format'

describe('频道与帖子公共计数', () => {
  it('详情、我的频道、推荐、搜索保留相同成员及帖子总数', () => {
    const counts = { memberCount: 6, postCount: 29 }
    const raw = { id: 'c', name: 'test', ...counts }
    const result = [
      toChannel(raw),
      toChannelSummary(raw),
      toChannelRecommendation({ channelId: 'c', name: 'test', ...counts }).channel,
      searchItemToChannel({ type: 'CHANNEL', id: 'c', title: 'test', ...counts }),
    ]
    for (const channel of result) expect(channel).toMatchObject(raw)
  })

  it('搜索与帖子详情保持相同浏览和分享数据，不以评论总数代替浏览量', () => {
    const counts = { viewCount: 7, recordedViewCount: 0, commentCount: 80, shareCount: 15 }
    const raw = { id: 'p', summary: '摘要', coverThumbUrl: '/preview.jpg', ...counts }
    const search = searchItemToPost(raw)
    expect(search).toMatchObject({ ...counts, content: '摘要', coverUrl: '/preview.jpg', contentFormat: 'PLAIN' })
    expect(toPost(raw)).toMatchObject(counts)
    expect(viewCountHint(search)).toContain('0 次浏览')
    expect(viewCountHint(toPost({ ...raw, recordedViewCount: 7 }))).toBeUndefined()
  })

  it('区分字段缺失、非法值和真实零值，兼容数字字符串', () => {
    for (const value of [undefined, null, '', false, -1, 'NaN']) {
      expect(formatReportedCount(searchItemToChannel({ postCount: value }).postCount)).toBe('—')
      expect(formatReportedCount(searchItemToPost({ viewCount: value }).viewCount)).toBe('—')
    }
    expect(formatReportedCount(toChannel({ postCount: '0' }).postCount)).toBe('0')
    expect(formatReportedCount(toPost({ viewCount: 0 }).viewCount)).toBe('0')
  })
})
