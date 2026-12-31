<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ChatDotRound, Delete, EditPen, MoreFilled, Search, Star, View } from '@element-plus/icons-vue'
import { postsApi, usersApi } from '@/api'
import { http, resolveErrorMessage } from '@/api/client'
import { useRequestSeq } from '@/composables/useRequestSeq'
import { useAuthStore } from '@/stores/auth'
import { useChannelStore } from '@/stores/channel'
import { excerpt, formatCount, formatRelativeTime, viewCountHint } from '@/utils/format'
import type { Post } from '@/types/models'
import LoadingState from '@/components/LoadingState.vue'
import ErrorState from '@/components/ErrorState.vue'
import EmptyState from '@/components/EmptyState.vue'
import PostReferences from '@/components/PostReferences.vue'

const { t, te } = useI18n()

/** 新文案键补齐前用英文兜底（键清单见结构批报告，补齐后自动走 i18n）。 */
function tx(key: string, fallback: string): string {
  return te(key) ? t(key) : fallback
}

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const channelStore = useChannelStore()
const { myChannels } = storeToRefs(channelStore)

const SORTS = ['latest', 'oldest', 'views', 'comments'] as const
type MyPostSort = (typeof SORTS)[number]
const PAGE_SIZES = [10, 20, 50]

function queryString(name: string): string {
  const value = route.query[name]
  return typeof value === 'string' ? value : ''
}

function initialPage(): number {
  const value = Number.parseInt(queryString('page'), 10)
  return Number.isInteger(value) && value > 0 ? value : 1
}

function initialSize(): number {
  const value = Number.parseInt(queryString('size'), 10)
  return PAGE_SIZES.includes(value) ? value : 20
}

function initialStatus(): string {
  const value = queryString('status').toUpperCase()
  return value === 'PUBLISHED' || value === 'HIDDEN' ? value : ''
}

function initialSort(): MyPostSort {
  const value = queryString('sort') as MyPostSort
  return SORTS.includes(value) ? value : 'latest'
}

const items = ref<Post[]>([])
const loading = ref(true)
const error = ref<string | null>(null)
const page = ref(initialPage())
const size = ref(initialSize())
const total = ref(0)
const keyword = ref(queryString('q'))
const status = ref(initialStatus())
const channelId = ref(queryString('channel'))
const sort = ref<MyPostSort>(initialSort())
const deletingId = ref<string | null>(null)
const reviewingId = ref<string | null>(null)
/** 列表请求序号（分页/筛选快速切换时防串页） */
const loadSeq = useRequestSeq()
let keywordTimer: ReturnType<typeof setTimeout> | null = null

const hasFilters = computed(
  () => keyword.value.trim() !== '' || status.value !== '' || channelId.value !== '',
)

/** 筛选/分页/排序同步到 URL query（默认值省略），刷新或分享链接可恢复。 */
function syncUrl(): void {
  const query: Record<string, string> = {}
  if (keyword.value.trim()) query.q = keyword.value.trim()
  if (status.value) query.status = status.value
  if (channelId.value) query.channel = channelId.value
  if (sort.value !== 'latest') query.sort = sort.value
  if (page.value > 1) query.page = String(page.value)
  if (size.value !== 20) query.size = String(size.value)
  void router.replace({ query })
}

async function load(): Promise<void> {
  // 快速翻页/切换筛选时只认最后一次请求
  const seq = loadSeq.next()
  loading.value = true
  error.value = null
  try {
    const result = await usersApi.getMyPosts({
      page: page.value,
      size: size.value,
      channelId: channelId.value || undefined,
      status: status.value || undefined,
      keyword: keyword.value.trim() || undefined,
      sort: sort.value,
    })
    if (!loadSeq.isLatest(seq)) return
    items.value = result.items
    total.value = result.total ?? result.items.length
    // 删除/筛选后当前页越界（有总数但本页为空）：回退到最后一页重拉
    const lastPage = Math.max(1, Math.ceil(total.value / size.value))
    if (items.value.length === 0 && total.value > 0 && page.value > lastPage) {
      page.value = lastPage
      syncUrl()
      void load()
    }
  } catch (cause) {
    if (!loadSeq.isLatest(seq)) return
    error.value = resolveErrorMessage(cause, t('myPosts.loadFailed'))
    items.value = []
    total.value = 0
  } finally {
    if (loadSeq.isLatest(seq)) loading.value = false
  }
}

/** 筛选条件变化：回到第一页，同步 URL 并重拉。 */
function applyFilters(): void {
  page.value = 1
  syncUrl()
  void load()
}

function onKeywordInput(): void {
  if (keywordTimer) clearTimeout(keywordTimer)
  keywordTimer = setTimeout(applyFilters, 350)
}

function onKeywordEnter(): void {
  if (keywordTimer) clearTimeout(keywordTimer)
  applyFilters()
}

function clearFilters(): void {
  keyword.value = ''
  status.value = ''
  channelId.value = ''
  applyFilters()
}

function changePage(next: number): void {
  page.value = next
  syncUrl()
  void load()
}

function changeSize(next: number): void {
  size.value = next
  page.value = 1
  syncUrl()
  void load()
}

function isHidden(post: Post): boolean {
  return (post.status ?? '').toUpperCase() === 'HIDDEN'
}

function openPost(post: Post): void {
  void router.push({ name: 'post', params: { id: post.id } })
}

function editPost(post: Post): void {
  void router.push({ name: 'post', params: { id: post.id }, query: { edit: '1' } })
}

/**
 * 删除自己的帖子：优先用作者自助删除 `DELETE /posts/{id}`；
 * 该端点还没上线时退回频道管理删除（仅对可管理自己频道的作者有效）。
 */
async function deletePost(post: Post): Promise<void> {
  const confirmed = await ElMessageBox.confirm(
    t('myPosts.deleteConfirm', { title: post.title || excerpt(post.content, 24) }),
    t('myPosts.delete'),
    { type: 'warning', confirmButtonText: t('common.delete'), cancelButtonText: t('common.cancel') },
  ).catch(() => false)
  if (!confirmed) return
  deletingId.value = post.id
  try {
    try {
      await http.delete(`/posts/${encodeURIComponent(post.id)}`)
    } catch (cause) {
      const statusCode = (cause as { status?: number }).status
      if (statusCode !== 404 && statusCode !== 405) throw cause
      await http.delete(
        `/channels/${encodeURIComponent(post.channelId)}/posts/${encodeURIComponent(post.id)}`,
      )
    }
    ElMessage.success(t('myPosts.deleted'))
    // 重拉当前页保证总数/分页准确（本页删空时 load 内会回退页码）
    void load()
  } catch (cause) {
    ElMessage.error(resolveErrorMessage(cause, t('myPosts.deleteFailed')))
  } finally {
    deletingId.value = null
  }
}

function reviewTag(post: Post): { label: string; type: 'warning' | 'danger' | 'info' } | null {
  if (post.reviewStatus === 'PENDING')
    return { label: tx('myPosts.reviewPending', 'Review pending'), type: 'warning' }
  if (post.reviewStatus === 'REJECTED')
    return { label: tx('myPosts.reviewRejected', 'Review rejected'), type: 'danger' }
  return null
}

/** 申请二次审核：下架帖改好后提交，管理员通过才恢复展示。 */
async function requestReview(post: Post): Promise<void> {
  const confirmed = await ElMessageBox.confirm(
    tx('myPosts.reviewConfirm', 'Submit this post for a second review? It stays hidden until approved.'),
    tx('myPosts.requestReview', 'Request review'),
    { type: 'info', confirmButtonText: tx('myPosts.requestReview', 'Request review'), cancelButtonText: t('common.cancel') },
  ).catch(() => false)
  if (!confirmed) return
  reviewingId.value = post.id
  try {
    await postsApi.requestPostReview(post.id)
    ElMessage.success(tx('myPosts.reviewSubmitted', 'Review request submitted'))
    void load()
  } catch (cause) {
    ElMessage.error(resolveErrorMessage(cause, tx('myPosts.reviewFailed', 'Failed to submit review request')))
  } finally {
    reviewingId.value = null
  }
}

/** 卡片溢出菜单：删除是危险操作，不常驻红色按钮，收进 ··· 里 */
function onPostCommand(post: Post, command: string | number | object): void {
  if (command === 'delete') void deletePost(post)
}

onMounted(() => {
  if (auth.isAuthenticated && myChannels.value.length === 0) {
    void channelStore.fetchMyChannels()
  }
  void load()
})

onBeforeUnmount(() => {
  if (keywordTimer) clearTimeout(keywordTimer)
})
</script>

<template>
  <div class="page my-posts-page">
    <header class="page-header">
      <div>
        <h1 class="page-title">{{ t('myPosts.title') }}</h1>
        <p class="page-subtitle">{{ t('myPosts.subtitle') }}</p>
      </div>
    </header>

    <div class="my-posts__toolbar">
      <el-input
        v-model="keyword"
        class="my-posts__search"
        clearable
        :prefix-icon="Search"
        :placeholder="tx('myPosts.searchPlaceholder', 'Search title or content')"
        :aria-label="tx('myPosts.searchPlaceholder', 'Search title or content')"
        @input="onKeywordInput"
        @keyup.enter="onKeywordEnter"
        @clear="applyFilters"
      />
      <el-select
        v-model="status"
        class="my-posts__select"
        :placeholder="t('common.allStatus')"
        :aria-label="t('common.status')"
        @change="applyFilters"
      >
        <el-option :label="t('common.allStatus')" value="" />
        <el-option :label="t('admin.content.statusPublished')" value="PUBLISHED" />
        <el-option :label="t('admin.content.statusHidden')" value="HIDDEN" />
      </el-select>
      <el-select
        v-model="channelId"
        class="my-posts__select"
        :placeholder="t('myPosts.allChannels')"
        :aria-label="t('common.channel')"
        @change="applyFilters"
      >
        <el-option :label="t('myPosts.allChannels')" value="" />
        <el-option v-for="channel in myChannels" :key="channel.id" :label="channel.name" :value="channel.id" />
      </el-select>
      <el-select
        v-model="sort"
        class="my-posts__select"
        :aria-label="t('search.sort')"
        @change="applyFilters"
      >
        <el-option :label="tx('myPosts.sortLatest', 'Newest first')" value="latest" />
        <el-option :label="tx('myPosts.sortOldest', 'Oldest first')" value="oldest" />
        <el-option :label="tx('myPosts.sortViews', 'Most viewed')" value="views" />
        <el-option :label="tx('myPosts.sortComments', 'Most commented')" value="comments" />
      </el-select>
    </div>

    <LoadingState v-if="loading" :rows="5" :tip="t('common.loading')" />

    <ErrorState v-else-if="error" :message="error" @retry="load" />

    <EmptyState
      v-else-if="items.length === 0"
      :title="hasFilters ? t('myPosts.emptyFiltered') : t('myPosts.empty')"
      :description="hasFilters ? t('common.retryHint') : t('myPosts.emptyHint')"
    >
      <template #action>
        <el-button v-if="hasFilters" type="primary" @click="clearFilters">
          {{ tx('myPosts.clearFilters', 'Clear filters') }}
        </el-button>
        <el-button v-else type="primary" @click="router.push({ name: 'feed' })">{{ t('nav.feed') }}</el-button>
      </template>
    </EmptyState>

    <ul v-else class="my-posts">
      <li v-for="post in items" :key="post.id" class="my-posts__item isles-card">
        <div class="my-posts__main">
          <span v-if="isHidden(post)" class="my-posts__title my-posts__title--hidden">
            {{ post.title || excerpt(post.content, 60) }}
          </span>
          <button v-else type="button" class="my-posts__title" @click="openPost(post)">
            {{ post.title || excerpt(post.content, 60) }}
          </button>
          <p v-if="post.title" class="my-posts__excerpt">{{ excerpt(post.content, 90) }}</p>
          <p v-if="isHidden(post)" class="my-posts__hidden-hint">
            <el-tag type="warning" size="small">{{ t('admin.content.statusHidden') }}</el-tag>
            <el-tag v-if="reviewTag(post)" :type="reviewTag(post)!.type" size="small">
              {{ reviewTag(post)!.label }}
            </el-tag>
            <span>{{ tx('myPosts.hiddenHint', 'This post was taken down and is only visible to you.') }}</span>
          </p>
          <p v-if="isHidden(post) && post.moderationReason" class="my-posts__moderation-reason">
            {{ tx('myPosts.moderationReason', 'Reason') }}：{{ post.moderationReason }}
          </p>
          <p
            v-if="isHidden(post) && post.reviewStatus === 'REJECTED' && !post.canRequestReview"
            class="my-posts__moderation-reason"
          >
            {{ tx('myPosts.reviewEditFirst', 'Edit the post before requesting another review.') }}
          </p>
          <div class="my-posts__meta">
            <span v-if="post.channel" class="my-posts__channel">{{ post.channel.name }}</span>
            <time :datetime="post.createdAt">{{ formatRelativeTime(post.createdAt) }}</time>
            <span v-if="post.editedAt && formatRelativeTime(post.editedAt)" class="my-posts__edited">
              {{ t('post.editedAtShort', { time: formatRelativeTime(post.editedAt) }) }}
            </span>
            <span class="my-posts__stat"><el-icon :size="12"><Star /></el-icon>{{ formatCount(post.likeCount) }}</span>
            <span class="my-posts__stat"
              ><el-icon :size="12"><ChatDotRound /></el-icon>{{ formatCount(post.commentCount) }}</span
            >
            <span v-if="post.viewCount != null" class="my-posts__stat" :title="viewCountHint(post)"
              ><el-icon :size="12"><View /></el-icon>{{ formatCount(post.viewCount) }}</span
            >
          </div>
          <PostReferences
            v-if="(post.references?.length ?? 0) > 0 || (post.followUpReferences?.length ?? 0) > 0"
            :references="post.references"
            :follow-up-references="post.followUpReferences"
            compact
          />
        </div>
        <div class="my-posts__actions">
          <template v-if="!isHidden(post)">
            <el-button text size="small" @click="openPost(post)">{{ t('myPosts.view') }}</el-button>
            <el-button text size="small" :icon="EditPen" @click="editPost(post)">{{ t('common.edit') }}</el-button>
          </template>
          <template v-else>
            <el-button text size="small" :icon="EditPen" @click="editPost(post)">{{ t('common.edit') }}</el-button>
            <el-button
              text
              size="small"
              type="primary"
              :loading="reviewingId === post.id"
              :disabled="!post.canRequestReview"
              @click="requestReview(post)"
            >
              {{ tx('myPosts.requestReview', 'Request review') }}
            </el-button>
          </template>
          <el-dropdown trigger="click" @command="(command) => onPostCommand(post, command)">
            <el-button
              text
              size="small"
              :icon="MoreFilled"
              :loading="deletingId === post.id"
              :aria-label="t('common.more')"
            />
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="delete" :icon="Delete" :disabled="deletingId === post.id">
                  {{ t('common.delete') }}
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </li>
    </ul>

    <footer v-if="!loading && !error && total > 0" class="my-posts__pager">
      <el-pagination
        layout="total, sizes, prev, pager, next"
        :current-page="page"
        :page-size="size"
        :page-sizes="PAGE_SIZES"
        :total="total"
        background
        @current-change="changePage"
        @size-change="changeSize"
      />
    </footer>
  </div>
</template>

<style scoped lang="scss">
.my-posts__toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  margin-bottom: var(--isles-space-3);
}

.my-posts__search {
  flex: 1 1 220px;
  min-width: 180px;
}

.my-posts__select {
  flex: 0 1 160px;
  min-width: 128px;
}

.my-posts {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-3);
  padding: 0;
  margin: 0;
  list-style: none;
}

.my-posts__item {
  display: flex;
  gap: var(--isles-space-3);
  align-items: flex-start;
  justify-content: space-between;
  padding: var(--isles-space-3) var(--isles-space-4);
}

.my-posts__main {
  flex: 1;
  min-width: 0;
}

.my-posts__title {
  padding: 0;
  color: var(--isles-text);
  font-size: var(--isles-font-md);
  font-weight: 600;
  text-align: left;
  background: transparent;
  border: none;
  cursor: pointer;

  &:hover {
    color: var(--isles-primary);
  }
}

.my-posts__title--hidden {
  color: var(--isles-text-secondary);
  cursor: default;

  &:hover {
    color: var(--isles-text-secondary);
  }
}

.my-posts__excerpt {
  margin-top: var(--isles-space-1);
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
  display: -webkit-box;
  overflow: hidden;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.my-posts__hidden-hint {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  margin-top: var(--isles-space-2);
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-xs);
}

.my-posts__moderation-reason {
  margin-top: var(--isles-space-1);
  color: var(--isles-danger, var(--isles-text-secondary));
  font-size: var(--isles-font-xs);
  overflow-wrap: anywhere;
}

.my-posts__meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-3);
  align-items: center;
  margin-top: var(--isles-space-2);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.my-posts__channel {
  padding: 0 8px;
  color: var(--isles-primary);
  background: var(--isles-primary-soft);
  border-radius: var(--isles-radius-pill);
}

.my-posts__stat {
  display: inline-flex;
  gap: 2px;
  align-items: center;
}

.my-posts__edited {
  color: var(--isles-text-secondary);
}

.my-posts__actions {
  display: flex;
  flex: none;
  gap: 2px;
  align-items: center;
}

.my-posts__pager {
  display: flex;
  gap: var(--isles-space-3);
  align-items: center;
  justify-content: center;
  margin-top: var(--isles-space-4);
  overflow-x: auto;
}

@media (max-width: 767px) {
  .my-posts__item {
    flex-direction: column;
    gap: var(--isles-space-2);
  }

  .my-posts__actions {
    flex-wrap: wrap;
    justify-content: flex-end;
    width: 100%;
  }

  .my-posts__select {
    flex: 1 1 30%;
    min-width: 104px;
  }
}
</style>
