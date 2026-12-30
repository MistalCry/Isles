import { computed, ref } from 'vue'
import { getAdminIdentity, type AdminIdentity } from '@/pages/admin/adminApi'

/**
 * 平台管理员身份（全局单例缓存）。
 *
 * <p>侧边栏要判断「是否显示进入后台」，但绝大多数用户不是管理员，
 * 因此只在登录后探测一次并缓存结果；后台内部仍以 `/admin/me` 的 `permissions` 为准。
 */
const identity = ref<AdminIdentity | null>(null)
const loaded = ref(false)
let pending: Promise<void> | null = null
let generation = 0

async function ensure(force = false): Promise<void> {
  if (loaded.value && !force) return
  if (pending) return pending
  const ticket = generation
  pending = (async () => {
    try {
      const result = await getAdminIdentity()
      if (ticket === generation) {
        identity.value = result
        loaded.value = true
      }
    } catch {
      if (ticket === generation) {
        identity.value = null
        loaded.value = false
      }
    } finally {
      if (ticket === generation) pending = null
    }
  })()
  return pending
}

/** 退出登录时清空，避免换账号后仍显示后台入口 */
function reset(): void {
  generation++
  identity.value = null
  loaded.value = false
  pending = null
}

export function useAdminAccess() {
  return {
    identity,
    loaded,
    isAdmin: computed(() => Boolean(identity.value?.admin)),
    permissions: computed(() => identity.value?.permissions ?? []),
    ensure,
    reset,
  }
}
