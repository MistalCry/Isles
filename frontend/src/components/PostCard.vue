<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { ChatDotRound, Share, Star, StarFilled, View } from '@element-plus/icons-vue'
import { postsApi } from '@/api'
import { useRequireLogin } from '@/composables/useRequireLogin'
import { excerpt, formatCount, formatDateTime, formatRelativeTime, formatReportedCount, sortMedia, viewCountHint } from '@/utils/format'
import type { Comment, Post } from '@/types/models'
import UserAvatar from './UserAvatar.vue'
import AiBadge from './AiBadge.vue'
import UserCardPopover from './UserCardPopover.vue'
import MediaViewer from './MediaViewer.vue'
import QuickCommentSheet from './QuickCommentSheet.vue'
import ShareToDmDialog from './dm/ShareToDmDialog.vue'
import PostReferences from './PostReferences.vue'
import HighlightText from './HighlightText.vue'

const { t } = useI18n()

const props = withDefaults(
  defineProps<{
    post: Post
    showChannel?: boolean
    showBoard?: boolean
    compact?: boolean
    adminMode?: boolean
    /** 搜索关键词高亮（标题/摘要），普通列表不传 */
    highlight?: string
  }>(),
  {
    showChannel: false,
    showBoard: true,
    compact: false,
    adminMode: false,
    highlight: '',
  },
)

const emit = defineEmits<{
  changed: [post: Post]
}>()

const { requireLogin } = useRequireLogin()

const likeCount = ref(props.post.likeCount ?? 0)
const liked = ref(Boolean(props.post.isLiked))
const commentCount = ref(props.post.commentCount ?? 0)
const liking = ref(false)
const commentsOpen = ref(false)
const shareOpen = ref(false)
const coverLoaded = ref(false)
const coverError = ref(false)

function onCoverImg(el: unknown): void {
  // Cached images may finish before the load listener attaches.
  if (el instanceof HTMLImageElement && el.complete && el.naturalWidth > 0) {
    coverLoaded.value = true
  }
}

const authorName = computed(
  () => props.post.author.nickname || (props.post.author.isAgent ? t('ai.chat.assistant') : props.post.author.username) || t('common.islander'),
)
const roleName = computed(
  () => props.post.author.channelRole?.name ?? props.post.author.roles?.[0]?.name ?? '',
)
/** 有封面就只展示封面，媒体区整体不渲染（避免一条多图长文占满一屏） */
const hasCover = computed(() => Boolean(props.post.coverUrl) && !coverError.value)
const totalMedia = computed(() => sortMedia(props.post.media).length)
/** 无封面时最多展示 3 张，其余用「+N」提示 */
const media = computed(() => (hasCover.value ? [] : sortMedia(props.post.media).slice(0, 3)))
const overflowCount = computed(() => Math.max(0, totalMedia.value - media.value.length))
const postPath = computed(() => ({ name: 'post' as const, params: { id: props.post.id } }))
/** 点最高赞评论时直达详情页对应评论（锚点由 CommentItem 的 id 提供） */
const topCommentLink = computed(() => {
  const comment = props.post.topComment
  if (!comment) return postPath.value
  return { name: 'post' as const, params: { id: props.post.id }, hash: `#comment-${comment.id}` }
})
const topCommentAuthor = computed(() => {
  const author = props.post.topComment?.author
  return author ? author.nickname || author.username : ''
})
const topCommentExcerpt = computed(() => {
  const comment = props.post.topComment
  if (!comment) return ''
  const text = comment.content?.trim() || (comment.emoji?.join(' ') ?? '')
  return excerpt(text, 60)
})
const channelPath = computed(() => ({
  name: 'channel' as const,
  params: { id: props.post.channelId },
}))
const channelName = computed(() => props.post.channel?.name ?? t('common.channel'))
/** 有标题时正文只是补充，压到 2 行；无标题的短帖保留 3 行 */
const excerptText = computed(() => excerpt(props.post.content, props.post.title ? 120 : 220))
const editedAtLabel = computed(() => {
  if (!props.post.editedAt) return ''
  const time = formatRelativeTime(props.post.editedAt)
  return time ? t('post.editedAtShort', { time }) : ''
})

watch(
  () => props.post.coverUrl,
  () => {
    coverLoaded.value = false
    coverError.value = false
  },
)
watch(
  () => props.post.likeCount,
  (value) => {
    likeCount.value = value ?? 0
  },
)
watch(
  () => props.post.isLiked,
  (value) => {
    liked.value = Boolean(value)
  },
)
watch(
  () => props.post.commentCount,
  (value) => {
    commentCount.value = value ?? 0
  },
)

async function toggleLike(): Promise<void> {
  if (!requireLogin(t('post.likeLoginRequired'))) return
  if (liking.value) return
  liking.value = true
  try {
    if (liked.value) {
      const result = await postsApi.unlikePost(props.post.id)
      liked.value = false
      likeCount.value = result.likeCount ?? Math.max(0, likeCount.value - 1)
    } else {
      const result = await postsApi.likePost(props.post.id)
      liked.value = true
      likeCount.value = result.likeCount ?? likeCount.value + 1
    }
  } catch {
    // 错误提示由 axios 拦截器统一处理
  } finally {
    liking.value = false
  }
}

function handleCommentCreated(_comment: Comment): void {
  commentCount.value += 1
  emit('changed', props.post)
}

function handleAdminAction(action: string): void {
  ElMessage.info(t('post.adminHint', { action }))
}
</script>

<template>
  <article class="post-card" :class="{ 'post-card--compact': compact }">
    <header v-if="showChannel && post.channel" class="post-card__channel">
      <RouterLink :to="channelPath" class="post-card__channel-link">
        <UserAvatar :src="post.channel?.avatarUrl" :name="channelName" :size="26" square />
        <span>{{ channelName }}</span>
      </RouterLink>
    </header>

    <header class="post-card__author">
      <UserCardPopover :user="post.author" :channel-id="post.channelId">
        <button type="button" class="post-card__author-link" :aria-label="t('post.userCardOf', { name: authorName })">
          <UserAvatar :src="post.author.avatarUrl" :name="authorName" :size="34" />
          <span class="post-card__author-meta">
            <span class="post-card__author-name">
              <strong>{{ authorName }}</strong>
              <AiBadge v-if="post.author.isAgent" kind="agent" />
            </span>
            <small v-if="!post.author.isAgent">@{{ post.author.username }}</small>
          </span>
        </button>
      </UserCardPopover>
      <el-tag v-if="roleName" size="small" effect="plain" type="info">{{ roleName }}</el-tag>
      <span v-if="post.board && showBoard" class="post-card__board">{{ post.board.name }}</span>
      <span class="post-card__time-wrap">
        <time class="post-card__time" :datetime="post.createdAt">
          {{ formatRelativeTime(post.createdAt) }}
        </time>
        <span v-if="editedAtLabel" class="post-card__edited" :title="formatDateTime(post.editedAt)">
          {{ editedAtLabel }}
        </span>
      </span>
    </header>

    <div class="post-card__badges">
      <AiBadge v-if="post.isAiGenerated" />
      <el-tag v-if="post.isPinned" size="small" type="danger" effect="plain">{{ t('post.pinned') }}</el-tag>
      <el-tag v-if="post.isEssence" size="small" type="warning" effect="plain">{{ t('post.essence') }}</el-tag>
    </div>

    <RouterLink
      v-if="hasCover"
      :to="postPath"
      class="post-card__cover"
      :class="{ 'is-loaded': coverLoaded }"
    >
      <img
        :ref="onCoverImg"
        :src="post.coverUrl ?? undefined"
        :alt="post.title || t('post.cover')"
        loading="lazy"
        decoding="async"
        @load="coverLoaded = true"
        @error="coverError = true"
      />
    </RouterLink>

    <RouterLink :to="postPath" class="post-card__content">
      <h2 v-if="post.title" class="post-card__title line-clamp-2"><HighlightText v-if="highlight" :text="post.title" :keyword="highlight" /><template v-else>{{ post.title }}</template></h2>
      <p class="post-card__excerpt" :class="post.title ? 'line-clamp-2' : 'line-clamp-3'"><HighlightText v-if="highlight" :text="excerptText" :keyword="highlight" /><template v-else>{{ excerptText }}</template></p>
    </RouterLink>

    <!-- 整卡进详情：媒体不可点开灯箱，否则点击会被灯箱截走 -->
    <RouterLink
      v-if="!hasCover && media.length > 0"
      :to="postPath"
      class="post-card__media"
      :aria-label="overflowCount > 0 ? t('post.cardMoreMedia', { n: overflowCount }) : undefined"
    >
      <MediaViewer :media="media" :interactive="false" :overflow-count="overflowCount" />
    </RouterLink>

    <PostReferences
      v-if="(post.references?.length ?? 0) > 0 || (post.followUpReferences?.length ?? 0) > 0"
      :references="post.references"
      :follow-up-references="post.followUpReferences"
      compact
    />

    <RouterLink v-if="post.topComment" :to="topCommentLink" class="post-card__top-comment">
      <span class="post-card__top-comment-label">{{ t('post.topComment') }}</span>
      <span class="post-card__top-comment-body">
        <strong v-if="topCommentAuthor">{{ topCommentAuthor }}：</strong>{{ topCommentExcerpt }}
      </span>
      <span class="post-card__top-comment-more">{{ t('post.viewAllComments', { n: post.commentCount }) }}</span>
    </RouterLink>

    <footer class="post-card__footer">
      <button
        type="button"
        class="post-action"
        :class="{ 'is-active': liked }"
        :disabled="liking"
        :aria-pressed="liked"
        :aria-label="t('notifications.like')"
        @click="toggleLike"
      >
        <el-icon :size="16"><StarFilled v-if="liked" /><Star v-else /></el-icon>
        <span>{{ formatCount(likeCount) }}</span>
      </button>

      <button type="button" class="post-action" :aria-label="t('post.commentOpen')" @click="commentsOpen = true">
        <el-icon :size="16"><ChatDotRound /></el-icon>
        <span>{{ formatCount(commentCount) }}</span>
      </button>

      <button type="button" class="post-action" :aria-label="t('dm.chat.sharePost')" @click="shareOpen = true">
        <el-icon :size="16"><Share /></el-icon>
        <span>{{ t('common.share') }}</span>
      </button>

      <span class="post-card__views" :title="viewCountHint(post)">
        <el-icon :size="14"><View /></el-icon>
        {{ formatReportedCount(post.viewCount) }}
      </span>

      <div v-if="adminMode" class="post-card__admin" :aria-label="t('post.adminActions')">
        <button type="button" class="post-action post-action--admin" @click="handleAdminAction(t('post.pinned'))">{{ t('post.pinned') }}</button>
        <button type="button" class="post-action post-action--admin" @click="handleAdminAction(t('post.essence'))">{{ t('post.feature') }}</button>
        <button type="button" class="post-action post-action--admin" @click="handleAdminAction(t('common.delete'))">{{ t('common.delete') }}</button>
      </div>
    </footer>

    <QuickCommentSheet
      v-model="commentsOpen"
      :post="post"
      :comment-count="commentCount"
      :can-comment="post.channel?.isJoined !== false"
      @created="handleCommentCreated"
    />

    <ShareToDmDialog v-model="shareOpen" :post="post" />
  </article>
</template>

<style scoped lang="scss">
.post-card {
  padding: var(--isles-space-5);
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-lg);
  box-shadow: var(--isles-shadow-sm);
  transition: border-color 0.15s ease;

  &:hover {
    border-color: var(--isles-border-strong);
  }
}

.post-card__channel {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  margin-bottom: var(--isles-space-3);
}

.post-card__channel-link {
  display: inline-flex;
  gap: var(--isles-space-2);
  align-items: center;
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
  font-weight: 600;

  &:hover {
    color: var(--isles-primary);
  }
}

.post-card__author {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  margin-bottom: var(--isles-space-3);
}

.post-card__author-link {
  display: inline-flex;
  gap: var(--isles-space-2);
  align-items: center;
  padding: 0;
  background: transparent;
  border: none;
  border-radius: var(--isles-radius-md);
  cursor: pointer;
}

.post-card__author-name {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  min-width: 0;
}

.post-card__author-meta {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.3;

  strong {
    font-size: var(--isles-font-sm);
  }

  small {
    color: var(--isles-text-muted);
    font-size: var(--isles-font-xs);
  }
}

.post-card__board {
  padding: 1px 8px;
  color: var(--isles-primary);
  font-size: var(--isles-font-xs);
  background: var(--isles-primary-soft);
  border-radius: var(--isles-radius-pill);
}

.post-card__time-wrap {
  display: inline-flex;
  flex-direction: column;
  gap: 2px;
  align-items: flex-end;
  margin-left: auto;
}

.post-card__time {
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-card__edited {
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-xs);
}

.post-card__badges {
  display: flex;
  gap: var(--isles-space-2);
  margin-bottom: var(--isles-space-2);

  &:empty {
    display: none;
  }
}

.post-card__content {
  display: block;
  color: inherit;
}

.post-card__top-comment {
  display: flex;
  gap: var(--isles-space-2);
  align-items: baseline;
  margin-top: var(--isles-space-2);
  padding: var(--isles-space-2) var(--isles-space-3);
  font-size: var(--isles-font-sm);
  color: var(--isles-text-secondary);
  background: var(--isles-surface-muted);
  border-radius: var(--isles-radius-md);

  &:hover {
    background: var(--isles-hover);
  }
}

.post-card__top-comment-label {
  flex: none;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-card__top-comment-body {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;

  strong {
    color: var(--isles-text);
  }
}

.post-card__top-comment-more {
  flex: none;
  color: var(--isles-primary);
  font-size: var(--isles-font-xs);
}

.post-card__media {
  display: block;
  margin-top: var(--isles-space-2);
}

.post-card__cover {
  display: block;
  margin: var(--isles-space-2) 0 var(--isles-space-1);
  overflow: hidden;
  background: var(--isles-hover);
  border-radius: var(--isles-radius-md);
  aspect-ratio: 16 / 9;
  /* Full-width 16:9 reaches ~580px and pushes the title below the fold; cap it. */
  max-height: 320px;

  img {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
    opacity: 0;
    transition: opacity 0.25s ease;
  }

  &.is-loaded img {
    opacity: 1;
  }
}

.post-card__title {
  font-size: var(--isles-font-md);
  font-weight: 600;
  line-height: var(--isles-line-tight);

  &:hover {
    color: var(--isles-primary);
  }
}

.post-card__excerpt {
  margin-top: var(--isles-space-1);
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
  line-height: var(--isles-line-base);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.post-card__footer {
  display: flex;
  align-items: center;
  gap: var(--isles-space-5);
  margin-top: var(--isles-space-4);
  padding-top: var(--isles-space-3);
  border-top: 1px solid var(--isles-border);
}

.post-action {
  display: inline-flex;
  gap: var(--isles-space-1);
  align-items: center;
  padding: 4px 6px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  background: transparent;
  border: none;
  border-radius: var(--isles-radius-sm);
  cursor: pointer;
  transition:
    color 0.15s ease,
    background 0.15s ease;

  &:hover {
    color: var(--isles-primary);
    background: var(--isles-hover);
  }

  &.is-active {
    color: var(--isles-accent-strong);
  }

  &:disabled {
    cursor: not-allowed;
    opacity: 0.6;
  }
}

.post-action--admin {
  color: var(--isles-text-secondary);
}

.post-card__views {
  display: inline-flex;
  gap: var(--isles-space-1);
  align-items: center;
  margin-left: auto;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-card__admin {
  display: flex;
  gap: var(--isles-space-1);
  padding-left: var(--isles-space-3);
  border-left: 1px solid var(--isles-border);
}

@media (max-width: 767px) {
  .post-card {
    padding: var(--isles-space-4);
  }

  .post-card__cover {
    max-height: 220px;
  }

  .post-card__footer {
    gap: var(--isles-space-3);
  }

  .post-card__admin {
    flex-wrap: wrap;
    padding-left: 0;
    border-left: none;
  }
}

.post-card--compact {
  padding: 12px 16px;

  .post-card__author { margin-bottom: 6px; }
  .post-card__badges { margin-bottom: 4px; }
  .post-card__badges:empty { display: none; }
  .post-card__cover {
    float: right;
    width: 25%;
    margin: 0 0 6px 12px;
  }
  .post-card__media { width: min(100%, 340px); }
  .post-card__media :deep(.media-viewer--single) { width: 42%; }
  .post-card__media :deep(.media-viewer__image) { max-height: 112px; }
  .post-card__footer, .post-card__top-comment { clear: both; }
  .post-card__footer {
    margin-top: 8px;
    padding-top: 6px;
    gap: clamp(8px, 3vw, 20px);
  }
  .post-card__top-comment { padding: 5px 8px; }
}
</style>
