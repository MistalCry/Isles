<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { Moon, Sunny } from '@element-plus/icons-vue'
import { useThemeStore } from '@/stores/theme'

withDefaults(defineProps<{ compact?: boolean }>(), { compact: false })

const { t } = useI18n()
const themeStore = useThemeStore()

const label = computed(() =>
  themeStore.isDark ? t('theme.toggleToLight') : t('theme.toggleToDark'),
)
const visibleText = computed(() =>
  themeStore.isDark ? t('theme.light') : t('theme.dark'),
)
</script>

<template>
  <button
    type="button"
    class="theme-toggle"
    :class="{ 'theme-toggle--compact': compact }"
    :aria-label="label"
    :title="label"
    @click="themeStore.toggle()"
  >
    <el-icon :size="16" aria-hidden="true">
      <Sunny v-if="themeStore.isDark" />
      <Moon v-else />
    </el-icon>
    <span v-if="!compact">{{ visibleText }}</span>
  </button>
</template>

<style scoped lang="scss">
.theme-toggle {
  display: inline-flex;
  gap: var(--isles-space-2);
  align-items: center;
  justify-content: flex-start;
  width: 100%;
  min-height: 36px;
  padding: 6px 10px;
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--isles-radius-md);
  cursor: pointer;
  transition:
    background 0.15s ease,
    color 0.15s ease,
    border-color 0.15s ease;

  .el-icon {
    flex: none;
    color: var(--isles-text-muted);
  }

  &:hover {
    color: var(--isles-text);
    background: var(--isles-hover);
    border-color: var(--isles-border);

    .el-icon {
      color: var(--isles-primary);
    }
  }
}

.theme-toggle--compact {
  justify-content: center;
  width: 36px;
  height: 36px;
  min-height: 36px;
  padding: 0;
}
</style>
