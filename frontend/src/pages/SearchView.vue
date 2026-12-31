<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { searchApi, channelsApi, feedApi } from '@/api'
import { resolveErrorMessage } from '@/api/client'
import { useCursorList } from '@/composables/useCursorList'
import { useRequestSeq } from '@/composables/useRequestSeq'
import { useAuthStore } from '@/stores/auth'
import type { ChannelRecommendation, ChannelSummary, Post } from '@/types/models'
import SearchPanel from '@/components/SearchPanel.vue'
import ChannelCard from '@/components/ChannelCard.vue'
import PostCard from '@/components/PostCard.vue'
import LoadingState from '@/components/LoadingState.vue'
import ErrorState from '@/components/ErrorState.vue'
import EmptyState from '@/components/EmptyState.vue'
import ListFooter from '@/components/ListFooter.vue'
import { useInfiniteScroll } from '@/composables/useInfiniteScroll'

const { t, te } = useI18n()
function tx(key: string, fallback: string): string {
  return te(key) ? t(key) : fallback
}

type SearchTab = 'all' | 'channel' | 'post'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { isAuthenticated } = storeToRefs(auth)

const activeTab = ref<SearchTab>(normalizeTab(route.query.type))
const keyword = computed(() => String(route.query.q ?? '').trim())
const channelId = computed(() => route.query.scope === 'channel' ? String(route.query.channelId ?? '').trim() : '')
const scope = computed<'global' | 'channel'>(() =>
  route.query.scope === 'channel' && channelId.value ? 'channel' : 'global',
)
const channelName = ref('')
const channelSort = ref('relevance')
const postSort = ref('relevance')

const channelSortOptions = [
  { value: 'relevance', label: t('search.sortRelevance') },
  { value: 'members', label: t('search.sortMembers') },
  { value: 'active', label: t('search.sortActive') },
]
const postSortOptions = [
  { value: 'relevance', label: t('search.sortRelevance') },
  { value: 'latest', label: t('search.sortTime') },
]

const allLoading = ref(false)
const allError = ref('')
const allResult = ref<{ channels: ChannelSummary[]; posts: Post[]; channelTotal: number | null; postTotal: number | null } | null>(null)

const channelList = useCursorList<ChannelSummary>((cursor) =>
  searchApi.searchChannels({
    q: keyword.value,
    cursor,
    limit: 20,
    scope: scope.value,
    channelId: channelId.value || undefined,
    sort: channelSort.value,
  }),
)
const postList = useCursorList<Post>((cursor) =>
  searchApi.searchPosts({
    q: keyword.value,
    cursor,
    limit: 20,
    scope: scope.value,
    channelId: channelId.value || undefined,
    sort: postSort.value,
  }),
)

const tabs = computed<Array<{ key: SearchTab; label: string }>>(() => {
  const all: Array<{ key: SearchTab; label: string }> = [
    { key: 'all', label: t('search.sortAll') },
    { key: 'channel', label: t('common.channel') },
    { key: 'post', label: t('channel.page.posts') },
  ]
  // 频道内搜索只搜帖子，不展示频道 tab。
  return scope.value === 'channel' ? all.filter((tab) => tab.key !== 'channel') : all
})

const channelTotal = computed(() => channelList.total.value ?? allResult.value?.channelTotal ?? null)
const postTotal = computed(() => postList.total.value ?? allResult.value?.postTotal ?? null)
const allTotal = computed(() =>
  channelTotal.value !== null && postTotal.value !== null ? channelTotal.value + postTotal.value : null,
)

function tabCount(key: SearchTab): number | null {
  if (key === 'channel') return channelTotal.value
  if (key === 'post') return postTotal.value
  return allTotal.value
}

const channelSentinel = ref<HTMLElement | null>(null)
const postSentinel = ref<HTMLElement | null>(null)

useInfiniteScroll(
  channelSentinel,
  () => {
    void channelList.loadMore()
  },
  () => activeTab.value === 'channel' && channelList.hasMore.value && !channelList.loading.value && !channelList.error.value,
)
useInfiniteScroll(
  postSentinel,
  () => {
    void postList.loadMore()
  },
  () => activeTab.value === 'post' && postList.hasMore.value && !postList.loading.value && !postList.error.value,
)

const hasAnyResult = computed(() => {
  if (!allResult.value) return false
  return allResult.value.channels.length > 0 || allResult.value.posts.length > 0
})

/** 当前关键词在当前 tab 下确实无结果（排除加载中/出错，避免闪烁） */
const isEmptyResult = computed(() => {
  if (!keyword.value) return false
  if (activeTab.value === 'all') {
    return !allLoading.value && !allError.value && allResult.value !== null && !hasAnyResult.value
  }
  if (activeTab.value === 'channel') {
    return (
      !channelList.initialLoading.value &&
      !channelList.error.value &&
      channelList.items.value.length === 0
    )
  }
  return !postList.initialLoading.value && !postList.error.value && postList.items.value.length === 0
})

/**
 * 空状态填充：未输入关键词或无结果时，在下方展示推荐频道，
 * 避免居中空卡片加半屏空白。推荐接口需登录，游客只给热门入口动作。
 */
const recommendations = ref<ChannelRecommendation[]>([])

async function loadRecommendations(): Promise<void> {
  if (!isAuthenticated.value) {
    recommendations.value = []
    return
  }
  try {
    recommendations.value = await feedApi.getRecommendations(6)
  } catch {
    // 填充区加载失败不打扰搜索本身，静默降级为只有入口动作
    recommendations.value = []
  }
}

watch(isAuthenticated, () => void loadRecommendations(), { immediate: true })

const showDiscovery = computed(
  () =>
    scope.value === 'global' &&
    recommendations.value.length > 0 &&
    (!keyword.value || isEmptyResult.value),
)

function normalizeTab(value: unknown): SearchTab {
  if (value === 'channel') return 'channel'
  if (value === 'post') return 'post'
  return 'all'
}

const requests = useRequestSeq()
async function searchAllResults(): Promise<void> {
  if (!keyword.value) return
  const request = requests.next()
  allLoading.value = true
  allError.value = ''
  try {
    const result = await searchApi.searchAll(keyword.value, {
      scope: scope.value,
      channelId: channelId.value || undefined,
    })
    if (requests.isLatest(request)) allResult.value = result
  } catch (error) {
    if (!requests.isLatest(request)) return
    allError.value = resolveErrorMessage(error, t('search.failed'))
    allResult.value = null
  } finally {
    if (requests.isLatest(request)) allLoading.value = false
  }
}

function runSearch(): void {
  requests.invalidate()
  if (!keyword.value) {
    allResult.value = null
    return
  }
  if (activeTab.value === 'all') {
    void searchAllResults()
    return
  }
  if (activeTab.value === 'channel') {
    void channelList.refresh()
  } else {
    void postList.refresh()
  }
}

watch([keyword, activeTab, channelId], runSearch, { immediate: true })

watch(
  () => route.query.type,
  (type) => {
    const tab = normalizeTab(type)
    if (tab !== activeTab.value) {
      activeTab.value = tab
    }
  },
)

// 深链带 type=channel 进入频道内搜索时回退到综合（只搜帖子）。
watch(scope, (value) => {
  if (value === 'channel' && activeTab.value === 'channel') {
    activeTab.value = 'all'
  }
}, { immediate: true })

function handleSubmit(query: string): void {
  if (keyword.value === query) {
    runSearch()
    return
  }
  void router.push({
    name: 'search',
    query: {
      q: query,
      ...(activeTab.value === 'all' ? {} : { type: activeTab.value }),
      ...(scope.value === 'channel'
        ? { scope: 'channel', channelId: channelId.value }
        : {}),
    },
  })
}

function setTab(tab: SearchTab): void {
  if (activeTab.value === tab) return
  activeTab.value = tab
  void router.replace({
    name: 'search',
    query: {
      q: keyword.value,
      ...(tab === 'all' ? {} : { type: tab }),
      ...(scope.value === 'channel'
        ? { scope: 'channel', channelId: channelId.value }
        : {}),
    },
  })
}

watch([channelSort, postSort], () => {
  runSearch()
})

watch(
  channelId,
  async (id, _, onCleanup) => {
    channelName.value = ''
    if (!id) return
    let active = true
    onCleanup(() => { active = false })
    try {
      const channel = await channelsApi.getChannel(id)
      if (active) channelName.value = channel.name
    } catch {
      if (active) channelName.value = ''
    }
  },
  { immediate: true },
)
</script>

<template>
  <div class="page search-page">
    <header class="page-header">
      <div>
        <h1 class="page-title">{{ t('common.search') }}</h1>
        <p class="page-subtitle">{{ t('search.subtitle') }}</p>
      </div>
    </header>

    <div class="search-page__panel isles-card">
      <SearchPanel
        :initial-keyword="keyword"
        :navigate-on-submit="false"
        :scope="scope"
         :channel-id="channelId"
        :channel-name="channelName"
        @submit="handleSubmit"
      />
    </div>

    <p v-if="scope === 'channel'" class="muted search-page__scope-hint">
      {{ t('search.scopeHint', { name: channelName || tx('search.thisChannel', 'this channel') }) }}
    </p>

    <template v-if="keyword">
      <nav class="search-tabs" :aria-label="t('search.resultType')">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          class="search-tab"
          :class="{ 'is-active': activeTab === tab.key }"
          @click="setTab(tab.key)"
        >
          {{ tab.label }}
          <span v-if="tabCount(tab.key) !== null" class="search-tab__count">{{ tabCount(tab.key) }}</span>
        </button>
      </nav>

      <template v-if="activeTab === 'all'">
        <LoadingState v-if="allLoading" :rows="4" :tip="t('search.searching')" />

        <ErrorState v-else-if="allError" :message="allError" @retry="runSearch" />

        <EmptyState
          v-else-if="!hasAnyResult"
          :title="t('search.noResults')"
          :description="t('search.noResultsHint')"
        >
          <template #action>
            <el-button type="primary" @click="router.push({ name: 'hot' })">
              {{ t('nav.hot') }}
            </el-button>
          </template>
        </EmptyState>

        <div v-else class="search-sections">
          <section v-if="allResult && allResult.channels.length > 0" class="search-section">
            <h2 class="search-section__title">{{ t('search.channels') }}<span v-if="channelTotal !== null" class="search-section__count">{{ t('search.resultCount', { n: channelTotal }) }}</span></h2>
            <div class="search-section__channels">
              <ChannelCard
                v-for="channel in allResult.channels"
                :key="channel.id"
                :channel="channel"
                layout="row"
                :highlight="keyword"
              />
            </div>
          </section>

          <section v-if="allResult && allResult.posts.length > 0" class="search-section">
            <h2 class="search-section__title">{{ t('search.posts') }}<span v-if="postTotal !== null" class="search-section__count">{{ t('search.resultCount', { n: postTotal }) }}</span></h2>
            <div class="search-section__posts">
              <PostCard v-for="post in allResult.posts" :key="post.id" :post="post" show-channel :highlight="keyword" />
            </div>
          </section>
        </div>
      </template>

      <template v-else-if="activeTab === 'channel'">
        <div class="search-sort">
          <span class="muted">{{ t('search.sort') }}</span>
          <el-select v-model="channelSort" size="small" class="search-sort__select">
            <el-option v-for="option in channelSortOptions" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </div>
        <LoadingState v-if="channelList.initialLoading.value" :rows="4" :tip="t('search.searchingChannels')" />
        <ErrorState
          v-else-if="channelList.error.value && channelList.items.value.length === 0"
          :message="channelList.error.value"
          @retry="channelList.refresh()"
        />
        <EmptyState
          v-else-if="channelList.items.value.length === 0"
          :title="t('search.noChannels')"
          :description="t('search.tryOther')"
        >
          <template #action>
            <el-button type="primary" @click="router.push({ name: 'hot' })">
              {{ t('nav.hot') }}
            </el-button>
          </template>
        </EmptyState>
        <div v-else class="search-section">
          <div class="search-section__channels">
            <ChannelCard
              v-for="channel in channelList.items.value"
              :key="channel.id"
              :channel="channel"
              layout="row"
              :highlight="keyword"
            />
          </div>
          <div ref="channelSentinel">
            <ListFooter
              :has-more="channelList.hasMore.value"
              :loading="channelList.loading.value"
              :error="channelList.items.value.length > 0 ? channelList.error.value : null"
              :load-more-label="t('search.loadMoreChannels')"
              :end-label="t('hot.end')"
              @load-more="channelList.loadMore()"
            />
          </div>
        </div>
      </template>

      <template v-else>
        <div class="search-sort">
          <span class="muted">{{ t('search.sort') }}</span>
          <el-select v-model="postSort" size="small" class="search-sort__select">
            <el-option v-for="option in postSortOptions" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </div>
        <LoadingState v-if="postList.initialLoading.value" :rows="4" :tip="t('search.searchingPosts')" />
        <ErrorState
          v-else-if="postList.error.value && postList.items.value.length === 0"
          :message="postList.error.value"
          @retry="postList.refresh()"
        />
        <EmptyState
          v-else-if="postList.items.value.length === 0"
          :title="t('search.noPosts')"
          :description="t('search.tryOther')"
        >
          <template #action>
            <el-button type="primary" @click="router.push({ name: 'hot' })">
              {{ t('nav.hot') }}
            </el-button>
          </template>
        </EmptyState>
        <div v-else class="search-section">
          <div class="search-section__posts">
            <PostCard v-for="post in postList.items.value" :key="post.id" :post="post" show-channel :highlight="keyword" />
          </div>
          <div ref="postSentinel">
            <ListFooter
              :has-more="postList.hasMore.value"
              :loading="postList.loading.value"
              :error="postList.items.value.length > 0 ? postList.error.value : null"
              :load-more-label="t('search.loadMorePosts')"
              :end-label="t('hot.end')"
              @load-more="postList.loadMore()"
            />
          </div>
        </div>
      </template>
    </template>

    <EmptyState
      v-else
      :title="t('search.pageTitle')"
      :description="t('search.hint')"
    >
      <template #action>
        <el-button type="primary" @click="router.push({ name: 'hot' })">
          {{ t('nav.hot') }}
        </el-button>
      </template>
    </EmptyState>

    <section v-if="showDiscovery" class="search-discovery" :aria-label="t('hot.recommend')">
      <h2 class="search-section__title">{{ t('hot.recommend') }}</h2>
      <div class="search-section__channels">
        <ChannelCard
          v-for="recommendation in recommendations"
          :key="recommendation.channel.id"
          :channel="recommendation.channel"
          layout="row"
        />
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.search-page__panel {
  padding: var(--isles-space-4);
}

.search-page__scope-hint {
  margin-top: var(--isles-space-2);
  font-size: var(--isles-font-xs);
}

.search-tabs {
  display: flex;
  gap: var(--isles-space-1);
  margin: var(--isles-space-4) 0;
  padding: var(--isles-space-1);
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-md);
  width: fit-content;
}

.search-tab {
  padding: 4px var(--isles-space-4);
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
    color: var(--isles-primary);
    font-weight: 600;
    background: var(--isles-primary-soft);
  }
}

.search-sections {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-5);
}

.search-section__title {
  margin-bottom: var(--isles-space-3);
  font-size: var(--isles-font-md);
  font-weight: 600;
}

.search-section__channels {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-2);
}

.search-section__posts {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-4);
}


.search-tab__count {
  margin-left: var(--isles-space-1);
  padding: 0 6px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  background: var(--isles-hover);
  border-radius: 999px;
}

.search-section__count {
  margin-left: var(--isles-space-2);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  font-weight: 400;
}

.search-discovery {
  margin-top: var(--isles-space-5);
}

.search-sort {
  display: flex;
  gap: var(--isles-space-2);
  align-items: center;
  margin-bottom: var(--isles-space-3);
  font-size: var(--isles-font-xs);
}

.search-sort__select {
  width: 140px;
}
</style>
