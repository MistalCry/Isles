<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed } from 'vue'
import { Clock, Link, Warning } from '@element-plus/icons-vue'
import { excerpt } from '@/utils/format'
import type { PostReference } from '@/types/models'

const { t } = useI18n()

const props = withDefaults(
  defineProps<{
    /** 作者手动选择的引用（最多 10 条） */
    references?: PostReference[] | null
    /** 系统追加的后续进展帖（只读，不参与手动选择，不被普通编辑清除） */
    followUpReferences?: PostReference[] | null
    compact?: boolean
  }>(),
  {
    references: null,
    followUpReferences: null,
    compact: false,
  },
)

function cleanList(list?: PostReference[] | null): PostReference[] {
  return (list ?? []).filter((item): item is PostReference => Boolean(item))
}

/**
 * 后端已按时间倒序返回后续帖；仅当所有项都带可解析时间时按时间倒序兜底。
 * 缺少时间或时间相同时保持后端返回顺序（稳定排序），避免无 createdAt 时顺序抖动。
 */
function orderedFollowUps(list: PostReference[]): PostReference[] {
  if (list.length <= 1) return list
  const stamps = list.map((item) => (item.createdAt ? Date.parse(item.createdAt) : Number.NaN))
  if (stamps.some((stamp) => Number.isNaN(stamp))) return list
  return list
    .map((item, index) => ({ item, stamp: stamps[index], index }))
    .sort((left, right) => right.stamp - left.stamp || left.index - right.index)
    .map((entry) => entry.item)
}

const manualReferences = computed(() => cleanList(props.references))
const followUps = computed(() => orderedFollowUps(cleanList(props.followUpReferences)))
const hasAny = computed(() => manualReferences.value.length > 0 || followUps.value.length > 0)

function canOpen(reference: PostReference): boolean {
  return reference.available !== false && Boolean(reference.id)
}

function referenceTitle(reference: PostReference): string {
  const title = reference.title?.trim()
  if (title) return title
  const summary = reference.excerpt ? excerpt(reference.excerpt, 60) : ''
  return summary || t('post.references.untitled')
}

function referenceExcerpt(reference: PostReference): string {
  // 标题为空时摘要已作为标题展示，不再重复一行
  if (!reference.title?.trim() || !reference.excerpt) return ''
  return excerpt(reference.excerpt, 90)
}
</script>

<template>
  <section v-if="hasAny" class="post-references" :class="{ 'post-references--compact': compact }">
    <div v-if="followUps.length > 0" class="post-references__group post-references__group--follow-up">
      <header class="post-references__head">
        <el-icon :size="14"><Clock /></el-icon>
        <span class="post-references__title">{{ t('post.references.followUp') }}</span>
        <span class="post-references__count">{{ t('post.references.followUpCount', { n: followUps.length }) }}</span>
      </header>

      <ul class="post-references__list">
        <li v-for="(reference, index) in followUps" :key="`follow-up-${reference.id}-${index}`">
          <RouterLink
            v-if="canOpen(reference)"
            :to="{ name: 'post', params: { id: reference.id } }"
            class="post-ref post-ref--available post-ref--follow-up"
          >
            <span class="post-ref__body">
              <strong class="post-ref__title line-clamp-1">{{ referenceTitle(reference) }}</strong>
              <span v-if="referenceExcerpt(reference)" class="post-ref__excerpt line-clamp-2">
                {{ referenceExcerpt(reference) }}
              </span>
            </span>
          </RouterLink>

          <div v-else class="post-ref post-ref--unavailable" role="note" aria-disabled="true">
            <el-icon :size="14"><Warning /></el-icon>
            <span class="post-ref__unavailable">{{ t('post.references.followUpUnavailable') }}</span>
          </div>
        </li>
      </ul>
    </div>

    <div v-if="manualReferences.length > 0" class="post-references__group">
      <header class="post-references__head">
        <el-icon :size="14"><Link /></el-icon>
        <span class="post-references__title">{{ t('post.references.title') }}</span>
        <span class="post-references__count">{{ t('post.references.count', { n: manualReferences.length }) }}</span>
      </header>

      <ul class="post-references__list">
        <li v-for="(reference, index) in manualReferences" :key="`reference-${reference.id}-${index}`">
          <RouterLink
            v-if="canOpen(reference)"
            :to="{ name: 'post', params: { id: reference.id } }"
            class="post-ref post-ref--available"
          >
            <span class="post-ref__body">
              <strong class="post-ref__title line-clamp-1">{{ referenceTitle(reference) }}</strong>
              <span v-if="referenceExcerpt(reference)" class="post-ref__excerpt line-clamp-2">
                {{ referenceExcerpt(reference) }}
              </span>
            </span>
          </RouterLink>

          <div v-else class="post-ref post-ref--unavailable" role="note" aria-disabled="true">
            <el-icon :size="14"><Warning /></el-icon>
            <span class="post-ref__unavailable">{{ t('post.references.unavailable') }}</span>
          </div>
        </li>
      </ul>
    </div>
  </section>
</template>

<style scoped lang="scss">
.post-references {
  padding: var(--isles-space-3);
  margin-top: var(--isles-space-3);
  background: var(--isles-surface-muted);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-md);
}

.post-references__group + .post-references__group {
  padding-top: var(--isles-space-3);
  margin-top: var(--isles-space-3);
  border-top: 1px solid var(--isles-border);
}

.post-references__head {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  margin-bottom: var(--isles-space-2);
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-xs);
}

.post-references__title {
  font-weight: 600;
}

.post-references__group--follow-up .post-references__head {
  color: var(--isles-accent-strong);
}

.post-references__count {
  margin-left: auto;
  color: var(--isles-text-muted);
}

.post-references__list {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-2);
}

.post-ref {
  display: flex;
  gap: var(--isles-space-2);
  align-items: flex-start;
  padding: var(--isles-space-2) var(--isles-space-3);
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-sm);
  transition:
    border-color 0.15s ease,
    background 0.15s ease;
}

.post-ref--available {
  color: inherit;

  &:hover {
    background: var(--isles-hover);
    border-color: var(--isles-border-strong);
  }
}

.post-ref--follow-up {
  border-left: 3px solid var(--isles-accent);
}

.post-ref__body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.post-ref__title {
  color: var(--isles-text);
  font-size: var(--isles-font-sm);
  font-weight: 600;
  overflow-wrap: anywhere;
}

.post-ref__excerpt {
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.post-ref--unavailable {
  align-items: center;
  color: var(--isles-text-muted);
  background: transparent;
  border-style: dashed;
}

.post-ref__unavailable {
  font-size: var(--isles-font-xs);
}

.post-references--compact {
  padding: var(--isles-space-2);
  margin-top: var(--isles-space-2);

  .post-references__head {
    margin-bottom: var(--isles-space-1);
  }

  .post-references__group + .post-references__group {
    padding-top: var(--isles-space-2);
    margin-top: var(--isles-space-2);
  }

  .post-ref {
    padding: 6px var(--isles-space-2);
  }
}
</style>
