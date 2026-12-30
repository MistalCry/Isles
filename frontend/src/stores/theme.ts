import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

export type ThemeMode = 'light' | 'dark'

const STORAGE_KEY = 'isles.theme'
const DARK_CLASS = 'dark'
const THEME_ATTR = 'data-theme'

/** 默认始终浅色；只有用户主动切换后才保存并应用深色。 */
function readStoredTheme(): ThemeMode {
  if (typeof window === 'undefined') return 'light'
  try {
    return window.localStorage.getItem(STORAGE_KEY) === 'dark' ? 'dark' : 'light'
  } catch {
    return 'light'
  }
}

function applyTheme(theme: ThemeMode): void {
  if (typeof document === 'undefined') return
  const root = document.documentElement
  root.setAttribute(THEME_ATTR, theme)
  root.classList.toggle(DARK_CLASS, theme === 'dark')
  root.style.colorScheme = theme
  root.style.backgroundColor = theme === 'dark' ? '#0b141a' : '#f3f6f8'
  const meta = document.querySelector('meta[name="theme-color"]')
  if (meta) meta.setAttribute('content', theme === 'dark' ? '#0b141a' : '#145c70')
}

export const useThemeStore = defineStore('theme', () => {
  const theme = ref<ThemeMode>(readStoredTheme())
  const isDark = computed(() => theme.value === 'dark')
  let initialized = false

  function setTheme(next: ThemeMode): void {
    theme.value = next === 'dark' ? 'dark' : 'light'
    applyTheme(theme.value)
    try {
      window.localStorage.setItem(STORAGE_KEY, theme.value)
    } catch {
      // 存储不可用时仅本次会话生效
    }
  }

  function toggle(): void {
    setTheme(theme.value === 'dark' ? 'light' : 'dark')
  }

  /** 在挂载应用前调用，避免已选深色的用户看到浅色首屏闪烁。 */
  function init(): void {
    applyTheme(theme.value)
    if (initialized || typeof window === 'undefined') return
    initialized = true
    window.addEventListener('storage', (event) => {
      if (event.key !== STORAGE_KEY) return
      const next: ThemeMode = event.newValue === 'dark' ? 'dark' : 'light'
      theme.value = next
      applyTheme(next)
    })
  }

  return { theme, isDark, setTheme, toggle, init }
})
