/* 在应用脚本加载前恢复用户主题，避免深色用户看到浅色首屏。默认浅色。 */
(function () {
  try {
    var theme = window.localStorage.getItem('isles.theme') === 'dark' ? 'dark' : 'light'
    var root = document.documentElement
    root.setAttribute('data-theme', theme)
    root.classList.toggle('dark', theme === 'dark')
    root.style.colorScheme = theme
    /* CSS 包加载前先给画布上底色，深色用户不闪白、浅色不闪灰 */
    root.style.backgroundColor = theme === 'dark' ? '#0b141a' : '#f3f6f8'
    var meta = document.querySelector('meta[name="theme-color"]')
    if (meta) meta.setAttribute('content', theme === 'dark' ? '#0b141a' : '#145c70')
  } catch (error) {
    /* 存储不可用时保持默认浅色 */
  }
})()
