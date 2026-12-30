<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { useRouter } from 'vue-router'
import { Plus, Search } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useChannelStore } from '@/stores/channel'
import { useRequireLogin } from '@/composables/useRequireLogin'
import type { Channel } from '@/types/models'
import ChannelCard from '@/components/ChannelCard.vue'
import CreateChannelDialog from '@/components/CreateChannelDialog.vue'
import LoadingState from '@/components/LoadingState.vue'
import ErrorState from '@/components/ErrorState.vue'
import EmptyState from '@/components/EmptyState.vue'

const { t } = useI18n()

const router = useRouter()
const auth = useAuthStore()
const channelStore = useChannelStore()
const { myChannels, loadingMyChannels, myChannelsError } = storeToRefs(channelStore)
const { requireLogin } = useRequireLogin()

const createDialogVisible = ref(false)
const keyword = ref('')
const sortBy = ref<'joined' | 'name' | 'members' | 'posts'>('joined')

const sortOptions = computed(() => [
  { value: 'joined', label: t('myChannels.sortJoined') },
  { value: 'name', label: t('myChannels.sortName') },
  { value: 'members', label: t('search.sortMembers') },
  { value: 'posts', label: t('myChannels.sortPosts') },
])

/** 全量列表前端过滤/排序：频道无最近活跃字段，活跃度以帖子数代理（与搜索排序口径一致）。 */
const visibleChannels = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  const filtered = query
    ? myChannels.value.filter(
        (channel) =>
          channel.name.toLowerCase().includes(query) ||
          (channel.description ?? '').toLowerCase().includes(query),
      )
    : [...myChannels.value]
  switch (sortBy.value) {
    case 'name':
      return filtered.sort((a, b) => a.name.localeCompare(b.name, 'zh-Hans-CN'))
    case 'members':
      return filtered.sort((a, b) => (b.memberCount ?? 0) - (a.memberCount ?? 0))
    case 'posts':
      return filtered.sort((a, b) => (b.postCount ?? 0) - (a.postCount ?? 0))
    default:
      return filtered
  }
})

onMounted(() => {
  if (auth.isAuthenticated) {
    void channelStore.fetchMyChannels(true)
  }
})

function openCreate(): void {
  if (!requireLogin(t('nav.loginToCreateChannel'))) return
  createDialogVisible.value = true
}

function handleCreated(channel: Channel): void {
  createDialogVisible.value = false
  void router.push({ name: 'channel', params: { id: channel.id } })
}

function goSearch(): void {
  void router.push({ name: 'search' })
}
</script>

<template>
  <div class="page my-channels-page">
    <header class="page-header">
      <div>
        <h1 class="page-title">{{ t('nav.myChannels') }}</h1>
        <p class="page-subtitle">{{ t('myChannels.subtitle') }}</p>
      </div>
      <div class="my-channels-page__actions">
        <el-button :icon="Search" @click="goSearch">{{ t('myChannels.discover') }}</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">{{ t('manage.nav.createChannel') }}</el-button>
      </div>
    </header>

    <LoadingState v-if="loadingMyChannels && myChannels.length === 0" :rows="3" :tip="t('myChannels.loading')" />

    <ErrorState
      v-else-if="myChannelsError && myChannels.length === 0"
      :message="myChannelsError"
      @retry="channelStore.fetchMyChannels(true)"
    />

    <EmptyState
      v-else-if="myChannels.length === 0"
      :title="t('myChannels.empty')"
      :description="t('myChannels.emptyHint')"
    >
      <template #action>
        <el-button type="primary" @click="goSearch">{{ t('feed.explore') }}</el-button>
        <el-button @click="openCreate">{{ t('myChannels.create') }}</el-button>
      </template>
    </EmptyState>

    <template v-else>
      <div class="my-channels-page__toolbar">
        <el-input
          v-model="keyword"
          class="my-channels-page__search"
          clearable
          :prefix-icon="Search"
          :placeholder="t('myChannels.searchPlaceholder')"
        />
        <el-select v-model="sortBy" class="my-channels-page__sort" :aria-label="t('search.sort')">
          <el-option v-for="option in sortOptions" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <span class="muted my-channels-page__count">{{ t('myChannels.count', { n: visibleChannels.length }) }}</span>
      </div>

      <EmptyState
        v-if="visibleChannels.length === 0"
        :title="t('myChannels.noMatch')"
        :description="t('channel.memberNotFoundHint')"
      >
        <template #action>
          <el-button type="primary" @click="keyword = ''">{{ t('common.reset') }}</el-button>
        </template>
      </EmptyState>

      <div v-else class="my-channels-page__grid">
        <ChannelCard v-for="channel in visibleChannels" :key="channel.id" :channel="channel" layout="grid" />
      </div>
    </template>

    <CreateChannelDialog v-model="createDialogVisible" @created="handleCreated" />
  </div>
</template>

<style scoped lang="scss">
.my-channels-page__actions {
  display: flex;
  gap: var(--isles-space-2);
}

.my-channels-page__toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  margin-bottom: var(--isles-space-4);
}

.my-channels-page__search {
  flex: 1;
  min-width: 200px;
  max-width: 360px;
}

.my-channels-page__sort {
  width: 140px;
}

.my-channels-page__count {
  font-size: var(--isles-font-xs);
}

.my-channels-page__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: var(--isles-space-4);
}

@media (max-width: 767px) {
  .my-channels-page__grid {
    grid-template-columns: 1fr;
  }
}
</style>
