<script setup lang="ts">
withDefaults(
  defineProps<{
    rows?: number
    tip?: string
  }>(),
  {
    rows: 3,
    tip: '',
  },
)
</script>

<template>
  <!-- 只用骨架一种提示：tip 仅保留给读屏（骨架+文字双提示是重复信息）；骨架按列表卡片形状排，切换真实卡片时跳动更小 -->
  <div class="loading-state" role="status" aria-live="polite" :aria-label="tip || undefined">
    <span v-if="tip" class="loading-state__sr-only">{{ tip }}</span>
    <div v-for="row in rows" :key="row" class="loading-state__row" aria-hidden="true">
      <span class="loading-state__avatar" />
      <div class="loading-state__lines">
        <span class="loading-state__line loading-state__line--title" />
        <span class="loading-state__line" />
        <span class="loading-state__line loading-state__line--short" />
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.loading-state {
  padding: var(--isles-space-2) var(--isles-space-5);
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: var(--isles-radius-lg);
}

.loading-state__row {
  display: flex;
  gap: var(--isles-space-3);
  align-items: flex-start;
  padding: var(--isles-space-4) 0;
}

.loading-state__row + .loading-state__row {
  border-top: 1px solid var(--isles-border);
}

.loading-state__avatar {
  flex: none;
  width: 36px;
  height: 36px;
  border-radius: 50%;
}

.loading-state__lines {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: var(--isles-space-2);
  min-width: 0;
  padding-top: var(--isles-space-1);
}

.loading-state__line {
  width: 88%;
  height: 12px;
  border-radius: var(--isles-radius-pill);
}

.loading-state__line--title {
  width: 42%;
  height: 14px;
}

.loading-state__line--short {
  width: 64%;
}

.loading-state__avatar,
.loading-state__line {
  background: linear-gradient(
    90deg,
    var(--isles-skeleton-base) 25%,
    var(--isles-skeleton-highlight) 50%,
    var(--isles-skeleton-base) 75%
  );
  background-size: 200% 100%;
  animation: loading-state-shimmer 1.4s ease-in-out infinite;
}

@keyframes loading-state-shimmer {
  from {
    background-position: 200% 0;
  }
  to {
    background-position: -200% 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .loading-state__avatar,
  .loading-state__line {
    animation: none;
  }
}

.loading-state__sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}
</style>
