<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed } from 'vue'
import type { TrendPoint } from '@/types/models'

const { t } = useI18n()

const props = withDefaults(
  defineProps<{
    points: TrendPoint[]
    metric?: 'visits' | 'posts' | 'members' | 'newMembers' | 'interactions' | 'activeRate'
    label?: string
  }>(),
  {
    metric: 'visits',
    label: '',
  },
)

const values = computed(() => props.points.map((point) => Number(point[props.metric] ?? 0)))
const maxValue = computed(() => Math.max(0, ...values.value))
function formatMetric(value: number): string {
  return props.metric === 'activeRate' ? `${(100 * value).toFixed(1)}%` : String(value)
}
const bars = computed(() =>
  props.points.map((point, index) => ({
    date: point.date,
    label: point.date ? point.date.slice(5) : t('manage.stats.dayN', { n: index + 1 }),
    value: formatMetric(values.value[index] ?? 0),
    height: `${Math.round(((values.value[index] ?? 0) / (maxValue.value || 1)) * 100)}%`,
  })),
)
</script>

<template>
  <div class="trend-chart">
    <div class="trend-chart__head">
      <strong>{{ label || t('manage.stats.trend') }}</strong>
      <span class="muted">{{ t('manage.stats.peak', { value: formatMetric(maxValue) }) }}</span>
    </div>
    <div v-if="points.length > 0" class="trend-chart__bars" role="img" :aria-label="t('common.trendChart', { label: label || t('manage.stats.trend') })">
      <div v-for="bar in bars" :key="bar.label + bar.value" class="trend-chart__bar">
        <span class="trend-chart__value">{{ bar.value }}</span>
        <span class="trend-chart__column" :style="{ height: bar.height }" />
        <span class="trend-chart__label">{{ bar.label }}</span>
      </div>
    </div>
    <p v-else class="muted trend-chart__empty">{{ t('manage.stats.empty') }}</p>
  </div>
</template>

<style scoped lang="scss">
.trend-chart__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--isles-space-3);
  font-size: var(--isles-font-sm);
}

.trend-chart__bars {
  display: flex;
  gap: var(--isles-space-2);
  align-items: flex-end;
  height: 170px;
  overflow-x: auto;
}

.trend-chart__bar {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
  min-width: 38px;
  height: 100%;
}

.trend-chart__value {
  margin-bottom: 2px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
}

.trend-chart__column {
  width: 60%;
  flex: none;
  max-height: calc(100% - 40px);
  background: linear-gradient(180deg, var(--isles-primary), var(--isles-primary-soft));
  border-radius: 4px 4px 0 0;
}

.trend-chart__label {
  margin-top: 4px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  white-space: nowrap;
}

.trend-chart__empty {
  font-size: var(--isles-font-xs);
}
</style>
