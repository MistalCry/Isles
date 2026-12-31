<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, ArrowRight, ChatDotRound, EditPen, Share, Star, StarFilled, View } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { useMediaBatch } from '@/composables/useMediaBatch'
import { channelsApi, postsApi } from '@/api'
import { AppError, resolveErrorMessage } from '@/api/client'
import { useRequireLogin } from '@/composables/useRequireLogin'
import { useAuthStore } from '@/stores/auth'
import { useAdminAccess } from '@/composables/useAdminAccess'
import type { PostEditHistoryEntry } from '@/api/posts'
import { formatCount, formatDateTime, formatReportedCount, sortMedia, viewCountHint } from '@/utils/format'
import { renderContent } from '@/utils/sanitize'
import type { Comment, MediaItem, Post, PostReference, UpdatePostPayload } from '@/types/models'
import { MAX_MEDIA_COUNT, MEDIA_ACCEPT } from '@/constants/app'
import { toReferenceIds } from '@/utils/postReferences'
import UserAvatar from '@/components/UserAvatar.vue'
import UserCardPopover from '@/components/UserCardPopover.vue'
import MediaViewer from '@/components/MediaViewer.vue'
import CommentSection from '@/components/CommentSection.vue'
import RichTextEditor from '@/components/RichTextEditor.vue'
import ReportDialog from '@/components/ReportDialog.vue'
import ShareToDmDialog from '@/components/dm/ShareToDmDialog.vue'
import AiBadge from '@/components/AiBadge.vue'
import ImageCropUpload from '@/components/media/ImageCropUpload.vue'
import LoadingState from '@/components/LoadingState.vue'
import ErrorState from '@/components/ErrorState.vue'
import PostReferences from '@/components/PostReferences.vue'
import PostReferencePicker from '@/components/PostReferencePicker.vue'

const { t, te } = useI18n()
function tx(key: string, fallback: string): string {
  return te(key) ? t(key) : fallback
}

const route = useRoute()
const router = useRouter()
const { requireLogin } = useRequireLogin()

const post = ref<Post | null>(null)
const loading = ref(true)
const errorMessage = ref('')
const errorStatus = ref(0)
const reportOpen = ref(false)
const shareOpen = ref(false)
const editOpen = ref(false)
const editSaving = ref(false)
const editError = ref('')
const editReferencesTouched = ref(false)
const editBaseVersion = ref<number | null>(null)
const editConflict = ref(false)
const conflictLoading = ref(false)
const conflictError = ref('')
const latestPost = ref<Post | null>(null)
const historyOpen = ref(false)
const historyLoading = ref(false)
const historyError = ref('')
const editHistory = ref<PostEditHistoryEntry[]>([])
const coverError = ref(false)
watch(
  () => post.value?.coverUrl,
  () => {
    coverError.value = false
  },
)
const auth = useAuthStore()
const adminAccess = useAdminAccess()
const editForm = reactive({
  title: '',
  content: '',
  coverUrl: '' as string,
  media: [] as MediaItem[],
  references: [] as PostReference[],
})
const editReferences = computed({
  get: () => editForm.references,
  set: (value: PostReference[]) => {
    editForm.references = value
    editReferencesTouched.value = true
  },
})
/** 编辑弹窗里新增媒体用的文件选择器 */
const editMediaInput = ref<HTMLInputElement>()
const editorBusy = ref(false)
const coverBusy = ref(false)
const editCount = computed(() => editForm.media.length + (isRichText.value ? (editForm.content.match(/<(?:img|video)\b/gi)?.length ?? 0) : 0))
const { uploading: editMediaUploading, pending, handleFiles: handleEditMediaPick, resetUploads, failedUpload, retryUpload } = useMediaBatch(
  () => editCount.value, item => editForm.media.push(item), () => editSaving.value || editorBusy.value,
)
const editBusy = computed(() => pending.value || editorBusy.value || coverBusy.value || editSaving.value)
watch(editOpen, open => {
  if (open) return
  resetUploads()
  editorBusy.value = false
  coverBusy.value = false
  editError.value = ''
  editConflict.value = false
  conflictError.value = ''
  conflictLoading.value = false
  latestPost.value = null
})
/** null = 未知（不阻塞交互，由后端兜底）；false = 确认未加入频道 */
const joined = ref<boolean | null>(null)
const commentsRef = ref<HTMLElement | null>(null)

const liked = ref(false)
const likeCount = ref(0)
const commentCount = ref(0)
const liking = ref(false)

const authorName = computed(() => {
  const author = post.value?.author
  return author ? author.nickname || author.username || t('common.islander') : t('common.islander')
})
const roleName = computed(
  () => post.value?.author.channelRole?.name ?? post.value?.author.roles?.[0]?.name ?? '',
)
const channelName = computed(() => post.value?.channel?.name ?? t('common.channel'))
const safeHtml = computed(() =>
  post.value ? renderContent(post.value.content, post.value.contentFormat) : '',
)
const media = computed(() => sortMedia(post.value?.media))
const editedAtLabel = computed(() => {
  const editedAt = post.value?.editedAt
  if (!editedAt) return ''
  const time = formatDateTime(editedAt)
  return time ? t('post.detail.editedAt', { time }) : ''
})
const latestPostHtml = computed(() =>
  latestPost.value ? renderContent(latestPost.value.content, latestPost.value.contentFormat) : '',
)

async function loadMembership(channelId: string): Promise<void> {
  try {
    const channel = await channelsApi.getChannel(channelId)
    joined.value = Boolean(channel.isJoined ?? channel.joined)
  } catch {
    joined.value = null
  }
}

const canComment = computed(() => joined.value !== false)
const isAuthor = computed(() => Boolean(post.value && auth.currentUser?.id === post.value.author.id))
const isHiddenOwn = computed(
  () => isAuthor.value && (post.value?.status ?? '').toUpperCase() === 'HIDDEN',
)
const reviewSubmitting = ref(false)

async function requestReview(): Promise<void> {
  if (!post.value || reviewSubmitting.value) return
  reviewSubmitting.value = true
  try {
    await postsApi.requestPostReview(post.value.id)
    ElMessage.success(tx('myPosts.reviewSubmitted', 'Review request submitted'))
    post.value = await postsApi.getPost(post.value.id)
  } catch (cause) {
    ElMessage.error(resolveErrorMessage(cause, tx('myPosts.reviewFailed', 'Failed to submit review request')))
  } finally {
    reviewSubmitting.value = false
  }
}
const isRichText = computed(() => post.value?.contentFormat === 'HTML')
/** 编辑历史仅作者本人或平台管理员可看（后端同样校验，前端只控制入口显隐） */
const canViewEditHistory = computed(() => isAuthor.value || adminAccess.isAdmin.value)

// 非作者的登录用户需要探测一次平台管理员身份，决定是否显示历史入口；
// 作者本人无需探测，游客不探测（useAdminAccess 内部有缓存，重复调用无副作用）
watch(
  [post, isAuthor, () => auth.isAuthenticated],
  () => {
    if (post.value && auth.isAuthenticated && !isAuthor.value) void adminAccess.ensure()
  },
  { immediate: true },
)

function editTypeLabel(editType: PostEditHistoryEntry['editType']): string {
  if (editType === 'AI_FOLLOW_UP') return t('post.detail.editTypeAiFollowUp')
  if (editType === 'ADMIN') return t('post.detail.editTypeAdmin')
  return t('post.detail.editTypeAuthor')
}

function editTypeTagType(editType: PostEditHistoryEntry['editType']): 'info' | 'warning' | 'danger' {
  if (editType === 'AI_FOLLOW_UP') return 'warning'
  if (editType === 'ADMIN') return 'danger'
  return 'info'
}

/** 历史正文按快照自己的 contentFormat 渲染（可能与现帖不同，缺失时回退现帖格式），走同一 renderContent 净化管线（DOMPurify 白名单） */
function historyContentHtml(entry: PostEditHistoryEntry): string {
  return renderContent(entry.content, entry.contentFormat ?? post.value?.contentFormat)
}

async function openEditHistory(): Promise<void> {
  if (!post.value || !canViewEditHistory.value || historyLoading.value) return
  historyOpen.value = true
  historyLoading.value = true
  historyError.value = ''
  try {
    editHistory.value = await postsApi.getEditHistory(post.value.id)
  } catch (err) {
    // 403/404 按无历史降级展示，不弹全局错误；其余错误在抽屉内联提示
    const status = err instanceof AppError ? err.status : 0
    if (status === 403 || status === 404) {
      editHistory.value = []
    } else {
      historyError.value = t('post.detail.editHistoryLoadFailed')
    }
  } finally {
    historyLoading.value = false
  }
}

function openEdit(): void {
  if (!post.value) return
  editForm.title = post.value.title ?? ''
  editForm.content = post.value.content ?? ''
  editForm.coverUrl = post.value.coverUrl ?? ''
  editForm.references = (post.value.references ?? []).map((item) => ({ ...item }))
  editReferencesTouched.value = false
  editBaseVersion.value = typeof post.value.contentVersion === 'number' ? post.value.contentVersion : null
  editError.value = ''
  editConflict.value = false
  conflictError.value = ''
  conflictLoading.value = false
  latestPost.value = null
  // 复制一份，避免直接改到已渲染的 post 数据（取消编辑时应还原）
  editForm.media = sortMedia(post.value.media).map((item) => ({ ...item }))
  editOpen.value = true
}

function removeEditMedia(index: number): void {
  editForm.media.splice(index, 1)
}

/** 调整顺序：封面/媒体顺序即前台展示顺序 */
function moveEditMedia(index: number, delta: number): void {
  const target = index + delta
  if (target < 0 || target >= editForm.media.length) return
  const next = [...editForm.media]
  const [item] = next.splice(index, 1)
  next.splice(target, 0, item)
  editForm.media = next
}

function triggerEditMediaPick(): void {
  editMediaInput.value?.click()
}

async function saveEdit(): Promise<void> {
  if (!post.value || editBusy.value) return
  if (editCount.value > MAX_MEDIA_COUNT) {
    ElMessage.warning(t('comment.mediaLimit', { n: MAX_MEDIA_COUNT }))
    return
  }
  const plain = editForm.content.replace(/<[^>]*>/g, '').replace(/&nbsp;/g, ' ').trim()
  if (!plain) {
    ElMessage.warning(t('post.detail.emptyContent'))
    return
  }
  editSaving.value = true
  editError.value = ''
  editConflict.value = false
  conflictError.value = ''
  const targetId = post.value.id
  try {
    const payload: UpdatePostPayload = {
      title: editForm.title.trim(),
      content: editForm.content,
      contentFormat: isRichText.value ? 'HTML' : 'PLAIN',
      // 空串表示清除封面（后端把 null 视为「不修改」）
      coverUrl: editForm.coverUrl ? editForm.coverUrl : '',
      media: editForm.media,
    }
    if (editBaseVersion.value !== null) {
      payload.contentVersion = editBaseVersion.value
    }
    // 只有用户实际增删了引用才提交 referencePostIds；未改动时省略以保留原引用
    if (editReferencesTouched.value) {
      payload.referencePostIds = toReferenceIds(editForm.references)
    }
    const updated = await postsApi.updatePost(targetId, payload)
    post.value = updated
    editBaseVersion.value = typeof updated.contentVersion === 'number' ? updated.contentVersion : null
    liked.value = Boolean(updated.isLiked)
    likeCount.value = updated.likeCount ?? likeCount.value
    commentCount.value = updated.commentCount ?? commentCount.value
    editOpen.value = false
    if (route.query.edit === '1') {
      const query = { ...route.query }
      delete query.edit
      void router.replace({ name: 'post', params: { id: updated.id || targetId }, query, hash: route.hash })
    }
    ElMessage.success(t('post.detail.updated'))
  } catch (err) {
    const status = err instanceof AppError ? err.status : 0
    const conflict = status === 409 || (err instanceof AppError && err.code === 'CONFLICT')
    if (conflict) {
      // 409：保留用户草稿与当前编辑状态，不自动重试，也不自动覆盖
      editConflict.value = true
      latestPost.value = null
      editError.value = ''
    } else if (status === 403) {
      editError.value = t('post.detail.editForbidden')
    } else if (status === 404) {
      editError.value = t('post.detail.notFound')
    } else {
      editError.value = resolveErrorMessage(err, t('post.detail.editFailed'))
    }
  } finally {
    editSaving.value = false
  }
}

/** 409 后按用户主动操作读取最新内容，仅用于对照，不改动草稿 */
async function loadLatestForConflict(): Promise<void> {
  const targetId = post.value?.id
  if (!targetId || conflictLoading.value) return
  conflictLoading.value = true
  conflictError.value = ''
  try {
    latestPost.value = await postsApi.getPost(targetId)
  } catch (err) {
    conflictError.value = resolveErrorMessage(err, t('post.detail.loadFailed'))
  } finally {
    conflictLoading.value = false
  }
}

/** 用户明确选择「载入最新内容」时才替换草稿并更新基准版本 */
function applyLatestFromConflict(): void {
  const latest = latestPost.value
  if (!latest) return
  editForm.title = latest.title ?? ''
  editForm.content = latest.content ?? ''
  editForm.coverUrl = latest.coverUrl ?? ''
  editForm.media = sortMedia(latest.media).map((item) => ({ ...item }))
  editForm.references = (latest.references ?? []).map((item) => ({ ...item }))
  editReferencesTouched.value = false
  editBaseVersion.value = typeof latest.contentVersion === 'number' ? latest.contentVersion : null
  post.value = latest
  liked.value = Boolean(latest.isLiked)
  likeCount.value = latest.likeCount ?? likeCount.value
  commentCount.value = latest.commentCount ?? commentCount.value
  editConflict.value = false
  latestPost.value = null
  conflictError.value = ''
}

async function loadPost(): Promise<void> {
  const id = String(route.params.id ?? '')
  if (!id) return
  loading.value = true
  errorMessage.value = ''
  errorStatus.value = 0
  historyOpen.value = false
  editHistory.value = []
  historyError.value = ''
  try {
    const data = await postsApi.getPost(id)
    post.value = data
    liked.value = Boolean(data.isLiked)
    likeCount.value = data.likeCount ?? 0
    commentCount.value = data.commentCount ?? 0
    void loadMembership(data.channelId)
    highlightTargetComment()
  } catch (err) {
    post.value = null
    const status = err instanceof AppError ? err.status : 0
    errorStatus.value = status
    errorMessage.value = status === 404 ? t('post.detail.notFound') : resolveErrorMessage(err, t('post.detail.loadFailed'))
  } finally {
    loading.value = false
  }
}

/**
 * 定位到指定评论（FR-NTF-03）：
 * - 通知跳转带 `?commentId=`
 * - 卡片「最高赞评论」带 `#comment-<id>`
 */
function highlightTargetComment(): void {
  const hashId = route.hash.startsWith('#comment-') ? route.hash.slice('#comment-'.length) : ''
  const commentId = String(route.query.commentId ?? '') || hashId
  if (!commentId) return
  let attempts = 0
  const tryLocate = (): void => {
    const target = document.querySelector(`[data-comment-id="${commentId}"]`)
    if (target instanceof HTMLElement) {
      commentsRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
      target.scrollIntoView({ behavior: 'smooth', block: 'center' })
      target.classList.add('comment-highlight')
      window.setTimeout(() => target.classList.remove('comment-highlight'), 2400)
      return
    }
    attempts += 1
    if (attempts < 10) window.setTimeout(tryLocate, 400)
  }
  window.setTimeout(tryLocate, 400)
}

onMounted(() => {
  void loadPost().then(() => {
    // 从「我的帖子」点编辑进来（/posts/{id}?edit=1）：加载完直接打开编辑弹窗
    if (route.query.edit === '1' && isAuthor.value) openEdit()
  })
})

watch(
  () => route.params.id,
  () => {
    void loadPost()
  },
)

watch(
  () => route.query.edit,
  (edit) => {
    if (edit === '1' && isAuthor.value) openEdit()
  },
)

async function toggleLike(): Promise<void> {
  if (!post.value) return
  if (!requireLogin(t('post.likeLoginRequired'))) return
  if (liking.value) return
  liking.value = true
  try {
    if (liked.value) {
      const result = await postsApi.unlikePost(post.value.id)
      liked.value = false
      likeCount.value = result.likeCount ?? Math.max(0, likeCount.value - 1)
    } else {
      const result = await postsApi.likePost(post.value.id)
      liked.value = true
      likeCount.value = result.likeCount ?? likeCount.value + 1
    }
  } catch {
    // 错误提示由 axios 拦截器统一处理
  } finally {
    liking.value = false
  }
}

function handleCommentCreated(): void {
  commentCount.value += 1
}

/** 删除评论后同步计数（含被删评论的楼中楼数量） */
function handleCommentDeleted(comment: Comment): void {
  commentCount.value = Math.max(0, commentCount.value - 1 - (comment.replies?.length ?? 0))
  if (post.value) {
    post.value.commentCount = commentCount.value
  }
}

function openReport(): void {
  if (!requireLogin(t('post.detail.reportLoginRequired'))) return
  reportOpen.value = true
}

function scrollToComments(): void {
  commentsRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function goBack(): void {
  if (window.history.length > 1) {
    router.back()
  } else {
    void router.push('/feed')
  }
}
</script>

<template>
  <div class="page post-detail-page">
    <div class="post-detail-page__topbar">
      <el-button text :icon="ArrowLeft" @click="goBack">{{ t('common.back') }}</el-button>
    </div>

    <LoadingState v-if="loading" :rows="6" :tip="t('common.loadingPosts')" />

    <ErrorState
      v-else-if="errorMessage"
      :message="errorMessage"
      :retry-text="t('post.detail.reload')"
      @retry="loadPost"
    >
      <template #action>
        <el-button @click="$router.push('/feed')">{{ t('channel.page.backToFeed') }}</el-button>
      </template>
    </ErrorState>

    <template v-else-if="post">
      <div v-if="isHiddenOwn" class="post-detail__hidden-banner" role="alert">
        <div class="post-detail__hidden-text">
          <strong>{{ tx('post.detail.hiddenTitle', 'This post is hidden') }}</strong>
          <span v-if="post.moderationReason">
            {{ tx('myPosts.moderationReason', 'Reason') }}：{{ post.moderationReason }}
          </span>
          <span v-if="post.reviewStatus === 'PENDING'">
            {{ tx('myPosts.reviewPendingHint', 'A review request is pending.') }}
          </span>
          <span v-else-if="post.reviewStatus === 'REJECTED' && !post.canRequestReview">
            {{ tx('myPosts.reviewEditFirst', 'Edit the post before requesting another review.') }}
          </span>
          <span v-else>{{ tx('post.detail.hiddenHint', 'Edit it, then request a second review.') }}</span>
        </div>
        <el-button
          type="primary"
          size="small"
          :loading="reviewSubmitting"
          :disabled="!post.canRequestReview"
          @click="requestReview"
        >
          {{ tx('myPosts.requestReview', 'Request review') }}
        </el-button>
      </div>
      <article class="post-detail isles-card">
        <header class="post-detail__head">
          <div class="post-detail__author-wrap">
            <UserCardPopover :user="post.author" :channel-id="post.channelId">
              <button type="button" class="post-detail__author" :aria-label="t('post.userCardOf', { name: authorName })">
                <UserAvatar :src="post.author.avatarUrl" :name="authorName" :size="42" />
                <span class="post-detail__author-name">
                  <strong>{{ authorName }}</strong>
                  <AiBadge v-if="post.author.isAgent" kind="agent" size="md" />
                </span>
              </button>
            </UserCardPopover>
            <small class="post-detail__author-sub">
              <time :datetime="post.createdAt">{{ formatDateTime(post.createdAt) }}</time>
              <template v-if="editedAtLabel">
                ·
                <button
                  v-if="canViewEditHistory"
                  type="button"
                  class="post-detail__edited post-detail__edited--link"
                  @click="openEditHistory"
                >
                  {{ editedAtLabel }}
                </button>
                <span v-else class="post-detail__edited">{{ editedAtLabel }}</span>
              </template>
              <span v-if="post.channel"> · {{ channelName }}</span>
            </small>
          </div>

          <el-tag v-if="roleName" size="small" effect="plain" type="info">{{ roleName }}</el-tag>
          <el-tag v-if="post.isPinned" size="small" type="danger" effect="plain">{{ t('post.pinned') }}</el-tag>
          <el-tag v-if="post.isEssence" size="small" type="warning" effect="plain">{{ t('post.essence') }}</el-tag>

          <div class="post-detail__head-actions">
            <el-button v-if="isAuthor" text size="small" :icon="EditPen" @click="openEdit">{{ t('common.edit') }}</el-button>
            <el-button text size="small" @click="openReport">{{ t('post.detail.report') }}</el-button>
          </div>
        </header>

        <div v-if="post.title" class="post-detail__title-row">
          <h1 class="post-detail__title">{{ post.title }}</h1>
          <AiBadge v-if="post.isAiGenerated" size="md" />
        </div>

        <div class="post-detail__meta">
          <RouterLink :to="{ name: 'channel', params: { id: post.channelId } }" class="link">
            {{ channelName }}
          </RouterLink>
          <span v-if="post.board">{{ t('post.detail.board', { name: post.board.name }) }}</span>
          <span class="post-detail__views" :title="viewCountHint(post)">
            <el-icon :size="14"><View /></el-icon>
            {{ t('post.detail.views', { n: formatReportedCount(post.viewCount) }) }}
          </span>
        </div>

        <!-- 正文可能为 HTML：renderContent 内部已通过 DOMPurify 白名单净化 -->
        <el-image
          v-if="post.coverUrl && !coverError"
          class="post-detail__cover"
          :src="post.coverUrl"
          :preview-src-list="[post.coverUrl]"
          :initial-index="0"
          fit="cover"
          preview-teleported
          hide-on-click-modal
          :alt="post.title || t('post.cover')"
          @error="coverError = true"
        >
          <template #placeholder>
            <div class="post-detail__cover-placeholder" aria-hidden="true" />
          </template>
          <template #error>
            <div class="post-detail__cover-placeholder" aria-hidden="true" />
          </template>
        </el-image>

        <div class="post-detail__content" v-html="safeHtml" />

        <MediaViewer :media="media" />

        <PostReferences
          :references="post.references"
          :follow-up-references="post.followUpReferences"
        />

        <footer class="post-detail__actions">
          <button
            type="button"
            class="detail-action"
            :class="{ 'is-active': liked }"
            :disabled="liking"
            :aria-pressed="liked"
            @click="toggleLike"
          >
            <el-icon :size="18"><StarFilled v-if="liked" /><Star v-else /></el-icon>
            <span>{{ t('post.detail.likes', { n: formatCount(likeCount) }) }}</span>
          </button>
          <button type="button" class="detail-action" @click="scrollToComments">
            <el-icon :size="18"><ChatDotRound /></el-icon>
            <span>{{ t('post.detail.comments', { n: formatCount(commentCount) }) }}</span>
          </button>
          <button type="button" class="detail-action" @click="shareOpen = true">
            <el-icon :size="18"><Share /></el-icon>
            <span>{{ t('dm.chat.sharePost') }}</span>
          </button>
          <span class="detail-action detail-action--static" :title="viewCountHint(post)">
            <el-icon :size="16"><View /></el-icon>
            <span>{{ formatReportedCount(post.viewCount) }}</span>
          </span>
        </footer>
      </article>

      <section ref="commentsRef" class="post-detail__comments isles-card">
        <p v-if="isHiddenOwn" class="post-detail__hidden-comments" role="status">
          {{ tx('post.detail.hiddenComments', 'Comments are not visible while this post is taken down.') }}
        </p>
        <CommentSection
          v-else
          :post-id="post.id"
          :post-author-id="post.author.id"
          :channel-id="post.channelId"
          :comment-count="commentCount"
          :can-comment="canComment"
          @created="handleCommentCreated"
          @deleted="handleCommentDeleted"
        />
      </section>

      <el-dialog
        v-model="editOpen"
        destroy-on-close
        :title="t('post.detail.edit')"
        width="min(720px, 96vw)"
        top="5vh"
        append-to-body
        class="post-edit-dialog"
      >
        <el-alert
          v-if="editError"
          :title="editError"
          type="error"
          :closable="false"
          show-icon
          class="post-detail__edit-error"
        />
        <div v-if="editConflict" class="post-detail__edit-conflict" role="alert">
          <strong class="post-detail__edit-conflict-title">{{ t('post.detail.editConflictTitle') }}</strong>
          <p class="post-detail__edit-conflict-hint">{{ t('post.detail.editConflictHint') }}</p>
          <div class="post-detail__edit-conflict-actions">
            <el-button size="small" :loading="conflictLoading" @click="loadLatestForConflict">
              {{ t('post.detail.viewLatest') }}
            </el-button>
            <el-button v-if="latestPost" size="small" type="primary" @click="applyLatestFromConflict">
              {{ t('post.detail.loadLatest') }}
            </el-button>
          </div>
          <p v-if="conflictError" class="post-detail__edit-conflict-error">{{ conflictError }}</p>
          <div v-if="latestPost" class="post-detail__edit-latest">
            <strong>{{ t('post.detail.latestContent') }}</strong>
            <p v-if="latestPost.title" class="post-detail__edit-latest-title">{{ latestPost.title }}</p>
            <div class="post-detail__edit-latest-body" v-html="latestPostHtml" />
            <p v-if="latestPost.editedAt" class="muted">
              {{ t('post.detail.editedAt', { time: formatDateTime(latestPost.editedAt) }) }}
            </p>
          </div>
        </div>
        <el-input v-model="editForm.title" maxlength="200" show-word-limit :placeholder="t('common.optionalTitle')" />

        <section class="post-detail__edit-section">
          <h4 class="post-detail__edit-label">{{ t('post.edit.cover') }}</h4>
          <div class="post-detail__edit-cover">
            <ImageCropUpload
              v-model="editForm.coverUrl"
              :aspect-ratio="16 / 9"
              :max-output-width="0"
              shape="rect"
              :label="t('post.edit.cover')"
              :hint="t('post.edit.coverHint')"
              :box-width="320"
              @busy="coverBusy = $event"
            />
            <el-button v-if="editForm.coverUrl" link type="danger" @click="editForm.coverUrl = ''">
              {{ t('post.edit.removeCover') }}
            </el-button>
          </div>
        </section>

        <div class="post-detail__edit-body">
          <RichTextEditor
            v-if="isRichText"
            v-model="editForm.content"
            :attachment-count="editForm.media.length"
            :disabled="pending || editSaving"
            :min-height="240"
            @busy="editorBusy = $event"
          />
          <el-input v-else v-model="editForm.content" type="textarea" :rows="8" maxlength="5000" show-word-limit />
        </div>

        <section class="post-detail__edit-section">
          <h4 class="post-detail__edit-label">
            {{ t('post.edit.media') }}
            <span class="muted">{{ t('post.edit.mediaHint', { n: MAX_MEDIA_COUNT }) }}</span>
          </h4>

          <div class="post-detail__edit-media">
            <div v-for="(item, index) in editForm.media" :key="`${item.url}-${index}`" class="edit-media-item">
              <img v-if="item.type === 'IMAGE'" :src="item.thumbUrl || item.url" :alt="item.url" />
              <video v-else :src="item.url" muted playsinline preload="metadata" />
              <div class="edit-media-item__tools">
                <button type="button" :aria-label="t('post.edit.moveLeft')" :disabled="index === 0" @click="moveEditMedia(index, -1)">
                  <el-icon :size="12"><ArrowLeft /></el-icon>
                </button>
                <button
                  type="button"
                  :aria-label="t('post.edit.moveRight')"
                  :disabled="index === editForm.media.length - 1"
                  @click="moveEditMedia(index, 1)"
                >
                  <el-icon :size="12"><ArrowRight /></el-icon>
                </button>
                <button type="button" class="edit-media-item__remove" :aria-label="t('common.remove')" @click="removeEditMedia(index)">
                  ×
                </button>
              </div>
            </div>

            <button
              v-if="editCount < MAX_MEDIA_COUNT"
              type="button"
              class="edit-media-add"
              :disabled="editBusy"
              @click="triggerEditMediaPick"
            >
              <span>{{ editMediaUploading ? t('post.edit.uploading') : t('post.edit.addMedia') }}</span>
            </button>
          </div>

          <input
            ref="editMediaInput"
            type="file"
            :accept="MEDIA_ACCEPT"
            multiple
            class="visually-hidden"
            @change="handleEditMediaPick"
          />
        </section>

        <section class="post-detail__edit-section">
          <h4 class="post-detail__edit-label">{{ t('post.references.title') }}</h4>
          <PostReferencePicker
            v-model="editReferences"
            :channel-id="post.channelId"
            :exclude-post-id="post.id"
            :disabled="editSaving"
          />
        </section>

        <template #footer>
          <template v-if="failedUpload">
            <el-button @click="retryUpload">{{ t('media.uploadRetry') }}</el-button>
            <el-button @click="resetUploads">{{ t('media.discardPending') }}</el-button>
          </template>
          <el-button @click="editOpen = false">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" :loading="editSaving" :disabled="editBusy" @click="saveEdit">{{ t('common.save') }}</el-button>
        </template>
      </el-dialog>

      <el-drawer
        v-model="historyOpen"
        destroy-on-close
        :title="t('post.detail.editHistory')"
        size="min(560px, 96vw)"
        append-to-body
        class="post-history-drawer"
      >
        <div v-if="historyOpen" v-loading="historyLoading" class="post-detail__history">
          <el-alert
            v-if="historyError"
            :title="historyError"
            type="error"
            :closable="false"
            show-icon
          />
          <p v-else-if="!historyLoading && editHistory.length === 0" class="muted">
            {{ t('post.detail.editHistoryEmpty') }}
          </p>
          <article
            v-for="entry in editHistory"
            :key="`${entry.version}-${entry.createdAt}`"
            class="post-detail__history-item"
          >
            <header class="post-detail__history-head">
              <el-tag size="small" effect="plain" :type="editTypeTagType(entry.editType)">
                {{ editTypeLabel(entry.editType) }}
              </el-tag>
              <span>{{ t('post.detail.editHistoryVersion', { n: entry.version }) }}</span>
              <span>{{ entry.editorName }}</span>
              <time :datetime="entry.createdAt">{{ formatDateTime(entry.createdAt) }}</time>
            </header>
            <h4 v-if="entry.title" class="post-detail__history-title">{{ entry.title }}</h4>
            <!-- 历史正文按快照 contentFormat 渲染：renderContent 内部已通过 DOMPurify 白名单净化 -->
            <div class="post-detail__history-body" v-html="historyContentHtml(entry)" />
          </article>
        </div>
      </el-drawer>

      <ReportDialog v-model="reportOpen" target-type="post" :target-id="post.id" />
      <ShareToDmDialog v-model="shareOpen" :post="post" />
    </template>
  </div>
</template>

<style scoped lang="scss">
.post-detail-page__topbar {
  margin-bottom: var(--isles-space-2);
}

.post-detail {
  padding: var(--isles-space-6);
}

.post-detail__head {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
}

.post-detail__author {
  display: inline-flex;
  gap: var(--isles-space-3);
  align-items: center;
  padding: 0;
  background: transparent;
  border: none;
  border-radius: var(--isles-radius-md);
  cursor: pointer;
}

.post-detail__author-wrap {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.35;

  strong {
    font-size: var(--isles-font-sm);
  }
}

.post-detail__author-sub {
  padding-left: calc(42px + var(--isles-space-3));
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-detail__head-actions {
  margin-left: auto;
}

.post-detail__edited {
  color: var(--isles-text-muted);
}

.post-detail__edited--link {
  padding: 0;
  font: inherit;
  background: transparent;
  border: none;
  cursor: pointer;

  &:hover,
  &:focus-visible {
    color: var(--isles-text-secondary);
    text-decoration: underline;
  }
}

.post-detail__history {
  min-height: 120px;
}

.post-detail__history-item {
  padding: var(--isles-space-4) 0;
  border-bottom: 1px solid var(--isles-border);

  &:first-child {
    padding-top: 0;
  }
}

.post-detail__history-head {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-detail__history-title {
  margin: var(--isles-space-2) 0 0;
  font-size: var(--isles-font-base);
  font-weight: 600;
}

.post-detail__history-body {
  margin-top: var(--isles-space-2);
  color: var(--isles-text);
  font-size: var(--isles-font-sm);
  line-height: 1.7;
  overflow-wrap: anywhere;

  :deep(p) {
    margin-bottom: var(--isles-space-2);
  }

  :deep(img) {
    max-width: 100%;
    border-radius: var(--isles-radius-md);
  }
}

.post-detail__title-row {
  display: flex;
  gap: var(--isles-space-2);
  align-items: center;
  margin-bottom: var(--isles-space-2);
}

.post-detail__author-name {
  display: inline-flex;
  gap: 6px;
  align-items: center;
}

.post-detail__title {
  margin-top: var(--isles-space-4);
  font-size: var(--isles-font-xl);
  font-weight: 600;
  line-height: var(--isles-line-tight);
}

.post-detail__meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-1) var(--isles-space-4);
  align-items: center;
  margin-top: var(--isles-space-2);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.post-detail__views {
  display: inline-flex;
  gap: 4px;
  align-items: center;
}

.post-detail__cover {
  display: block;
  width: 100%;
  margin: var(--isles-space-3) 0;
  overflow: hidden;
  background: var(--isles-hover);
  border-radius: var(--isles-radius-lg);
  aspect-ratio: 16 / 9;
  /* Cap the hero height so a slow/large cover never owns the whole first screen. */
  max-height: 400px;
  cursor: zoom-in;
}

.post-detail__cover-placeholder {
  width: 100%;
  height: 100%;
  min-height: 180px;
  background: var(--isles-hover);
}

.post-detail__content {
  margin-top: var(--isles-space-4);
  color: var(--isles-text);
  font-size: var(--isles-font-base);
  line-height: 1.8;
  overflow-wrap: anywhere;

  :deep(p) {
    margin-bottom: var(--isles-space-3);
  }

  :deep(img) {
    max-width: 100%;
    height: auto;
    border-radius: var(--isles-radius-md);
  }

  :deep(blockquote) {
    padding: var(--isles-space-2) var(--isles-space-4);
    margin: var(--isles-space-3) 0;
    color: var(--isles-text-secondary);
    background: var(--isles-surface-muted);
    border-left: 3px solid var(--isles-border-strong);
  }

  :deep(a) {
    color: var(--isles-primary);
    text-decoration: underline;
  }

  :deep(ul),
  :deep(ol) {
    padding-left: var(--isles-space-5);
    list-style: revert;
  }
}

.post-detail__actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-5);
  align-items: center;
  margin-top: var(--isles-space-5);
  padding-top: var(--isles-space-4);
  border-top: 1px solid var(--isles-border);
}

.post-detail__edit-section {
  margin-top: var(--isles-space-3);
}

.post-detail__edit-error {
  margin-bottom: var(--isles-space-3);
}

.post-detail__edit-conflict {
  padding: var(--isles-space-3);
  margin-bottom: var(--isles-space-3);
  color: var(--isles-warning-text);
  background: var(--isles-warning-soft);
  border: 1px solid var(--isles-warning-border);
  border-radius: var(--isles-radius-md);
}

.post-detail__edit-conflict-title {
  display: block;
  font-size: var(--isles-font-sm);
}

.post-detail__edit-conflict-hint {
  margin-top: var(--isles-space-1);
  font-size: var(--isles-font-xs);
  line-height: 1.5;
}

.post-detail__edit-conflict-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  margin-top: var(--isles-space-2);
}

.post-detail__edit-conflict-error {
  margin-top: var(--isles-space-2);
  color: var(--isles-danger-text);
  font-size: var(--isles-font-xs);
}

.post-detail__edit-latest {
  padding: var(--isles-space-2) var(--isles-space-3);
  margin-top: var(--isles-space-2);
  color: var(--isles-text);
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-sm);
}

.post-detail__edit-latest-title {
  margin-top: var(--isles-space-1);
  font-weight: 600;
}

.post-detail__edit-latest-body {
  margin-top: var(--isles-space-1);
  font-size: var(--isles-font-sm);
  line-height: 1.6;
  overflow-wrap: anywhere;
  word-break: break-word;

  :deep(img) {
    max-width: 100%;
    border-radius: var(--isles-radius-sm);
  }
}

.post-detail__edit-label {
  display: flex;
  gap: var(--isles-space-2);
  align-items: baseline;
  margin-bottom: var(--isles-space-2);
  font-size: var(--isles-font-sm);
  font-weight: 600;
}

.post-detail__edit-cover {
  display: flex;
  gap: var(--isles-space-3);
  align-items: flex-start;
}

.post-detail__edit-media {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
}

.edit-media-item {
  position: relative;
  width: 96px;
  height: 96px;
  overflow: hidden;
  background: var(--isles-surface-muted);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-sm);

  img,
  video {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}

.edit-media-item__tools {
  position: absolute;
  right: 2px;
  bottom: 2px;
  display: flex;
  gap: 2px;

  button {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 18px;
    height: 18px;
    padding: 0;
    color: #fff;
    cursor: pointer;
    background: rgb(0 0 0 / 55%);
    border: none;
    border-radius: 3px;

    &:disabled {
      cursor: not-allowed;
      opacity: 0.4;
    }
  }
}

.edit-media-item__remove {
  font-size: 12px;
  line-height: 1;
}

.edit-media-add {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 96px;
  height: 96px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  cursor: pointer;
  background: transparent;
  border: 1px dashed var(--isles-border);
  border-radius: var(--isles-radius-sm);

  &:hover:not(:disabled) {
    color: var(--isles-primary);
    border-color: var(--isles-primary);
  }

  &:disabled {
    cursor: not-allowed;
    opacity: 0.6;
  }
}

.post-detail__edit-body {
  margin-top: var(--isles-space-3);
}

.detail-action {
  display: inline-flex;
  gap: var(--isles-space-1);
  align-items: center;
  padding: 6px 10px;
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
  background: transparent;
  border: none;
  border-radius: var(--isles-radius-sm);
  cursor: pointer;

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

.detail-action--static {
  margin-left: auto;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  cursor: default;

  &:hover {
    color: var(--isles-text-muted);
    background: transparent;
  }
}

.post-detail__comments {
  margin-top: var(--isles-space-4);
  padding: var(--isles-space-6);
}

:deep(.comment-highlight) {
  outline: 2px solid var(--isles-primary);
  outline-offset: 2px;
  border-radius: var(--isles-radius-sm);
  background: var(--isles-primary-soft);
  transition: background 0.3s ease;
}

@media (max-width: 767px) {
  .post-detail,
  .post-detail__comments {
    padding: var(--isles-space-4);
  }

  .post-detail__actions {
    gap: var(--isles-space-3);
  }

  .detail-action--static {
    margin-left: 0;
  }
}

.post-detail__hidden-comments {
  margin: 0;
  padding: var(--isles-space-4);
  color: var(--isles-text-muted);
  text-align: center;
}

.post-detail__hidden-banner {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-3);
  align-items: center;
  justify-content: space-between;
  padding: var(--isles-space-3) var(--isles-space-4);
  margin-bottom: var(--isles-space-3);
  color: var(--isles-text);
  background: var(--isles-warning-soft);
  border: 1px solid var(--isles-warning-border);
  border-radius: var(--isles-radius-lg);
}

.post-detail__hidden-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  font-size: var(--isles-font-sm);
  overflow-wrap: anywhere;
}
</style>
