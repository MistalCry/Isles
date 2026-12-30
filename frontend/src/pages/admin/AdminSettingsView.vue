<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search, Timer, WarningFilled } from '@element-plus/icons-vue'
import EmptyState from '@/components/EmptyState.vue'
import ErrorState from '@/components/ErrorState.vue'
import LoadingState from '@/components/LoadingState.vue'
import {
  listAdminSettingHistory,
  listAdminSettings,
  resetAdminSetting,
  updateAdminSettings,
  type AdminSettingGroup,
  type AdminSettingHistoryItem,
  type AdminSettingItem,
} from './adminApi'
import { resolveErrorMessage } from '@/api/client'
import { formatDateTime } from '@/utils/format'
import { hasPermission } from './adminPermissions'
import { useAdminAccess } from '@/composables/useAdminAccess'
import { useSiteStore } from '@/stores/site'

const { t, te } = useI18n()
const { identity } = useAdminAccess()
const site = useSiteStore()
/** 只读角色不能改配置：后端会 403，这里提前把控件禁掉 */
const canWrite = computed(() => hasPermission(identity.value, 'CONFIG_WRITE'))

/** 新文案键整合前用英文兜底，键补齐后自动走 i18n */
function tx(key: string, fallback: string): string {
  return te(key) ? t(key) : fallback
}

const groups = ref<AdminSettingGroup[]>([])
const loading = ref(false)
const error = ref<string | null>(null)
/** 草稿值：key → 待提交的字符串值（统一保存模式，改动先攒草稿） */
const drafts = ref<Record<string, string>>({})
const savingKeys = ref<string[]>([])
const savingAll = ref(false)

/** 搜索词：非空时跨组展示命中项，清空回到当前分组 */
const query = ref('')
/** 当前分组键（含虚拟的 danger 关键开关区），URL ?group= 可恢复 */
const activeGroup = ref<string>(
  new URLSearchParams(window.location.search).get('group') || '',
)

const historyOpen = ref(false)
const historyKey = ref<string | null>(null)
const historyLoading = ref(false)
const historyItems = ref<AdminSettingHistoryItem[]>([])
const historyTotal = ref(0)
const historyPage = ref(1)
const historySize = 20

const items = computed(() => groups.value.flatMap((group) => group.items))

interface Section {
  key: string
  label: string
  items: AdminSettingItem[]
  danger?: boolean
}

/** 关键开关从原组抽出置顶成独立区，其余按后端分组；避免同一项两处可编辑 */
const sections = computed<Section[]>(() => {
  const dangerItems = items.value.filter((item) => item.dangerous)
  const rest: Section[] = groups.value
    .map((group) => ({
      key: group.group,
      label: group.label,
      items: group.items.filter((item) => !item.dangerous),
    }))
    .filter((section) => section.items.length > 0)
  return dangerItems.length
    ? [{ key: 'danger', label: tx('admin.settings.dangerZone', 'Critical switches'), items: dangerItems, danger: true }, ...rest]
    : rest
})

function matches(item: AdminSettingItem, sectionLabel: string): boolean {
  const q = query.value.trim().toLowerCase()
  if (!q) return true
  return [item.label, item.description ?? '', item.key, sectionLabel]
    .some((text) => text.toLowerCase().includes(q))
}

const searching = computed(() => query.value.trim().length > 0)

const visibleSections = computed<Section[]>(() => {
  if (searching.value) {
    return sections.value
      .map((section) => ({ ...section, items: section.items.filter((item) => matches(item, section.label)) }))
      .filter((section) => section.items.length > 0)
  }
  const active = sections.value.find((section) => section.key === activeGroup.value) ?? sections.value[0]
  return active ? [active] : []
})

const matchCount = computed(() =>
  searching.value ? visibleSections.value.reduce((sum, section) => sum + section.items.length, 0) : 0,
)

function navCount(section: Section): number {
  if (!searching.value) return section.items.length
  return section.items.filter((item) => matches(item, section.label)).length
}

function selectGroup(key: string): void {
  activeGroup.value = key
  query.value = ''
  const url = new URL(window.location.href)
  url.searchParams.set('group', key)
  window.history.replaceState(window.history.state, '', url)
}

/** AI 子组固定顺序，其余子组按出现顺序跟在后面 */
const SUBGROUP_ORDER = ['quota', 'search', 'assistant', 'agent', 'model']

interface Block {
  subgroup: string | null
  items: AdminSettingItem[]
}

function blocksOf(section: Section): Block[] {
  const bySubgroup = new Map<string | null, AdminSettingItem[]>()
  for (const item of section.items) {
    const key = item.subgroup || null
    bySubgroup.set(key, [...(bySubgroup.get(key) ?? []), item])
  }
  const keys = [...bySubgroup.keys()].sort((a, b) => {
    const rank = (key: string | null) => (key === null ? -1 : SUBGROUP_ORDER.indexOf(key) === -1 ? 99 : SUBGROUP_ORDER.indexOf(key))
    return rank(a) - rank(b)
  })
  return keys.map((key) => ({ subgroup: key, items: bySubgroup.get(key)! }))
}

function subgroupLabel(subgroup: string): string {
  return tx(`admin.settings.subgroup.${subgroup}`, subgroup)
}

function draftOf(item: AdminSettingItem): string {
  return drafts.value[item.key] ?? item.value ?? ''
}

function isDirty(item: AdminSettingItem): boolean {
  return draftOf(item) !== (item.value ?? '')
}

const dirtyItems = computed(() => items.value.filter((item) => isDirty(item)))

function sectionDirty(section: Section): number {
  return section.items.filter((item) => isDirty(item)).length
}

function setDraft(key: string, value: string): void {
  drafts.value = { ...drafts.value, [key]: value }
}

function discardAll(): void {
  drafts.value = {}
}

/** 枚举控件：新后端 type=ENUM；旧后端 STRING+白名单也按枚举渲染，不再自由文本 */
function isEnum(item: AdminSettingItem): boolean {
  return item.type === 'ENUM' || (item.type === 'STRING' && (item.allowedValues?.length ?? 0) > 0)
}

function optionLabel(value: string): string {
  return tx(`admin.settings.option.${value}`, value)
}

function boolValue(item: AdminSettingItem): boolean {
  return draftOf(item) === 'true'
}

async function onBoolChange(item: AdminSettingItem, value: boolean | string | number): Promise<void> {
  const next = value ? 'true' : 'false'
  if (item.dangerous && next !== (item.value ?? '')) {
    try {
      await ElMessageBox.confirm(
        tx('admin.settings.dangerConfirm', 'This is a critical switch. Apply the change after saving?'),
        item.label,
        { type: 'warning', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') },
      )
    } catch {
      return
    }
  }
  setDraft(item.key, next)
}

function onIntChange(item: AdminSettingItem, value: number | undefined): void {
  setDraft(item.key, value === undefined || value === null ? '' : String(value))
}

/** 搜索命中高亮：把文本切成命中/未命中片段 */
function segments(text: string): Array<{ text: string; hit: boolean }> {
  const q = query.value.trim()
  if (!q) return [{ text, hit: false }]
  const lower = text.toLowerCase()
  const needle = q.toLowerCase()
  const parts: Array<{ text: string; hit: boolean }> = []
  let index = 0
  for (;;) {
    const found = lower.indexOf(needle, index)
    if (found === -1) break
    if (found > index) parts.push({ text: text.slice(index, found), hit: false })
    parts.push({ text: text.slice(found, found + needle.length), hit: true })
    index = found + needle.length
  }
  if (index < text.length) parts.push({ text: text.slice(index), hit: false })
  return parts.length ? parts : [{ text, hit: false }]
}

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    groups.value = await listAdminSettings()
    drafts.value = {}
    if (!sections.value.some((section) => section.key === activeGroup.value)) {
      activeGroup.value = sections.value[0]?.key ?? ''
    }
  } catch (cause) {
    error.value = resolveErrorMessage(cause, t('admin.settings.loadFailed'))
  } finally {
    loading.value = false
  }
}

/** 统一保存：全部草稿一次提交（后端批量接口），不再逐项保存 */
async function saveAll(): Promise<void> {
  if (!canWrite.value || dirtyItems.value.length === 0) return
  savingAll.value = true
  try {
    const updated = await updateAdminSettings(
      dirtyItems.value.map((item) => ({ key: item.key, value: draftOf(item) })),
    )
    updated.forEach(applyUpdated)
    void site.load(true)
    ElMessage.success(t('admin.settings.savedCount', { n: updated.length }))
  } catch (cause) {
    ElMessage.error(resolveErrorMessage(cause, t('admin.settings.saveFailed')))
  } finally {
    savingAll.value = false
  }
}

function applyUpdated(updated: AdminSettingItem): void {
  groups.value = groups.value.map((group) => ({
    ...group,
    items: group.items.map((item) => (item.key === updated.key ? { ...item, ...updated } : item)),
  }))
  const next = { ...drafts.value }
  delete next[updated.key]
  drafts.value = next
}

async function resetOne(item: AdminSettingItem): Promise<void> {
  if (!canWrite.value) return
  try {
    await ElMessageBox.confirm(
      t('admin.settings.resetConfirm', { label: item.label, value: item.defaultValue }),
      t('admin.settings.reset'),
      { type: 'warning', confirmButtonText: t('admin.settings.reset'), cancelButtonText: t('common.cancel') },
    )
  } catch {
    return
  }
  savingKeys.value = [...savingKeys.value, item.key]
  try {
    const updated = await resetAdminSetting(item.key)
    applyUpdated(updated)
    void site.load(true)
    ElMessage.success(t('admin.settings.resetDone'))
  } catch (cause) {
    ElMessage.error(resolveErrorMessage(cause, t('admin.settings.resetFailed')))
  } finally {
    savingKeys.value = savingKeys.value.filter((key) => key !== item.key)
  }
}

async function openHistory(key: string | null): Promise<void> {
  historyKey.value = key
  historyPage.value = 1
  historyOpen.value = true
  await loadHistory()
}

async function loadHistory(): Promise<void> {
  historyLoading.value = true
  try {
    const data = await listAdminSettingHistory({
      key: historyKey.value ?? undefined,
      page: historyPage.value,
      size: historySize,
    })
    historyItems.value = data.items
    historyTotal.value = data.total
  } catch (cause) {
    ElMessage.error(resolveErrorMessage(cause, t('admin.settings.historyLoadFailed')))
    historyItems.value = []
    historyTotal.value = 0
  } finally {
    historyLoading.value = false
  }
}

function labelOf(key: string): string {
  return items.value.find((item) => item.key === key)?.label ?? key
}

/** 未保存离开提醒：刷新/关页走 beforeunload，站内跳转走路由守卫 */
function onBeforeUnload(event: BeforeUnloadEvent): void {
  if (dirtyItems.value.length > 0) event.preventDefault()
}

onBeforeRouteLeave(async () => {
  if (dirtyItems.value.length === 0) return true
  try {
    await ElMessageBox.confirm(
      tx('admin.settings.unsavedLeave', 'You have unsaved changes. Leave without saving?'),
      tx('admin.settings.unsavedTitle', 'Unsaved changes'),
      { type: 'warning', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') },
    )
    return true
  } catch {
    return false
  }
})

onMounted(() => {
  window.addEventListener('beforeunload', onBeforeUnload)
  void load()
})
onBeforeUnmount(() => window.removeEventListener('beforeunload', onBeforeUnload))
</script>

<template>
  <section class="admin-settings">
    <header class="admin-section-head">
      <div>
        <h2 class="admin-section-title">{{ t('admin.layout.settings') }}</h2>
        <p class="admin-section-subtitle">{{ t('admin.settings.subtitle') }}</p>
      </div>
      <div class="admin-settings__head-actions">
        <el-input
          v-model="query"
          class="admin-settings__search"
          clearable
          :prefix-icon="Search"
          :placeholder="tx('admin.settings.searchPlaceholder', 'Search settings')"
        />
        <el-button :icon="Timer" @click="openHistory(null)">{{ t('admin.settings.history') }}</el-button>
        <el-button :icon="Refresh" :loading="loading" @click="load">{{ t('common.refresh') }}</el-button>
      </div>
    </header>

    <el-alert
      v-if="!canWrite"
      class="admin-settings__readonly"
      type="info"
      show-icon
      :closable="false"
      :title="t('admin.settings.readonly')"
    />

    <LoadingState v-if="loading && groups.length === 0" :rows="4" />
    <ErrorState v-else-if="error" :message="error" @retry="load" />
    <EmptyState v-else-if="groups.length === 0" :title="t('admin.settings.empty')" />

    <div v-else class="settings-layout">
      <nav class="settings-nav" :aria-label="tx('admin.settings.navLabel', 'Setting groups')">
        <button
          v-for="section in sections"
          :key="section.key"
          type="button"
          class="settings-nav__item"
          :class="{
            'is-active': !searching && visibleSections[0]?.key === section.key,
            'is-danger': section.danger,
            'is-dimmed': searching && navCount(section) === 0,
          }"
          @click="selectGroup(section.key)"
        >
          <el-icon v-if="section.danger" :size="14"><WarningFilled /></el-icon>
          <span class="settings-nav__label">{{ section.label }}</span>
          <span v-if="sectionDirty(section)" class="settings-nav__dirty" :title="tx('admin.settings.unsavedTitle', 'Unsaved changes')" />
          <span class="settings-nav__count">{{ navCount(section) }}</span>
        </button>
      </nav>

      <div class="settings-main">
        <p v-if="searching" class="settings-search-meta muted">
          {{ tx('admin.settings.searchResults', 'Matches') }} · {{ t('admin.settings.itemCount', { n: matchCount }) }}
        </p>
        <EmptyState v-if="searching && matchCount === 0" :title="t('admin.settings.empty')" />

        <article
          v-for="section in visibleSections"
          :key="section.key"
          class="settings-group isles-card"
          :class="{ 'settings-group--danger': section.danger }"
        >
          <header class="settings-group__head">
            <h3>
              <el-icon v-if="section.danger" :size="15"><WarningFilled /></el-icon>
              {{ section.label }}
            </h3>
            <span class="muted">{{ t('admin.settings.itemCount', { n: section.items.length }) }}</span>
          </header>

          <template v-for="block in blocksOf(section)" :key="block.subgroup ?? 'plain'">
            <h4 v-if="block.subgroup" class="settings-subgroup">{{ subgroupLabel(block.subgroup) }}</h4>

            <div
              v-for="item in block.items"
              :key="item.key"
              class="setting-row"
              :class="{ 'is-dirty': isDirty(item) }"
            >
              <div class="setting-row__meta">
                <div class="setting-row__title">
                  <strong>
                    <template v-for="(part, i) in segments(item.label)" :key="i">
                      <mark v-if="part.hit">{{ part.text }}</mark>
                      <template v-else>{{ part.text }}</template>
                    </template>
                  </strong>
                  <el-tag v-if="item.overridden" size="small" type="warning" effect="plain">
                    {{ t('admin.settings.overridden') }}
                  </el-tag>
                  <el-tag v-else size="small" type="info" effect="plain">{{ t('admin.settings.default') }}</el-tag>
                  <el-tag v-if="item.publicVisible" size="small" effect="plain">{{ t('admin.settings.public') }}</el-tag>
                </div>
                <p v-if="item.description" class="setting-row__desc">
                  <template v-for="(part, i) in segments(item.description)" :key="i">
                    <mark v-if="part.hit">{{ part.text }}</mark>
                    <template v-else>{{ part.text }}</template>
                  </template>
                </p>
                <p class="setting-row__key">
                  <code :title="item.key">{{ item.key }}</code>
                  <span class="muted">{{ t('admin.settings.defaultValue', { value: item.defaultValue || '—' }) }}</span>
                </p>
              </div>

              <div class="setting-row__control">
                <el-switch
                  v-if="item.type === 'BOOL'"
                  :model-value="boolValue(item)"
                  :disabled="!canWrite"
                  @update:model-value="onBoolChange(item, $event)"
                />
                <el-select
                  v-else-if="isEnum(item)"
                  :model-value="draftOf(item)"
                  :disabled="!canWrite"
                  class="setting-row__select"
                  @update:model-value="setDraft(item.key, String($event))"
                >
                  <el-option
                    v-for="option in item.allowedValues ?? []"
                    :key="option"
                    :label="optionLabel(option)"
                    :value="option"
                  />
                </el-select>
                <el-input-number
                  v-else-if="item.type === 'INT'"
                  :model-value="draftOf(item) === '' ? undefined : Number(draftOf(item))"
                  :min="item.minValue ?? undefined"
                  :max="item.maxValue ?? undefined"
                  :disabled="!canWrite"
                  controls-position="right"
                  class="setting-row__number"
                  @update:model-value="onIntChange(item, $event as number | undefined)"
                />
                <el-input
                  v-else
                  :model-value="draftOf(item)"
                  :disabled="!canWrite"
                  :maxlength="item.maxValue ?? undefined"
                  class="setting-row__input"
                  @update:model-value="setDraft(item.key, String($event))"
                />
              </div>

              <div class="setting-row__actions">
                <el-button size="small" link :disabled="!canWrite || !item.overridden" :loading="savingKeys.includes(item.key)" @click="resetOne(item)">
                  {{ t('admin.settings.reset') }}
                </el-button>
                <el-button size="small" link @click="openHistory(item.key)">{{ t('admin.settings.historyShort') }}</el-button>
              </div>
            </div>
          </template>
        </article>
      </div>
    </div>

    <div v-if="dirtyItems.length" class="settings-savebar">
      <span>{{ tx('admin.settings.unsavedCount', 'Unsaved changes') }} ({{ dirtyItems.length }})</span>
      <el-button :disabled="savingAll" @click="discardAll">{{ tx('admin.settings.discard', 'Discard') }}</el-button>
      <el-button type="primary" :disabled="!canWrite" :loading="savingAll" @click="saveAll">
        {{ t('admin.settings.saveAll') }} ({{ dirtyItems.length }})
      </el-button>
    </div>

    <el-drawer v-model="historyOpen" :title="t('admin.settings.historyTitle')" size="520px" append-to-body>
      <div class="history-head">
        <el-tag v-if="historyKey" closable effect="plain" @close="openHistory(null)">
          {{ labelOf(historyKey) }}
        </el-tag>
        <span v-else class="muted">{{ t('admin.settings.historyAll') }}</span>
        <el-button size="small" link :loading="historyLoading" @click="loadHistory">{{ t('common.refresh') }}</el-button>
      </div>

      <el-skeleton v-if="historyLoading && historyItems.length === 0" :rows="5" animated />
      <el-empty v-else-if="historyItems.length === 0" :description="t('admin.settings.historyEmpty')" />
      <ul v-else class="history-list">
        <li v-for="entry in historyItems" :key="entry.id" class="history-item">
          <p class="history-item__head">
            <strong>{{ labelOf(entry.key) }}</strong>
            <span class="muted">{{ formatDateTime(entry.createdAt) }}</span>
          </p>
          <p class="history-item__change">
            <span class="history-item__old">{{ entry.oldValue || '—' }}</span>
            <span aria-hidden="true">→</span>
            <span class="history-item__new">{{ entry.newValue || '—' }}</span>
          </p>
          <p class="history-item__meta muted">
            {{ t('admin.settings.historyActor', { name: entry.actorName || entry.actorId || t('common.unknown') }) }}
            <template v-if="entry.ip"> · {{ entry.ip }}</template>
          </p>
        </li>
      </ul>

      <el-pagination
        v-if="historyTotal > historySize"
        v-model:current-page="historyPage"
        class="history-pager"
        :page-size="historySize"
        layout="prev, pager, next"
        :total="historyTotal"
        @current-change="loadHistory"
      />
    </el-drawer>
  </section>
</template>

<style scoped lang="scss">
.admin-section-head {
  display: flex;
  gap: var(--isles-space-3);
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: var(--isles-space-4);
}

.admin-section-title {
  font-size: var(--isles-font-lg);
  font-weight: 600;
}

.admin-section-subtitle {
  margin-top: var(--isles-space-1);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-sm);
}

.admin-settings__head-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
}

.admin-settings__search {
  width: 220px;
}

.admin-settings__readonly {
  margin-bottom: var(--isles-space-3);
}

.settings-layout {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr);
  gap: var(--isles-space-4);
  align-items: start;
}

.settings-nav {
  position: sticky;
  top: var(--isles-space-4);
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--isles-space-2);
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-md);
}

.settings-nav__item {
  display: flex;
  gap: var(--isles-space-2);
  align-items: center;
  padding: var(--isles-space-2);
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
  text-align: left;
  background: transparent;
  border: none;
  border-radius: var(--isles-radius-sm);
  cursor: pointer;

  &:hover {
    background: var(--isles-hover);
    color: var(--isles-text);
  }

  &.is-active {
    background: var(--isles-primary-soft);
    color: var(--isles-primary);
    font-weight: 600;
  }

  &.is-danger {
    color: var(--isles-danger-text);
  }

  &.is-dimmed {
    opacity: 0.45;
  }
}

.settings-nav__label {
  flex: 1;
  min-width: 0;
}

.settings-nav__dirty {
  width: 7px;
  height: 7px;
  background: var(--isles-accent);
  border-radius: var(--isles-radius-pill);
}

.settings-nav__count {
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.settings-main {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-4);
  min-width: 0;
}

.settings-search-meta {
  font-size: var(--isles-font-sm);
}

.settings-group {
  padding: var(--isles-space-4);
}

.settings-group--danger {
  background: var(--isles-danger-soft);
  border: 1px solid var(--isles-danger-border);
}

.settings-group__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding-bottom: var(--isles-space-2);
  border-bottom: 1px solid var(--isles-border);

  h3 {
    display: flex;
    gap: var(--isles-space-2);
    align-items: center;
    font-size: var(--isles-font-md);
    font-weight: 600;
  }
}

.settings-subgroup {
  margin-top: var(--isles-space-4);
  padding-bottom: var(--isles-space-1);
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
  font-weight: 600;
}

.setting-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 260px 110px;
  gap: var(--isles-space-3);
  align-items: center;
  padding: var(--isles-space-3) var(--isles-space-2);
  border-bottom: 1px dashed var(--isles-border);
  border-left: 3px solid transparent;
  border-radius: var(--isles-radius-sm);

  &:last-child {
    border-bottom: none;
  }

  &.is-dirty {
    background: var(--isles-accent-soft);
    border-left-color: var(--isles-accent);
  }

  mark {
    padding: 0 1px;
    color: inherit;
    background: var(--isles-warning-soft);
    border-radius: 2px;
  }
}

.setting-row__title {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
}

.setting-row__desc {
  margin-top: 2px;
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
}

.setting-row__key {
  display: flex;
  gap: var(--isles-space-2);
  margin-top: 2px;
  font-size: var(--isles-font-xs);

  code {
    color: var(--isles-text-muted);
    font-family: var(--isles-font-mono);
  }
}

.setting-row__control {
  display: flex;
  justify-content: flex-end;
}

.setting-row__select,
.setting-row__input,
.setting-row__number {
  width: 100%;
}

.setting-row__actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-1);
  justify-content: flex-end;
}

.settings-savebar {
  position: sticky;
  bottom: var(--isles-space-4);
  display: flex;
  gap: var(--isles-space-2);
  align-items: center;
  justify-content: flex-end;
  margin-top: var(--isles-space-4);
  padding: var(--isles-space-3) var(--isles-space-4);
  background: var(--isles-surface);
  border: 1px solid var(--isles-border-strong);
  border-radius: var(--isles-radius-md);
  box-shadow: 0 8px 24px var(--isles-mask);

  span {
    margin-right: auto;
    color: var(--isles-text-secondary);
    font-size: var(--isles-font-sm);
  }
}

.history-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--isles-space-3);
}

.history-list {
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-3);
}

.history-item {
  padding-bottom: var(--isles-space-3);
  border-bottom: 1px dashed var(--isles-border);
}

.history-item__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  font-size: var(--isles-font-sm);
}

.history-item__change {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  margin-top: 2px;
  font-size: var(--isles-font-sm);
}

.history-item__old {
  color: var(--isles-text-muted);
  text-decoration: line-through;
}

.history-item__new {
  color: var(--isles-primary);
  font-weight: 600;
}

.history-item__meta {
  margin-top: 2px;
  font-size: var(--isles-font-xs);
}

.history-pager {
  margin-top: var(--isles-space-4);
  justify-content: center;
}

@media (max-width: 900px) {
  .settings-layout {
    grid-template-columns: 1fr;
  }

  .settings-nav {
    position: static;
    flex-direction: row;
    flex-wrap: wrap;
  }

  .setting-row {
    grid-template-columns: 1fr;
    align-items: stretch;
  }

  .setting-row__control,
  .setting-row__actions {
    justify-content: flex-start;
  }
}
</style>
