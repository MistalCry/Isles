<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { resolveErrorMessage } from '@/api/client'
import { validateNickname, validatePassword, validateUsername } from '@/utils/validators'
import { APP_NAME } from '@/constants/app'
import { useSiteStore } from '@/stores/site'
import AuthLayout from '@/layouts/AuthLayout.vue'

const { t } = useI18n()

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const site = useSiteStore()
/** 平台关闭注册时直接拦住，避免填完表单才报错 */
const registrationEnabled = computed(() => site.config.registrationEnabled)

const formRef = ref<FormInstance>()
const submitting = ref(false)
const errorMessage = ref('')

const form = reactive({
  username: '',
  nickname: '',
  password: '',
  confirmPassword: '',
  agree: false,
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
  nickname: [
    {
      validator: (_rule, value, callback) => {
        const message = validateNickname(String(value ?? ''))
        if (message) callback(new Error(message))
        else callback()
      },
      trigger: 'blur',
    },
  ],
  password: [
    { required: true, message: t('auth.register.passwordRequired'), trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        const message = validatePassword(String(value ?? ''))
        if (message) callback(new Error(message))
        else callback()
      },
      trigger: 'blur',
    },
  ],
  confirmPassword: [
    { required: true, message: t('auth.register.confirmRequired'), trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) callback(new Error(t('auth.register.passwordMismatch')))
        else callback()
      },
      trigger: 'blur',
    },
  ],
  agree: [
    {
      validator: (_rule, value, callback) => {
        if (value !== true) callback(new Error(t('auth.register.termsRequired')))
        else callback()
      },
      trigger: 'change',
    },
  ],
}

async function handleSubmit(): Promise<void> {
  if (submitting.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  errorMessage.value = ''
  try {
    await auth.register({
      username: form.username.trim(),
      password: form.password,
      nickname: form.nickname.trim() || undefined,
    })
    ElMessage.success(t('auth.register.success'))
    await router.replace(redirectTarget.value)
  } catch (err) {
    errorMessage.value = resolveErrorMessage(err, t('auth.register.failed'))
  } finally {
    submitting.value = false
  }
}

function showPolicyTip(): void {
  ElMessage.info(t('auth.register.termsHint'))
}
</script>

<template>
  <AuthLayout>
    <div class="auth-card">
      <header class="auth-card__header">
        <h1>{{ t('auth.register.title', { app: APP_NAME }) }}</h1>
        <p>{{ t('auth.register.subtitle') }}</p>
      </header>

      <el-alert
        v-if="!registrationEnabled"
        :title="t('auth.register.closedTitle')"
        :description="t('auth.register.closedHint')"
        type="warning"
        :closable="false"
        show-icon
        class="auth-card__alert"
      />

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
            :placeholder="t('auth.usernameHint')"
            autocomplete="username"
            name="username"
            enterkeyhint="next"
          />
        </el-form-item>
        <el-form-item :label="t('auth.nicknameOptional')" prop="nickname">
          <el-input
            v-model="form.nickname"
            maxlength="20"
            :placeholder="t('auth.nicknameHint')"
            autocomplete="nickname"
            name="nickname"
            enterkeyhint="next"
          />
        </el-form-item>
        <el-form-item :label="t('common.password')" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="t('auth.passwordHint')"
            autocomplete="new-password"
            name="new-password"
            enterkeyhint="next"
          />
        </el-form-item>
        <el-form-item :label="t('auth.confirmPassword')" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            show-password
            :placeholder="t('auth.confirmPasswordPlaceholder')"
            autocomplete="new-password"
            name="confirm-password"
            enterkeyhint="done"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>
        <el-form-item prop="agree">
          <el-checkbox v-model="form.agree">
            {{ t('auth.register.agreePrefix') }}
            <button type="button" class="link auth-card__policy" @click.prevent="showPolicyTip">
              {{ t('auth.register.terms') }}
            </button>
          </el-checkbox>
        </el-form-item>

        <el-button
          type="primary"
          class="auth-card__submit"
          :loading="submitting"
          :disabled="!registrationEnabled || submitting"
          native-type="submit"
        >
          {{ t('auth.register.submit') }}
        </el-button>
      </el-form>

      <p class="auth-card__switch">
        {{ t('auth.register.hasAccount') }}
        <RouterLink :to="{ name: 'login', query: route.query }" class="link">{{
          t('auth.register.toLogin')
        }}</RouterLink>
      </p>
      <RouterLink to="/feed" class="auth-card__back">{{ t('auth.login.browse') }}</RouterLink>
    </div>
  </AuthLayout>
</template>

<style scoped lang="scss">
.auth-card {
  width: 100%;
  max-width: 420px;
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

.auth-card :deep(.el-checkbox) {
  min-height: 44px;
  white-space: normal;
}

.auth-card :deep(.el-checkbox__label) {
  line-height: 1.55;
}

.auth-card__policy {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  padding: 0 2px;
  background: transparent;
  border: none;
  font-size: inherit;
  cursor: pointer;
}

.auth-card__policy:focus-visible {
  outline: 2px solid var(--isles-primary);
  outline-offset: 2px;
}
</style>
