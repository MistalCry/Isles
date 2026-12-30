<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Close, Link } from '@element-plus/icons-vue'
import { getChannelPosts } from '@/api/channels'
import { searchPosts } from '@/api/search'
import { resolveErrorMessage } from '@/api/client'
import { MAX_POST_REFERENCES } from '@/constants/app'
import { excerpt, formatRelativeTime } from '@/utils/format'
import type { Post, PostReference } from '@/types/models'

const { t } = useI18n()

const props = withDefaults(
  defineProps<{
    modelValue?: PostReference[]
    channelId?: string
    excludePostId?: string
    disabled?: boolean
  }>(),
  {
    modelValue: () => [],
    channelId: '',
    excludePostId: '',
    disabled: false,
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: PostReference[]]
}>()

interface ReferenceCandidate {
  id: string
  title: string
  excerpt: string
  meta: string
}

const pickerOpen = ref(false)
const keyword = ref('')
const loading = ref(false)
const loadError = ref('')
const candidates = ref<ReferenceCandidate[]>([])
const maxReferences = MAX_POST_REFERENCES
let requestSeq = 0
let searchTimer: number | undefined

const selectedIds = computed(
  () => new Set(props.modelValue.map((item) => item.id).filter(Boolean)),
)
const limitReached = computed(() => props.modelValue.length >= maxReferences)
const availableCandidates = computed(() =>
  candidates.value.filter(
    (candidate) => candidate.id !== props.excludePostId && !selectedIds.value.has(candidate.id),
  ),
)

function fromPost(post: Post): ReferenceCandidate {
  const author = post.author?.nickname || post.author?.username || ''
  const channel = post.channel?.name || ''
  return {
    id: post.id,
    title: post.title?.trim() || '',
    excerpt: post.content ? excerpt(post.content, 90) : '',
    meta: [channel, author, post.createdAt ? formatRelativeTime(post.createdAt) : '']
      .filter(Boolean)
      .join(' · '),
  }
}

function referenceTitle(reference: PostReference): string {
  const title = reference.title?.trim()
  if (title) return title
  const summary = reference.excerpt ? excerpt(reference.excerpt, 60) : ''
  return summary || t('post.references.untitled')
}

async function loadCandidates(): Promise<void> {
  const seq = ++requestSeq
  loading.value = true
  loadError.value = ''
  try {
    const q = keyword.value.trim()
    const items: Post[] = q
      ? (await searchPosts({ q, limit: 12, silent: true })).items
      : props.channelId
        ? (await getChannelPosts(props.channelId, { tab: 'latest', limit: 12, silent: true })).items
        : []
    if (seq !== requestSeq) return
    const seen = new Set<string>()
    const next: ReferenceCandidate[] = []
    for (const post of items) {
      if (!post?.id || seen.has(post.id)) continue
      seen.add(post.id)
      next.push(fromPost(post))
    }
    candidates.value = next
  } catch (err) {
    if (seq !== requestSeq) return
    candidates.value = []
    loadError.value = resolveErrorMessage(err, t('post.references.loadFailed'))
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function openPicker(): void {
  if (props.disabled || limitReached.value) return
  keyword.value = ''
  pickerOpen.value = true
}

function addCandidate(candidate: ReferenceCandidate): void {
  if (props.disabled || limitReached.value || selectedIds.value.has(candidate.id)) return
  emit('update:modelValue', [
    ...props.modelValue,
    {
      id: candidate.id,
      title: candidate.title || null,
      excerpt: candidate.excerpt || null,
      available: true,
    },
  ])
}

function removeReference(index: number): void {
  if (props.disabled) return
  const next = props.modelValue.slice()
  next.splice(index, 1)
  emit('update:modelValue', next)
}

watch(pickerOpen, (open) => {
  if (open) {
    void loadCandidates()
    return
  }
  if (searchTimer !== undefined) {
    window.clearTimeout(searchTimer)
    searchTimer = undefined
  }
})

watch(keyword, () => {
  if (!pickerOpen.value) return
  if (searchTimer !== undefined) window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(() => {
    searchTimer = undefined
    void loadCandidates()
  }, 280)
})

onBeforeUnmount(() => {
  if (searchTimer !== undefined) window.clearTimeout(searchTimer)
})
</script>

<template>
  <div class="post-ref-picker" :class="{ 'is-disabled': disabled }">
    <ul v-if="modelValue.length > 0" class="post-ref-picker__selected">
      <li
        v-for="(reference, index) in modelValue"
        :key="`${reference.id}-${index}`"
        class="post-ref-picker__chip"
        :class="{ 'is-unavailable': reference.available === false || !reference.id }"
      >
        <span class="post-ref-picker__chip-body">
          <template v-if="reference.available !== false && reference.id">
            <strong class="post-ref-picker__chip-title line-clamp-1">{{ referenceTitle(reference) }}</strong>
            <small
              v-if="reference.title?.trim() && reference.excerpt"
              class="post-ref-picker__chip-excerpt line-clamp-1"
            >
              {{ excerpt(reference.excerpt, 80) }}
            </small>
          </template>
          <span v-else class="post-ref-picker__chip-unavailable">{{ t('post.references.unavailable') }}</span>
        </span>
        <button
          type="button"
          class="post-ref-picker__chip-remove"
          :disabled="disabled"
          :aria-label="t('post.references.remove')"
          @click="removeReference(index)"
        >
          <el-icon :size="12"><Close /></el-icon>
        </button>
      </li>
    </ul>

    <el-button
      text
      size="small"
      :icon="Link"
      :disabled="disabled || limitReached"
      :title="limitReached ? t('post.references.limitReached', { n: maxReferences }) : undefined"
      class="post-ref-picker__trigger"
      @click="openPicker"
    >
      {{ t('post.references.add') }}
    </el-button>

    <el-dialog
      v-model="pickerOpen"
      :title="t('post.references.pickerTitle')"
      width="min(560px, 94vw)"
      top="8vh"
      append-to-body
      class="post-ref-picker-dialog"
    >
      <div class="post-ref-picker__dialog">
        <el-input
          v-model="keyword"
          :placeholder="t('post.references.searchPlaceholder')"
          :aria-label="t('post.references.searchPlaceholder')"
          clearable
          @keyup.enter="loadCandidates"
        />
        <p class="post-ref-picker__hint">
          {{ t('post.references.searchHint') }}
          <span class="post-ref-picker__limit">{{ t('post.references.limit', { n: maxReferences }) }}</span>
        </p>
        <p v-if="limitReached" class="post-ref-picker__limit-reached">
          {{ t('post.references.limitReached', { n: maxReferences }) }}
        </p>

        <div v-if="loading" class="post-ref-picker__state">{{ t('common.loading') }}</div>

        <div v-else-if="loadError" class="post-ref-picker__error">
          <span>{{ loadError }}</span>
          <el-button text size="small" @click="loadCandidates">{{ t('common.retry') }}</el-button>
        </div>

        <ul v-else-if="availableCandidates.length > 0" class="post-ref-picker__list">
          <li v-for="candidate in availableCandidates" :key="candidate.id">
            <button
              type="button"
              class="post-ref-picker__item"
              :disabled="limitReached"
              @click="addCandidate(candidate)"
            >
              <span class="post-ref-picker__item-body">
                <strong class="post-ref-picker__item-title line-clamp-1">
                  {{ candidate.title || candidate.excerpt || t('post.references.untitled') }}
                </strong>
                <small
                  v-if="candidate.title && candidate.excerpt"
                  class="post-ref-picker__item-excerpt line-clamp-2"
                >
                  {{ candidate.excerpt }}
                </small>
                <small v-if="candidate.meta" class="post-ref-picker__item-meta line-clamp-1">
                  {{ candidate.meta }}
                </small>
              </span>
              <span class="post-ref-picker__item-action">{{ t('post.references.addOne') }}</span>
            </button>
          </li>
        </ul>

        <div v-else class="post-ref-picker__state">{{ t('post.references.empty') }}</div>
      </div>

      <template #footer>
        <span class="post-ref-picker__count">{{ t('post.references.selected', { n: modelValue.length }) }}</span>
        <span class="post-ref-picker__limit">{{ t('post.references.limit', { n: maxReferences }) }}</span>
        <el-button @click="pickerOpen = false">{{ t('common.close') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.post-ref-picker {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-2);
  align-items: flex-start;
  min-width: 0;
}

.post-ref-picker__selected {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  width: 100%;
}

.post-ref-picker__chip {
  display: inline-flex;
  gap: var(--isles-space-2);
  align-items: center;
  max-width: 100%;
  padding: 4px 4px 4px 10px;
  background: var(--isles-surface-muted);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-sm);

  &.is-unavailable {
    border-style: dashed;
  }
}

.post-ref-picker__chip-body {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.post-ref-picker__chip-title {
  max-width: 280px;
  color: var(--isles-text);
  font-size: var(--isles-font-xs);
  font-weight: 600;
}

.post-ref-picker__chip-excerpt {
  max-width: 280px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-ref-picker__chip-unavailable {
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-ref-picker__chip-remove {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  padding: 0;
  color: var(--isles-text-muted);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: var(--isles-radius-sm);

  &:hover:not(:disabled) {
    color: var(--isles-danger);
    background: var(--isles-hover);
  }

  &:disabled {
    cursor: not-allowed;
    opacity: 0.5;
  }
}

.post-ref-picker__trigger {
  padding-left: 0;
}

.post-ref-picker__dialog {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-2);
}

.post-ref-picker__hint {
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-ref-picker__limit {
  margin-left: var(--isles-space-1);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-ref-picker__limit-reached {
  padding: 4px 8px;
  color: var(--isles-warning-text);
  font-size: var(--isles-font-xs);
  background: var(--isles-warning-soft);
  border: 1px solid var(--isles-warning-border);
  border-radius: var(--isles-radius-sm);
}

.post-ref-picker__state {
  padding: var(--isles-space-5) var(--isles-space-2);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-sm);
  text-align: center;
}

.post-ref-picker__error {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  justify-content: space-between;
  padding: var(--isles-space-3);
  color: var(--isles-danger-text);
  font-size: var(--isles-font-sm);
  background: var(--isles-danger-soft);
  border: 1px solid var(--isles-danger-border);
  border-radius: var(--isles-radius-sm);
}

.post-ref-picker__list {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-2);
  max-height: min(52vh, 420px);
  overflow-y: auto;
}

.post-ref-picker__item {
  display: flex;
  gap: var(--isles-space-3);
  align-items: center;
  width: 100%;
  padding: var(--isles-space-2) var(--isles-space-3);
  text-align: left;
  cursor: pointer;
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-sm);
  transition:
    border-color 0.15s ease,
    background 0.15s ease;

  &:hover {
    background: var(--isles-hover);
    border-color: var(--isles-border-strong);
  }

  &:disabled {
    cursor: not-allowed;
    opacity: 0.55;
  }
}

.post-ref-picker__item-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.post-ref-picker__item-title {
  color: var(--isles-text);
  font-size: var(--isles-font-sm);
  font-weight: 600;
  overflow-wrap: anywhere;
}

.post-ref-picker__item-excerpt {
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-xs);
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.post-ref-picker__item-meta {
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-ref-picker__item-action {
  flex: none;
  color: var(--isles-primary);
  font-size: var(--isles-font-xs);
  font-weight: 600;
}

.post-ref-picker__count {
  margin-right: var(--isles-space-3);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

@media (max-width: 767px) {
  .post-ref-picker__chip-title,
  .post-ref-picker__chip-excerpt {
    max-width: 60vw;
  }

  .post-ref-picker__item {
    padding: var(--isles-space-2);
  }
}
</style>
