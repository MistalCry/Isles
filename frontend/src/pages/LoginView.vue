<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { resolveErrorMessage } from '@/api/client'
import { validateUsername } from '@/utils/validators'
import AuthLayout from '@/layouts/AuthLayout.vue'

const { t } = useI18n()

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref<FormInstance>()
const submitting = ref(false)
const errorMessage = ref('')

const form = reactive({
  username: '',
  password: '',
})

const redirectTarget = computed(() => {
  const redirect = route.query.redirect
  return typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/feed'
})

const rules: FormRules = {
  username: [
    { required: true, message: t('auth.login.usernameRequired'), trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        const message = validateUsername(String(value ?? ''))
        if (message) callback(new Error(message))
        else callback()
      },
      trigger: 'blur',
    },
  ],
  password: [{ required: true, message: t('auth.login.passwordRequired'), trigger: 'blur' }],
}

async function handleSubmit(): Promise<void> {
  if (submitting.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  errorMessage.value = ''
  try {
    await auth.login({ username: form.username.trim(), password: form.password })
    ElMessage.success(t('auth.login.welcome'))
    await router.replace(redirectTarget.value)
  } catch (err) {
    errorMessage.value = resolveErrorMessage(err, t('auth.login.failed'))
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthLayout>
    <div class="auth-card">
      <header class="auth-card__header">
        <h1>{{ t('auth.login.welcome') }}</h1>
        <p>{{ t('auth.login.subtitle') }}</p>
      </header>

      <el-alert
        v-if="errorMessage"
        :title="errorMessage"
        type="error"
        :closable="false"
        show-icon
        class="auth-card__alert"
      />

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="handleSubmit">
        <el-form-item :label="t('common.username')" prop="username">
          <el-input
            v-model="form.username"
            :placeholder="t('auth.login.usernameRequired')"
            autocomplete="username"
            name="username"
            enterkeyhint="next"
          />
        </el-form-item>
        <el-form-item :label="t('common.password')" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="t('auth.login.passwordRequired')"
            autocomplete="current-password"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-button
          type="primary"
          class="auth-card__submit"
          :loading="submitting"
          :disabled="submitting"
          native-type="submit"
          >{{ t('common.login') }}</el-button
        >
      </el-form>

      <p class="auth-card__switch">
        {{ t('auth.login.noAccount') }}
        <RouterLink :to="{ name: 'register', query: route.query }" class="link">{{
          t('auth.login.registerNow')
        }}</RouterLink>
      </p>
      <RouterLink to="/feed" class="auth-card__back">{{ t('auth.login.browse') }}</RouterLink>
    </div>
  </AuthLayout>
</template>

<style scoped lang="scss">
.auth-card {
  width: 100%;
  max-width: 400px;
}

.auth-card__header {
  margin-bottom: var(--isles-space-6);

  h1 {
    margin: 0;
    color: var(--isles-text);
    font-size: clamp(26px, 3vw, 32px);
    font-weight: 700;
    line-height: 1.25;
  }

  p {
    margin: var(--isles-space-2) 0 0;
    color: var(--isles-text-muted);
    font-size: var(--isles-font-sm);
    line-height: 1.6;
  }
}

.auth-card__alert {
  margin-bottom: var(--isles-space-4);
}

.auth-card :deep(.el-form-item) {
  margin-bottom: var(--isles-space-5);
}

.auth-card :deep(.el-form-item__label) {
  padding-bottom: var(--isles-space-2);
  color: var(--isles-text-secondary);
  font-weight: 600;
  line-height: 1.4;
}

.auth-card :deep(.el-input__wrapper) {
  min-height: 48px;
  padding: 0 14px;
  background: var(--isles-surface);
  border-radius: var(--isles-radius-md);
  box-shadow: 0 0 0 1px var(--isles-border-strong) inset;
  transition: box-shadow 0.15s ease;
}

.auth-card :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px var(--isles-primary) inset;
}

.auth-card :deep(.el-input__wrapper.is-focus) {
  box-shadow:
    0 0 0 1px var(--isles-primary) inset,
    0 0 0 3px var(--isles-primary-soft);
}

.auth-card :deep(.el-input__inner) {
  color: var(--isles-text);
  font-size: 16px;
}

.auth-card :deep(.el-input__password) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  margin-right: -8px;
}

.auth-card :deep(.el-form-item.is-error .el-input__wrapper) {
  box-shadow: 0 0 0 1px var(--isles-danger, #c0392b) inset;
}

.auth-card :deep(.el-form-item__error) {
  padding-top: 6px;
  line-height: 1.45;
}

.auth-card__submit {
  width: 100%;
  min-height: 48px;
  margin-top: var(--isles-space-2);
  font-size: var(--isles-font-base, 15px);
  font-weight: 600;
  border-radius: var(--isles-radius-md);
}

.auth-card__submit:focus-visible,
.auth-card__switch a:focus-visible,
.auth-card__back:focus-visible {
  outline: 2px solid var(--isles-primary);
  outline-offset: 3px;
}

.auth-card__switch {
  margin: var(--isles-space-5) 0 0;
  color: var(--isles-text-secondary);
  font-size: var(--isles-font-sm);
  text-align: center;
}

.auth-card__switch a {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  padding: 0 4px;
  font-weight: 600;
}

.auth-card__back {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 44px;
  margin-top: var(--isles-space-2);
  color: var(--isles-text-muted);
  font-size: var(--isles-font-sm);
  text-align: center;
  text-decoration: none;
}

.auth-card__back:hover {
  color: var(--isles-primary);
}
</style>
