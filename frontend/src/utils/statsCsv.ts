import type { TrendPoint } from '@/types/models'

/** 日期严格限定为自然日；数值为后端原始计数或比例，不套用页面的缩写格式。 */
export function trendCsv(points: TrendPoint[]): string {
  const fields = [
    'members', 'newMembers', 'lostMembers', 'visits', 'postViews', 'activeUsers',
    'activeRate', 'posts', 'comments', 'likes', 'shares', 'interactions', 'interactionRate',
  ] as const
  const rows = points.map(point => [
    /^\d{4}-\d{2}-\d{2}$/.test(point.date) ? point.date : '',
    ...fields.map(field => Number.isFinite(point[field]) ? point[field] : ''),
  ].join(','))
  return [['date', ...fields].join(','), ...rows, ''].join('\r\n')
}
