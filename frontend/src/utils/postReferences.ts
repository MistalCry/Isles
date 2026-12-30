import type { Post, PostReference } from '@/types/models'
import { excerpt } from './format'

/** 提交给后端的引用 ID 列表：去重、保序并过滤空 ID。 */
export function toReferenceIds(references?: PostReference[] | null): string[] {
  const seen = new Set<string>()
  const ids: string[] = []
  for (const reference of references ?? []) {
    const id = reference?.id?.trim()
    if (!id || seen.has(id)) continue
    seen.add(id)
    ids.push(id)
  }
  return ids
}

/** 从可见帖子生成引用摘要（用于选择器选中后立即展示，保存后以服务端返回为准）。 */
export function referenceFromPost(post: Post): PostReference {
  return {
    id: post.id,
    title: post.title?.trim() || null,
    excerpt: post.content ? excerpt(post.content, 100) : null,
    available: true,
  }
}
