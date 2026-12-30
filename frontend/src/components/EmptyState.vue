<script setup lang="ts">
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
withDefaults(
  defineProps<{
    title?: string
    description?: string
    compact?: boolean
  }>(),
  {
    title: '',
    description: '',
    compact: false,
  },
)
</script>

<template>
  <div class="empty-state" :class="{ 'empty-state--compact': compact }">
    <div class="empty-state__mark" aria-hidden="true">
      <span class="empty-state__island" />
      <span class="empty-state__wave" />
    </div>
    <h3 class="empty-state__title">{{ title || t('empty.defaultTitle') }}</h3>
    <p v-if="description" class="empty-state__description">{{ description }}</p>
    <div v-if="$slots.action" class="empty-state__action">
      <slot name="action" />
    </div>
  </div>
</template>

<style scoped lang="scss">
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--isles-space-2);
  width: 100%;
  max-width: 440px;
  padding: var(--isles-space-8) var(--isles-space-6);
  margin: 0 auto;
  text-align: center;
  background: var(--isles-surface);
  border: 1px dashed var(--isles-border-strong);
  border-radius: var(--isles-radius-lg);
}

.empty-state--compact {
  max-width: 320px;
  padding: var(--isles-space-5) var(--isles-space-4);
  border: none;
  background: transparent;
}

.empty-state__mark {
  position: relative;
  width: 60px;
  height: 46px;
  margin-bottom: var(--isles-space-2);
}

.empty-state__island {
  position: absolute;
  left: 13px;
  top: 10px;
  width: 34px;
  height: 20px;
  background: linear-gradient(160deg, var(--isles-primary-soft), var(--isles-border));
  border-radius: 50% 50% 46% 46%;
}

.empty-state__wave {
  position: absolute;
  left: 4px;
  bottom: 6px;
  width: 52px;
  height: 9px;
  border-radius: var(--isles-radius-pill);
  background: repeating-linear-gradient(
    90deg,
    var(--isles-border-strong) 0 8px,
    transparent 8px 14px
  );
  opacity: 0.8;
}

.empty-state__title {
  font-size: var(--isles-font-md);
  font-weight: 600;
}

.empty-state__description {
  max-width: 360px;
  color: var(--isles-text-muted);
  font-size: var(--isles-font-sm);
}

.empty-state--compact .empty-state__mark {
  width: 48px;
  height: 38px;
  margin-bottom: var(--isles-space-1);
}

.empty-state--compact .empty-state__island {
  left: 10px;
  top: 8px;
  width: 28px;
  height: 16px;
}

.empty-state--compact .empty-state__wave {
  left: 3px;
  bottom: 4px;
  width: 42px;
  height: 8px;
}

.empty-state--compact .empty-state__title {
  font-size: var(--isles-font-base);
}

.empty-state--compact .empty-state__description {
  max-width: 280px;
  font-size: var(--isles-font-xs);
}

.empty-state__action {
  margin-top: var(--isles-space-3);
}

@media (max-width: 767px) {
  .empty-state {
    padding: var(--isles-space-6) var(--isles-space-4);
  }

  .empty-state--compact {
    padding: var(--isles-space-4) var(--isles-space-3);
  }
}
</style>
