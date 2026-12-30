/**
 * accessToken 只保存在内存（Pinia 之外的低层引用避免请求层与 store 循环依赖），
 * 刷新令牌由 HttpOnly Cookie 持有（docs/02 §6.2）。
 */
let accessToken: string | null = null
type RefreshToken = () => Promise<string | null>
let refreshSession: RefreshToken | null = null
let sessionVersion = 0

/** 登录与退出改变账号边界，自动换发 accessToken 不改变。 */
export function getSessionVersion(): number {
  return sessionVersion
}

export function beginSession(): void {
  sessionVersion++
}

export function getAccessToken(): string | null {
  return accessToken
}

/** 请求层通过当前令牌所属的 store 换发，避免从请求层反向导入认证模块。 */
export function setAccessToken(token: string | null, refresh?: RefreshToken): void {
  accessToken = token
  refreshSession = token && refresh ? refresh : null
}

export function refreshCurrentSession(): Promise<string | null> {
  return refreshSession?.() ?? Promise.resolve(null)
}

export function hasAccessToken(): boolean {
  return Boolean(accessToken)
}
