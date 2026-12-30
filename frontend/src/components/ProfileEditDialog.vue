<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import { usersApi } from '@/api'
import { resolveErrorMessage } from '@/api/client'
import { useAuthStore } from '@/stores/auth'
import { getSessionVersion } from '@/api/token'
import UserAvatar from '@/components/UserAvatar.vue'
import ImageCropUpload from '@/components/media/ImageCropUpload.vue'
import type { Gender } from '@/types/models'

const { t } = useI18n()

/**
 * 个人资料编辑（docs/03 FR-USER-01 / FR-NAV-03）：
 * 头像、昵称、签名、性别、地区；头像走 /media/upload 后回填 URL。
 */
const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; updated: [] }>()

const auth = useAuthStore()
const router = useRouter()
const saving = ref(false)
const accountBusy = ref(false)

async function manageAccount(action: 'export' | 'close'): Promise<void> {
  if (accountBusy.value || saving.value) return
  const session = getSessionVersion()
  accountBusy.value = true
  try {
    const closing = action === 'close'
    const title = closing ? t('profile.closeAccount') : t('profile.exportData')
    const { value } = await ElMessageBox.prompt(t('profile.passwordPrompt'), title, {
      inputType: 'password',
      inputValidator: password => Boolean(password) || t('profile.passwordPrompt'),
      confirmButtonText: t('common.confirm'),
      cancelButtonText: t('common.cancel'),
    })
    if (session !== getSessionVersion()) return
    if (closing) {
      await ElMessageBox.confirm(t('profile.closeConfirm'), title, {
        type: 'warning',
        confirmButtonText: title,
        cancelButtonText: t('common.cancel'),
        distinguishCancelAndClose: true,
      })
      if (session !== getSessionVersion()) return
      await usersApi.closeAccount(value)
      if (session !== getSessionVersion()) return
      visible.value = false
      auth.clearSession()
      ElMessage.success(t('profile.closed'))
      await router.replace({ name: 'hot' })
    } else {
      const data = await usersApi.exportMyData(value)
      if (session !== getSessionVersion()) return
      const link = document.createElement('a')
      const url = URL.createObjectURL(data)
      link.href = url
      link.download = 'isles-export.ndjson'
      link.click()
      window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    }
  } catch {
    // 取消操作无需提示，接口失败交由请求层处理
  } finally {
    accountBusy.value = false
  }
}

const form = reactive({
  nickname: '',
  avatarUrl: '',
  signature: '',
  gender: 'UNKNOWN' as Gender,
  region: '',
})

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})

const genderOptions: Array<{ value: Gender; label: string }> = [
  { value: 'UNKNOWN', label: t('profile.private') },
  { value: 'MALE', label: t('profile.male') },
  { value: 'FEMALE', label: t('profile.female') },
]

function fillFromUser(): void {
  const user = auth.currentUser
  form.nickname = user?.nickname ?? ''
  form.avatarUrl = user?.avatarUrl ?? ''
  form.signature = user?.signature ?? ''
  form.gender = (user?.gender as Gender) ?? 'UNKNOWN'
  form.region = user?.region ?? ''
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) fillFromUser()
  },
)

async function save(): Promise<void> {
  const nickname = form.nickname.trim()
  if (!nickname) {
    ElMessage.warning(t('profile.nicknameRequired'))
    return
  }
  saving.value = true
  try {
    const updated = await usersApi.updateMe({
      nickname,
      // 空串 = 清空；后端约定 null 表示「不修改」，所以清空必须显式传 ""
      avatarUrl: form.avatarUrl.trim(),
      signature: form.signature.trim(),
      gender: form.gender,
      region: form.region.trim(),
    })
    auth.currentUser = { ...(auth.currentUser ?? updated), ...updated }
    ElMessage.success(t('profile.saved'))
    emit('updated')
    visible.value = false
  } catch (error) {
    ElMessage.error(resolveErrorMessage(error, t('profile.saveFailed')))
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" :title="t('nav.profile')" width="min(520px, 94vw)" append-to-body>
    <div class="profile-head">
      <UserAvatar :src="form.avatarUrl || null" :name="form.nickname || auth.displayName" :size="56" />
      <div class="profile-head__meta">
        <ImageCropUpload
          v-model="form.avatarUrl"
          :aspect-ratio="1"
          :max-output-width="1024"
          :box-width="200"
          :preview-width="72"
          shape="circle"
          :label="t('media.crop.avatarLabel')"
          :hint="t('media.crop.squareHint')"
        />
      </div>
    </div>

    <el-form label-position="top">
      <el-form-item :label="t('common.nickname')" required>
        <el-input v-model="form.nickname" maxlength="32" show-word-limit />
      </el-form-item>
      <el-form-item :label="t('common.signature')">
        <el-input v-model="form.signature" maxlength="200" show-word-limit :placeholder="t('profile.signaturePlaceholder')" />
      </el-form-item>
      <div class="profile-grid">
        <el-form-item :label="t('userCard.gender')">
          <el-select v-model="form.gender">
            <el-option v-for="item in genderOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('userCard.region')">
          <el-input v-model="form.region" maxlength="64" :placeholder="t('profile.regionPlaceholder')" />
        </el-form-item>
      </div>
      <el-form-item :label="t('common.username')">
        <el-input :model-value="auth.currentUser?.username" disabled />
        <p class="muted profile-hint">{{ t('profile.usernameHint') }}</p>
      </el-form-item>
    </el-form>
    <details class="account-tools">
      <summary>{{ t('profile.account') }}</summary>
      <p>{{ t('profile.exportHint') }}</p>
      <el-button :disabled="accountBusy || saving" @click="manageAccount('export')">
        {{ t('profile.exportData') }}
      </el-button>
      <p>{{ t('profile.closeHint') }}</p>
      <el-button type="danger" plain :disabled="accountBusy || saving" @click="manageAccount('close')">
        {{ t('profile.closeAccount') }}
      </el-button>
    </details>

    <template #footer>
      <el-button @click="visible = false">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" :loading="saving" :disabled="accountBusy" @click="save">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.account-tools {
  border-top: 1px solid var(--isles-border);
  padding-top: var(--isles-space-3);
  summary { cursor: pointer; }
  p { margin: var(--isles-space-3) 0 var(--isles-space-2); }
}

.profile-head {
  display: flex;
  gap: var(--isles-space-3);
  align-items: center;
  padding-bottom: var(--isles-space-3);
  margin-bottom: var(--isles-space-3);
  border-bottom: 1px solid var(--isles-border);
}

.profile-head__meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  align-items: flex-start;
}

.profile-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--isles-space-3);
}

.profile-hint {
  margin-top: 4px;
  font-size: var(--isles-font-xs);
}

.muted {
  color: var(--isles-text-muted);
}
</style>
