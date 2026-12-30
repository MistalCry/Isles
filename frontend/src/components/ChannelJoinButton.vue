<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'

const { t } = useI18n()

const props = withDefaults(
  defineProps<{
    joined?: boolean
    joining?: boolean
    disabled?: boolean
    privateChannel?: boolean
    size?: 'sm' | 'md' | 'lg'
    tone?: 'primary' | 'secondary' | 'accent'
    block?: boolean
  }>(),
  {
    joined: false,
    joining: false,
    disabled: false,
    privateChannel: false,
    size: 'md',
    tone: 'primary',
    block: false,
  },
)

const emit = defineEmits<{ join: [] }>()

const label = computed(() =>
  props.privateChannel ? t('channel.card.apply') : t('userCard.joinChannel'),
)
const effectiveTone = computed(() => (props.privateChannel ? 'secondary' : props.tone))
const buttonType = computed(() => (effectiveTone.value === 'primary' ? 'primary' : 'default'))
const buttonSize = computed(() => (props.size === 'sm' ? 'small' : props.size === 'lg' ? 'large' : 'default'))
</script>

<template>
  <el-tag
    v-if="joined"
    class="join-button__tag"
    :class="[`join-button--${size}`, { 'join-button--block': block }]"
    type="success"
    effect="plain"
    round
  >
    {{ t('channel.joined') }}
  </el-tag>
  <el-button
    v-else
    class="join-button"
    :class="[`join-button--${size}`, `join-button--${effectiveTone}`, { 'join-button--block': block }]"
    :type="buttonType"
    :size="buttonSize"
    :loading="joining"
    :disabled="disabled || joining"
    @click="emit('join')"
  >
    {{ label }}
  </el-button>
</template>

<style scoped lang="scss">
.join-button {
  margin-left: 0;
  font-weight: 500;

  &--block {
    width: 100%;
  }

  &--sm {
    min-height: 32px;
    padding: 0 var(--isles-space-3);
    font-size: var(--isles-font-sm);
  }

  &--md {
    min-height: 36px;
    padding: 0 var(--isles-space-4);
    font-size: var(--isles-font-base);
  }

  &--lg {
    min-height: var(--isles-touch-target);
    padding: 0 var(--isles-space-5);
    font-size: 15px;
  }

  &--secondary {
    --el-button-bg-color: var(--isles-surface);
    --el-button-border-color: var(--isles-border-strong);
    --el-button-text-color: var(--isles-primary);
    --el-button-hover-bg-color: var(--isles-primary-soft);
    --el-button-hover-border-color: var(--isles-primary);
    --el-button-hover-text-color: var(--isles-primary);
    --el-button-active-bg-color: var(--isles-primary-soft);
    --el-button-active-border-color: var(--isles-primary-strong);
    --el-button-active-text-color: var(--isles-primary-strong);
  }

  &--accent {
    --el-button-bg-color: var(--isles-accent-solid);
    --el-button-border-color: var(--isles-accent-solid);
    --el-button-text-color: #fff;
    --el-button-hover-bg-color: #9f3f18;
    --el-button-hover-border-color: #9f3f18;
    --el-button-hover-text-color: #fff;
    --el-button-active-bg-color: #8c3513;
    --el-button-active-border-color: #8c3513;
    --el-button-active-text-color: #fff;
  }

  &:focus-visible {
    outline: 2px solid var(--isles-focus-ring);
    outline-offset: 2px;
  }
}

.join-button__tag {
  margin-left: 0;

  &--block {
    display: flex;
    justify-content: center;
    width: 100%;
  }
}
</style>
