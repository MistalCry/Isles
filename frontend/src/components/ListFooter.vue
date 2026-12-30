<script setup lang="ts">
import { useI18n } from 'vue-i18n'

/**
 * 列表底部统一规范（信息流类全站一致）：
 * - 还有更多：加载更多按钮（无限滚动哨兵由父级包裹本组件实现，按钮为兜底/无障碍入口）
 * - 加载更多失败：保留已加载列表，底部显示错误与重试，不整表替换为错误态
 * - 已到底：到底提示
 * 颜色只走设计令牌，深色模式自动适配。
 */
withDefaults(
  defineProps<{
    hasMore: boolean
    loading?: boolean
    /** 加载更多失败的错误信息；仅在已有列表内容时传入，首屏错误走 ErrorState */
    error?: string | null
    loadMoreLabel: string
    endLabel: string
  }>(),
  {
    loading: false,
    error: null,
  },
)

const emit = defineEmits<{
  loadMore: []
}>()

const { t } = useI18n()
</script>

<template>
  <div class="list-footer">
    <template v-if="error && !loading">
      <span class="list-footer__error" role="alert">{{ error }}</span>
      <el-button text type="primary" @click="emit('loadMore')">{{ t('common.retry') }}</el-button>
    </template>
    <el-button
      v-else-if="hasMore"
      text
      type="primary"
      :loading="loading"
      @click="emit('loadMore')"
    >
      {{ loadMoreLabel }}
    </el-button>
    <span v-else class="list-footer__end">{{ endLabel }}</span>
  </div>
</template>

<style scoped lang="scss">
.list-footer {
  display: flex;
  flex-wrap: wrap;
  gap: var(--isles-space-2);
  align-items: center;
  justify-content: center;
  padding: var(--isles-space-4) 0 var(--isles-space-6);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-xs);
  text-align: center;
}

.list-footer__error {
  color: var(--isles-danger, var(--isles-text-secondary));
}
</style>
