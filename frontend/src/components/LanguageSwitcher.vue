<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { ArrowDown, Check } from '@element-plus/icons-vue'
import { SUPPORTED_LOCALES, setLocale, type AppLocale } from '@/i18n'

withDefaults(defineProps<{ placement?: 'top-start' | 'bottom-end' }>(), { placement: 'top-start' })

const { t, locale } = useI18n()

/** 语言原生名：菜单里始终以该语言自身写法展示，不随当前界面语言翻译 */
const LANGUAGE_LABELS = computed<Record<AppLocale, string>>(() => ({
  'zh-CN': t('nav.languageNameZh'),
  'en-US': t('nav.languageNameEn'),
}))
const currentLanguageLabel = computed(
  () => LANGUAGE_LABELS.value[locale.value as AppLocale] ?? LANGUAGE_LABELS.value['zh-CN'],
)

function handleLanguageCommand(command: string | number | object): void {
  if (typeof command !== 'string') return
  if (!(SUPPORTED_LOCALES as readonly string[]).includes(command)) return
  const next = command as AppLocale
  if (next === locale.value) return
  setLocale(next)
  ElMessage.success(next === 'zh-CN' ? t('nav.switchedZh') : t('nav.switchedEn'))
}
</script>

<template>
  <el-dropdown trigger="click" :placement="placement" @command="handleLanguageCommand">
    <button type="button" class="language-entry" :aria-label="t('nav.language')">
      <span>{{ currentLanguageLabel }}</span>
      <el-icon :size="14" class="language-entry__caret"><ArrowDown /></el-icon>
    </button>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item
          v-for="item in SUPPORTED_LOCALES"
          :key="item"
          :command="item"
          :class="{ 'is-current-language': item === locale }"
        >
          <span class="language-option">
            <el-icon v-if="item === locale" :size="14"><Check /></el-icon>
            <span v-else class="language-option__placeholder" />
            {{ LANGUAGE_LABELS[item as AppLocale] }}
          </span>
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<style scoped lang="scss">
.language-entry {
  display: flex;
  gap: var(--isles-space-2);
  align-items: center;
  justify-content: space-between;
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

  &:hover {
    color: var(--isles-text);
    background: var(--isles-hover);
    border-color: var(--isles-border);
  }

  &:focus-visible {
    outline: 2px solid var(--isles-primary);
    outline-offset: 2px;
  }
}

.language-entry__caret {
  flex: none;
  color: var(--isles-text-muted);
}

.language-option {
  display: inline-flex;
  gap: var(--isles-space-2);
  align-items: center;
}

.language-option__placeholder {
  width: 14px;
}

.is-current-language {
  color: var(--isles-primary);
  font-weight: 600;
}
</style>
