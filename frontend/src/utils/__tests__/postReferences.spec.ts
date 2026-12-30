import { describe, expect, it } from 'vitest'
import { referenceFromPost, toReferenceIds } from '@/utils/postReferences'
import type { Post } from '@/types/models'

describe('postReferences 工具', () => {
  it('toReferenceIds 去重、保序并过滤空 ID', () => {
    expect(
      toReferenceIds([
        { id: 'p1', available: true },
        { id: ' p2 ', available: true },
        { id: 'p1', available: true },
        { id: '', available: false },
      ]),
    ).toEqual(['p1', 'p2'])
  })

  it('toReferenceIds 对空值返回空数组', () => {
    expect(toReferenceIds(undefined)).toEqual([])
    expect(toReferenceIds(null)).toEqual([])
    expect(toReferenceIds([])).toEqual([])
  })

  it('referenceFromPost 生成可见引用摘要', () => {
    const post = {
      id: 'p1',
      title: ' 后续进展 ',
      content: '<p>正文摘要</p>',
    } as Post
    expect(referenceFromPost(post)).toEqual({
      id: 'p1',
      title: '后续进展',
      excerpt: '正文摘要',
      available: true,
    })
  })
})
