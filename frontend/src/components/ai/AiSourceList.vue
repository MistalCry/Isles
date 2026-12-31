<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ArrowDown, ArrowRight, ArrowUp } from '@element-plus/icons-vue'
import type { AiSource } from '@/api/ai'

const props = withDefaults(defineProps<{ sources: AiSource[]; compact?: boolean }>(), { compact: false })

/** 来源默认只露前三条，其余点开再看，避免引用区把回答顶走 */
const SOURCE_PREVIEW_COUNT = 3
const expanded = ref(false)
const visibleSources = computed(() =>
  expanded.value ? props.sources : props.sources.slice(0, SOURCE_PREVIEW_COUNT),
)
const hiddenCount = computed(() => Math.max(0, props.sources.length - SOURCE_PREVIEW_COUNT))

const router = useRouter()
const { t } = useI18n()

function openSource(source: AiSource): void {
  if (!source.url) return
  if (/^https?:\/\//i.test(source.url)) {
    window.open(source.url, '_blank', 'noopener,noreferrer')
  } else if (/^\/[^/\\]/.test(source.url)) {
    void router.push(source.url)
  }
}
</script>

<template>
  <section v-if="sources.length > 0" class="ai-sources" :class="{ 'ai-sources--compact': compact }">
    <p class="ai-sources__title">{{ t('ai.sources', { n: sources.length }) }}</p>
    <ol class="ai-sources__list">
      <li v-for="(source, index) in visibleSources" :key="source.id" class="ai-source" :title="source.title" @click="openSource(source)">
        <span class="ai-source__index">{{ source.citation || index + 1 }}</span>
        <div class="ai-source__body">
          <p class="ai-source__name line-clamp-1">{{ source.title }}</p>
          <p v-if="!compact" class="ai-source__excerpt line-clamp-2">{{ source.excerpt }}</p>
          <span v-if="source.channelName" class="ai-source__channel">{{ source.channelName }}</span>
        </div>
        <el-icon class="ai-source__arrow" :size="12"><ArrowRight /></el-icon>
      </li>
    </ol>
    <button
      v-if="hiddenCount > 0"
      type="button"
      class="ai-sources__toggle"
      :aria-expanded="expanded"
      @click="expanded = !expanded"
    >
      <el-icon :size="12"><ArrowUp v-if="expanded" /><ArrowDown v-else /></el-icon>
      {{ expanded ? t('ai.sourcesCollapse') : t('ai.sourcesExpandAll', { n: sources.length }) }}
    </button>
  </section>
</template>

<style scoped lang="scss">
.ai-sources {
  padding: var(--isles-space-3);
  margin-top: var(--isles-space-3);
  background: var(--isles-surface-muted);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-md);
}

.ai-sources--compact {
  padding: var(--isles-space-2);
}

.ai-sources__title {
  margin-bottom: var(--isles-space-2);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
    font-weight: 600;
}

.ai-sources__list {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-2);
}

.ai-source {
  display: flex;
  gap: var(--isles-space-2);
  align-items: flex-start;
  padding: var(--isles-space-2);
  cursor: pointer;
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-sm);
  transition: border-color 0.15s ease;

  &:hover {
    border-color: var(--isles-primary);
  }
}

.ai-source__index {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 4px;
  color: var(--isles-primary);
  font-size: var(--isles-font-xs);
  font-weight: 600;
  background: var(--isles-primary-soft);
  border-radius: 50%;
}

.ai-source__body {
  flex: 1;
  min-width: 0;
}

.ai-source__name {
  color: var(--isles-text);
  font-size: var(--isles-font-sm);
  font-weight: 600;
}

.ai-source__excerpt {
  margin-top: 2px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  line-height: 1.5;
}

.ai-source__channel {
  display: inline-block;
  margin-top: 4px;
  color: var(--isles-primary);
  font-size: var(--isles-font-xs);
}

.ai-sources__toggle {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  padding: 2px 0;
  margin-top: var(--isles-space-2);
  color: var(--isles-primary);
  font-size: var(--isles-font-xs);
  font-weight: 600;
  background: transparent;
  border: none;
  cursor: pointer;
}

.ai-source__arrow {
  flex: none;
  margin-top: 4px;
  color: var(--isles-text-muted);
}
</style>
