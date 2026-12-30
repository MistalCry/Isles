<script setup lang="ts">
import { computed } from 'vue'

/**
 * 搜索关键词高亮：纯文本分段渲染（不使用 v-html，无 XSS 面）。
 * keyword 为空或未命中时原样输出。
 */
const props = withDefaults(
  defineProps<{
    text: string
    keyword?: string
  }>(),
  {
    keyword: '',
  },
)

const segments = computed<Array<{ text: string; hit: boolean }>>(() => {
  const keyword = props.keyword.trim()
  if (!keyword) return [{ text: props.text, hit: false }]
  const lowerText = props.text.toLowerCase()
  const lowerKeyword = keyword.toLowerCase()
  const result: Array<{ text: string; hit: boolean }> = []
  let from = 0
  for (;;) {
    const index = lowerText.indexOf(lowerKeyword, from)
    if (index === -1) break
    if (index > from) result.push({ text: props.text.slice(from, index), hit: false })
    result.push({ text: props.text.slice(index, index + keyword.length), hit: true })
    from = index + keyword.length
  }
  if (from < props.text.length) result.push({ text: props.text.slice(from), hit: false })
  return result.length > 0 ? result : [{ text: props.text, hit: false }]
})
</script>

<template>
  <span class="highlight-text">
    <template v-for="(segment, index) in segments" :key="index">
      <mark v-if="segment.hit" class="highlight-text__hit">{{ segment.text }}</mark>
      <template v-else>{{ segment.text }}</template>
    </template>
  </span>
</template>

<style scoped lang="scss">
.highlight-text__hit {
  padding: 0 1px;
  color: inherit;
  background: var(--isles-accent-soft, var(--isles-primary-soft));
  border-radius: 2px;
}
</style>
