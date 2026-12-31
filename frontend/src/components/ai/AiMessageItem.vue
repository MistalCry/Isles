<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, nextTick, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { RefreshRight, EditPen, ArrowDown, ArrowRight } from '@element-plus/icons-vue'
import type { AiMessage } from '@/api/ai'
import { formatRelativeTime } from '@/utils/format'
import UserAvatar from '@/components/UserAvatar.vue'
import AiSourceList from './AiSourceList.vue'
import { citedLabels, renderAnswer } from './markdown'

const { t } = useI18n()
const router = useRouter()

const props = withDefaults(
  defineProps<{
    message: AiMessage
    streaming?: boolean
    editable?: boolean
    canRegenerate?: boolean
    assistantName?: string | null
    assistantAvatarUrl?: string | null
    modelName?: string
  }>(),
  {
    streaming: false,
    editable: false,
    canRegenerate: false,
    assistantName: '',
    assistantAvatarUrl: null,
    modelName: '',
  },
)

const emit = defineEmits<{ regenerate: []; edit: [content: string] }>()

const editing = ref(false)
const draft = ref('')
const reasoningOpen = ref(false)
const reasoningRef = ref<HTMLElement | null>(null)
/** 思考尾随：默认贴着最新三行，用户上滚查看后暂停，滚回底部恢复 */
const reasoningFollow = ref(true)

const isUser = computed(() => props.message.role === 'USER')
const isFailed = computed(() => props.message.status === 'FAILED')
const isAborted = computed(() => props.message.status === 'ABORTED')
const showTyping = computed(
  () => props.streaming && !props.message.content,
)
const reasoning = computed(() => props.message.reasoningContent?.trim() ?? '')
const hasContent = computed(() => Boolean(props.message.content?.trim()))
/** 来源签名：sources 被整体替换或原地改标题时都触发引用胶囊重渲染，与落库重载一致 */
const sourcesSignature = computed(() =>
  (props.message.sources ?? []).map((source) => `${source.citation ?? ''}|${source.title}|${source.url}`).join('\n'),
)
const answerHtml = computed(() => {
  void sourcesSignature.value
  return renderAnswer(props.message.content, props.message.sources ?? [], {
    sourceFallback: (n) => t('ai.citationSource', { n }),
    internalHint: t('ai.citationInternal'),
    externalHint: t('ai.citationExternal'),
  })
})
/** 正文实际引用的编号：来源列表默认只露被引用的，未引用的折叠弱化 */
const cited = computed(() => citedLabels(props.message.content ?? ''))
/** 流式思考中且未手动展开：只露最新三行，避免等待空窗 */
const reasoningTail = computed(() => props.streaming && !reasoningOpen.value)
/** 后端提示（如切换无视觉模型后忽略历史图片），仅助手消息展示 */
const notice = computed(() => (isUser.value ? '' : (props.message.notice ?? '').trim()))

function scrollReasoningToBottom(): void {
  const element = reasoningRef.value
  if (element) element.scrollTop = element.scrollHeight
}

watch(
  () => props.message.reasoningContent,
  () => {
    if (reasoningFollow.value) void nextTick(scrollReasoningToBottom)
  },
)

watch(
  () => props.streaming,
  (streaming) => {
    if (streaming) {
      reasoningFollow.value = true
      void nextTick(scrollReasoningToBottom)
    }
  },
)

function toggleReasoning(): void {
  reasoningOpen.value = !reasoningOpen.value
  if (reasoningOpen.value && reasoningFollow.value) void nextTick(scrollReasoningToBottom)
}

function onReasoningScroll(): void {
  const element = reasoningRef.value
  if (!element) return
  reasoningFollow.value = element.scrollHeight - element.scrollTop - element.clientHeight < 24
}

/** 站内链接走路由跳转不整页刷新；外部链接由 target=_blank 新窗口打开 */
function onContentClick(event: MouseEvent): void {
  const anchor = (event.target as HTMLElement).closest('a')
  const href = anchor?.getAttribute('href')
  if (!href || !/^\/[^/\\]/.test(href)) return
  if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return
  event.preventDefault()
  void router.push(href)
}

function beginEdit(): void {
  if (!props.editable || props.streaming) return
  draft.value = props.message.content
  editing.value = true
}

function cancelEdit(): void {
  editing.value = false
  draft.value = ''
}

function submitEdit(): void {
  const content = draft.value.trim()
  if (!content) return
  editing.value = false
  emit('edit', content)
}
</script>

<template>
  <article class="ai-message" :class="[isUser ? 'ai-message--user' : 'ai-message--assistant']">
    <UserAvatar
      v-if="!isUser"
      class="ai-message__avatar"
      :src="assistantAvatarUrl"
      :name="assistantName || t('ai.chat.ask')"
      :size="32"
      square
    />

    <div class="ai-message__main">
      <header class="ai-message__head">
        <span class="ai-message__author">{{ isUser ? t('ai.message.me') : assistantName || t('ai.chat.ask') }}</span>
        <span class="ai-message__time">{{ formatRelativeTime(message.createdAt) }}</span>
        <el-tag v-if="isAborted" size="small" type="warning" effect="plain">{{ t('ai.message.stopped') }}</el-tag>
        <el-tag v-if="isFailed" size="small" type="danger" effect="plain">{{ t('ai.message.failed') }}</el-tag>
        <el-tag v-if="!isUser && modelName" size="small" effect="plain">{{ modelName }}</el-tag>
      </header>

      <p v-if="notice" class="ai-message__notice">{{ notice }}</p>

      <div v-if="!isUser && reasoning" class="ai-message__reasoning">
        <button type="button" class="reasoning-toggle" :aria-expanded="reasoningOpen" @click="toggleReasoning">
          <el-icon :size="12"><ArrowDown v-if="reasoningOpen" /><ArrowRight v-else /></el-icon>{{ t('ai.thinkingProcess') }}</button>
        <pre
          v-if="reasoningOpen || reasoningTail"
          ref="reasoningRef"
          class="reasoning-content"
          :class="{ 'reasoning-content--tail': reasoningTail }"
          @scroll="onReasoningScroll"
        >{{ reasoning }}</pre>
      </div>

      <div v-if="editing" class="ai-message__editor">
        <el-input v-model="draft" type="textarea" :rows="3" maxlength="8000" show-word-limit />
        <div class="ai-message__editor-actions">
          <el-button size="small" @click="cancelEdit">{{ t('common.cancel') }}</el-button>
          <el-button size="small" type="primary" @click="submitEdit">{{ t('ai.message.saveAndRetry') }}</el-button>
        </div>
      </div>
      <div v-else class="ai-message__bubble">
        <p v-if="showTyping" class="ai-message__typing" :aria-label="t('ai.typing')">
          <span /><span /><span />
        </p>
        <div
          v-else-if="hasContent && message.role === 'ASSISTANT'"
          class="ai-message__content ai-message__markdown"
          @click="onContentClick"
          v-html="answerHtml"
        />
        <p v-else-if="hasContent" class="ai-message__content">{{ message.content }}</p>
        <p v-else-if="isFailed" class="ai-message__empty">{{ t('ai.message.failedHint') }}</p>
        <p v-else-if="isAborted" class="ai-message__empty">{{ t('ai.message.stoppedHint') }}</p>
        <p v-else class="ai-message__empty">{{ t('ai.message.empty') }}</p>

        <div v-if="message.images?.length" class="ai-message__images">
          <img
            v-for="(image, index) in message.images"
            :key="`${message.id}-img-${index}`"
            :src="image"
            :alt="t('ai.attachedImage', { n: index + 1 })"
            class="ai-message__image"
            loading="lazy"
          />
        </div>
      </div>

      <AiSourceList v-if="!isUser && message.sources?.length" :sources="message.sources" :cited="cited" compact />

      <footer v-if="!isUser && !streaming" class="ai-message__actions">
        <el-button v-if="canRegenerate" link size="small" :icon="RefreshRight" @click="emit('regenerate')">{{ t('ai.regenerate') }}</el-button>
      </footer>

      <footer v-if="isUser && !streaming && editable" class="ai-message__actions ai-message__actions--user">
        <el-button link size="small" :icon="EditPen" @click="beginEdit">{{ t('common.edit') }}</el-button>
      </footer>
    </div>
  </article>
</template>

<style scoped lang="scss">
.ai-message {
  display: flex;
  gap: var(--isles-space-3);
  align-items: flex-start;
}

.ai-message--user {
  justify-content: flex-end;
}

.ai-message__avatar {
  margin-top: 2px;
}

.ai-message__main {
  max-width: 86%;
  min-width: 0;
}

.ai-message--user .ai-message__main {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}

.ai-message__head {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  margin-bottom: 4px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.ai-message__author {
  color: var(--isles-text-secondary);
  font-weight: 600;
}

.ai-message__bubble {
  padding: var(--isles-space-3) var(--isles-space-4);
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-lg);
  box-shadow: var(--isles-shadow-sm);
}

.ai-message--user .ai-message__bubble {
  color: var(--isles-text-inverse);
  background: var(--isles-primary);
  border-color: var(--isles-primary);
}

.ai-message__content {
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.7;
}

.ai-message__markdown {
  white-space: normal;
  overflow-wrap: anywhere;
  overflow-x: auto;

  :deep(p), :deep(ul), :deep(ol), :deep(pre), :deep(blockquote) {
    margin: 0.5em 0;
  }

  :deep(ul), :deep(ol) {
    padding-inline-start: 1.5em;
    list-style: revert;
  }

  :deep(pre), :deep(code) {
    background: var(--isles-surface-muted);
    border-radius: var(--isles-radius-sm);
  }

  :deep(pre) {
    padding: var(--isles-space-3);
    white-space: pre;
    overflow-x: auto;
  }

  :deep(blockquote) {
    padding-inline-start: var(--isles-space-3);
    border-inline-start: 3px solid var(--isles-border-strong);
  }

  :deep(a) {
    text-decoration: underline;
    color: var(--isles-primary);
  }

  :deep(a.ai-citation) {
    padding: 0 2px;
    font-size: 0.92em;
    text-decoration: none;
    background: var(--isles-primary-soft);
    border-radius: var(--isles-radius-sm);
    box-decoration-break: clone;
    -webkit-box-decoration-break: clone;

    &:hover {
      text-decoration: underline;
    }
  }

  :deep(.ai-citation__index) {
    margin-inline-start: 2px;
    color: var(--isles-text-muted);
    font-size: 0.75em;
  }

  :deep(td), :deep(th) {
    border: 1px solid var(--isles-border);
    padding: var(--isles-space-1) var(--isles-space-2);
  }

  > :deep(:first-child) { margin-top: 0; }
  > :deep(:last-child) { margin-bottom: 0; }
}

.ai-message__empty {
  color: var(--isles-text-muted);
  font-size: var(--isles-font-sm);
}

.ai-message--user .ai-message__empty {
  color: inherit;
  opacity: 0.8;
}

.ai-message__typing {
  display: flex;
  gap: 4px;
  padding: 4px 0;

  span {
    width: 6px;
    height: 6px;
    background: var(--isles-text-muted);
    border-radius: 50%;
    animation: typing-bounce 1s infinite ease-in-out;

    &:nth-child(2) {
      animation-delay: 0.15s;
    }

    &:nth-child(3) {
      animation-delay: 0.3s;
    }
  }
}

@keyframes typing-bounce {
  0%,
  80%,
  100% {
    opacity: 0.35;
    transform: translateY(0);
  }

  40% {
    opacity: 1;
    transform: translateY(-3px);
  }
}

.ai-message__images {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  margin-top: var(--isles-space-2);
}

.ai-message__image {
  width: 120px;
  height: 120px;
  object-fit: cover;
  border-radius: var(--isles-radius-sm);
  border: 1px solid var(--isles-border);
}

.ai-message__notice {
  padding: var(--isles-space-2) var(--isles-space-3);
  margin-bottom: var(--isles-space-2);
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-xs);
  background: var(--isles-surface-muted);
  border-left: 3px solid var(--isles-warning, #f59f00);
  border-radius: var(--isles-radius-sm);
}

.ai-message__reasoning {
  padding: var(--isles-space-2) var(--isles-space-3);
  margin-bottom: var(--isles-space-2);
  background: var(--isles-surface-muted);
  border: 1px dashed var(--isles-border-strong);
  border-radius: var(--isles-radius-md);
}

.reasoning-toggle {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  background: transparent;
  border: none;
  cursor: pointer;
}

.reasoning-content {
  max-height: 320px;
  margin-top: var(--isles-space-2);
  overflow-y: auto;
  color: var(--isles-text-secondary);
  font-family: inherit;
  font-size: var(--isles-font-xs);
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}

/* 流式思考默认只露最新三行（3 × 1.6em 行高），内容尾随滚动 */
.reasoning-content--tail {
  max-height: calc(3 * 1.6em);
}

.ai-message__editor {
  width: 100%;
  min-width: 320px;
}

.ai-message__editor-actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--isles-space-2);
  margin-top: var(--isles-space-2);
}

.ai-message__actions {
  display: flex;
  gap: var(--isles-space-3);
  align-items: center;
  margin-top: var(--isles-space-1);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.ai-message__actions--user {
  justify-content: flex-end;
}

.ai-message__tokens {
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}
</style>
