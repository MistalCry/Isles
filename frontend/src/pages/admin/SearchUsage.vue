<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import type { AiModel } from '@/api/ai'
import { http, resolveErrorMessage } from '@/api/client'

defineProps<{ models: AiModel[] }>()
const { t } = useI18n()
interface Report {
  provider: string
  daily: number
  monthly: number
  totals: { today: number; milli: number; input: number; output: number }
  recent: { time: string; origin: string; route: string; model?: string; strategy?: string; outcome: string; hits: number; milli: number }[]
}
interface Preview {
  route: string
  reason: string
  model: string
  results: { url: string; title: string }[]
}
const report = ref<Report>()
const preview = ref<Preview>()
const query = ref('')
const selected = ref('')
const busy = ref(false)
const error = ref('')
const labels: Record<string, string> = {
  NATIVE: 'admin.search.nativeRoute', DEFAULT: 'admin.search.defaultRoute',
  SITE: 'admin.search.site', CACHE: 'admin.search.cache', SEARXNG: 'admin.search.providerWeb',
}
const outcomeLabels: Record<string, string> = {
  OK: 'admin.search.outcomeOk', EMPTY: 'admin.search.outcomeEmpty',
  ERROR: 'admin.search.outcomeError', HIT: 'admin.search.outcomeHit',
  UNAVAILABLE: 'admin.search.outcomeUnavailable',
  DISABLED_OR_PRIVATE: 'admin.search.outcomeDisabled',
}
function label(route: string) {
  return labels[route] ? t(labels[route]) : t('common.unknown')
}
function providerLabel(provider: string) {
  const value = provider.trim().toUpperCase()
  if (!value || value === 'NONE' || value === 'OFF' || value === 'DISABLED') {
    return t('admin.search.providerOff')
  }
  return t('admin.search.providerWeb')
}
function outcomeLabel(outcome: string) {
  const key = outcomeLabels[outcome.trim().toUpperCase()]
  return key ? t(key) : t('common.unknown')
}
async function refresh(test = false) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    if (test) {
      preview.value = undefined
      preview.value = (await http.post<Preview>('/admin/ai/search/test', {
        query: query.value.trim(), modelConfigId: selected.value || null,
      }, { timeout: 90000 })).data
    }
    report.value = (await http.get<Report>('/admin/ai/search/usage')).data
  } catch (e) {
    error.value = resolveErrorMessage(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <details class="search-usage" @toggle="($event.target as HTMLDetailsElement).open && refresh()">
    <summary>{{ t('admin.search.usage') }}</summary>
    <p v-if="report">
      {{ providerLabel(report.provider) }} · {{ t('admin.search.budget', {
        n: report.totals.today, limit: report.daily, fee: (report.totals.milli / 1000).toFixed(3),
        max: report.monthly, input: report.totals.input, output: report.totals.output,
      }) }}
    </p>
    <p>{{ t('admin.search.notice') }}</p>
    <form @submit.prevent="query.trim() && refresh(true)">
      <el-select v-model="selected" clearable :placeholder="t('admin.search.def')">
        <el-option v-for="model in models.filter(m => m.enabled)" :key="model.id" :label="model.name" :value="model.id" />
      </el-select>
      <el-input v-model="query" maxlength="180" :placeholder="t('admin.search.query')" />
      <el-button native-type="submit" :loading="busy" :disabled="!query.trim()">{{ t('admin.search.test') }}</el-button>
      <el-button :disabled="busy" @click="refresh()">{{ t('common.refresh') }}</el-button>
    </form>
    <p v-if="error" role="alert">{{ error }}</p>
    <template v-if="preview">
      <p>{{ label(preview.route) }}</p>
      <a v-for="item in preview.results" :key="item.url" :href="item.url" target="_blank" rel="noopener noreferrer">{{ item.title || item.url }}</a>
    </template>
    <div v-if="report?.recent.length" class="scroll">
      <table>
        <thead><tr><th v-for="key in ['time','source','route','model','status','hits','fee']" :key="key">{{ t(`admin.search.${key}`) }}</th></tr></thead>
        <tbody><tr v-for="(row, index) in report.recent" :key="index">
          <td>{{ row.time }}</td><td>{{ row.origin }}</td><td>{{ label(row.route) }}</td>
          <td>{{ row.model }} {{ row.strategy }}</td><td>{{ outcomeLabel(row.outcome) }}</td>
          <td>{{ row.hits }}</td><td>¥{{ (row.milli / 1000).toFixed(3) }}</td>
        </tr></tbody>
      </table>
    </div>
  </details>
</template>

<style scoped>
.search-usage { margin-block: 16px; font-size: 14px; min-width: 0; }
summary { cursor: pointer; font-weight: 600; }
form { display: flex; gap: 8px; flex-wrap: wrap; }
.el-input { flex: 1 1 200px; }
.el-select { width: 190px; }
a { display: block; margin-block: 8px; overflow-wrap: anywhere; color: var(--el-color-primary); }
.scroll { overflow-x: auto; margin-top: 16px; }
table { width: 100%; text-align: left; white-space: nowrap; border-collapse: collapse; }
td, th { padding: 8px; border-bottom: 1px solid var(--el-border-color); }
</style>
