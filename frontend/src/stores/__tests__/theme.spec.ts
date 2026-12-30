import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, expect, it } from 'vitest'
import { useThemeStore } from '../theme'

beforeEach(() => {
  setActivePinia(createPinia())
  window.localStorage.clear()
  document.documentElement.className = ''
  document.documentElement.removeAttribute('data-theme')
  document.documentElement.style.colorScheme = ''
  document.head.innerHTML = '<meta name="theme-color" content="#145c70" />'
})

it('默认浅色，不因系统深色偏好自动变深', () => {
  const store = useThemeStore()
  store.init()

  expect(store.theme).toBe('light')
  expect(store.isDark).toBe(false)
  expect(document.documentElement.getAttribute('data-theme')).toBe('light')
  expect(document.documentElement.classList.contains('dark')).toBe(false)
  expect(window.localStorage.getItem('isles.theme')).toBeNull()
})

it('切换深色会更新根节点、color-scheme、theme-color 并持久化', () => {
  const store = useThemeStore()
  store.init()

  store.toggle()

  expect(store.isDark).toBe(true)
  expect(document.documentElement.getAttribute('data-theme')).toBe('dark')
  expect(document.documentElement.classList.contains('dark')).toBe(true)
  expect(document.documentElement.style.colorScheme).toBe('dark')
  expect(window.localStorage.getItem('isles.theme')).toBe('dark')
  expect(document.querySelector('meta[name="theme-color"]')?.getAttribute('content')).toBe('#0b141a')

  store.toggle()
  expect(store.isDark).toBe(false)
  expect(window.localStorage.getItem('isles.theme')).toBe('light')
  expect(document.documentElement.classList.contains('dark')).toBe(false)
})

it('已保存深色的用户初始化时直接恢复深色', () => {
  window.localStorage.setItem('isles.theme', 'dark')
  setActivePinia(createPinia())
  const store = useThemeStore()

  store.init()

  expect(store.isDark).toBe(true)
  expect(document.documentElement.classList.contains('dark')).toBe(true)
})

it('其他标签页修改主题时同步当前页面', () => {
  const store = useThemeStore()
  store.init()

  window.dispatchEvent(new StorageEvent('storage', { key: 'isles.theme', newValue: 'dark' }))

  expect(store.isDark).toBe(true)
  expect(document.documentElement.classList.contains('dark')).toBe(true)
})
