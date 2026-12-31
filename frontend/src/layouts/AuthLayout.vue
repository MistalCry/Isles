<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { APP_NAME, APP_NAME_EN } from '@/constants/app'
import ThemeToggle from '@/components/ThemeToggle.vue'
import LanguageSwitcher from '@/components/LanguageSwitcher.vue'

const { t, te } = useI18n()

/** New copy pending catalog entries; English fallback until integration adds the keys. */
function tx(key: string, fallback: string): string {
  return te(key) ? t(key) : fallback
}

const headline = computed(() => tx('auth.layout.headline', 'Every island has its own sea.'))
const subcopy = computed(() =>
  tx('auth.layout.subcopy', 'Channels, posts and your AI assistant meet in one archipelago.'),
)
const highlights = computed(() => [t('auth.layout.tagline1'), t('auth.layout.tagline2'), t('auth.layout.tagline3')])
</script>

<template>
  <div class="auth-layout">
    <section class="auth-layout__brand" :aria-label="t('auth.productIntro')">
      <RouterLink to="/feed" class="auth-layout__logo">
        <svg viewBox="0 0 64 64" aria-hidden="true">
          <rect width="64" height="64" rx="16" fill="#ffffff" opacity="0.16" />
          <path d="M8 44c8-6 15-6 23-1 9 6 16 6 25 0v13H8z" fill="#fff" opacity="0.24" />
          <path d="M14 34c4-8 10-12 17-12 8 0 14 4 19 12-7 4-13 4-18 1-6-4-12-4-18-1z" fill="#fff" />
          <circle cx="46" cy="18" r="6" fill="#f0a06b" />
        </svg>
        <span>
          <strong>{{ APP_NAME }}</strong>
          <small>{{ APP_NAME_EN }}</small>
        </span>
      </RouterLink>

      <div class="auth-layout__pitch">
        <h1>{{ headline }}</h1>
        <p>{{ subcopy }}</p>
        <ul>
          <li v-for="item in highlights" :key="item">{{ item }}</li>
        </ul>
      </div>

      <svg class="auth-layout__waves" viewBox="0 0 720 220" preserveAspectRatio="none" aria-hidden="true">
        <path
          d="M0 120 C120 70 220 170 360 120 C500 70 600 160 720 105 L720 220 L0 220 Z"
          fill="#ffffff"
          opacity="0.10"
        />
        <path
          d="M0 160 C140 115 260 200 400 155 C540 110 620 185 720 150 L720 220 L0 220 Z"
          fill="#ffffff"
          opacity="0.14"
        />
        <ellipse cx="150" cy="132" rx="105" ry="26" fill="#ffffff" opacity="0.18" />
        <ellipse cx="520" cy="112" rx="135" ry="30" fill="#ffffff" opacity="0.13" />
        <circle cx="612" cy="58" r="17" fill="#d9682f" opacity="0.9" />
      </svg>
    </section>

    <section class="auth-layout__panel">
      <div class="auth-layout__prefs">
        <LanguageSwitcher placement="bottom-end" />
        <ThemeToggle compact />
      </div>
      <slot />
    </section>
  </div>
</template>

<style scoped lang="scss">
.auth-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(0, 1fr);
  min-height: 100dvh;
  background: var(--isles-bg);
  color: var(--isles-text);
}

.auth-layout__brand {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: var(--isles-space-10);
  padding: clamp(32px, 5vw, 64px);
  overflow: hidden;
  color: #fff;
  background:
    radial-gradient(circle at 84% 14%, rgba(217, 104, 47, 0.5) 0 54px, transparent 55px),
    linear-gradient(150deg, #1b7489 0%, var(--isles-brand-mark) 52%, #0c3f4e 100%);
}

.auth-layout__logo {
  position: relative;
  z-index: 1;
  display: inline-flex;
  gap: var(--isles-space-3);
  align-items: center;
  width: fit-content;
  min-height: 44px;
  color: #fff;
  text-decoration: none;
  border-radius: var(--isles-radius-md);

  svg {
    width: 46px;
    height: 46px;
    flex: none;
  }

  span {
    display: flex;
    flex-direction: column;
    line-height: 1.2;
  }

  strong {
    font-size: var(--isles-font-xl);
    letter-spacing: 0.08em;
  }

  small {
    font-size: var(--isles-font-xs);
    letter-spacing: 0.28em;
    text-transform: uppercase;
    opacity: 0.82;
  }

  &:focus-visible {
    outline: 2px solid #fff;
    outline-offset: 4px;
  }
}

.auth-layout__pitch {
  position: relative;
  z-index: 1;
  max-width: 520px;
  padding-bottom: clamp(72px, 12vh, 132px);

  h1 {
    margin: 0;
    font-size: clamp(34px, 4.2vw, 54px);
    font-weight: 700;
    line-height: 1.22;
    letter-spacing: 0.01em;
  }

  p {
    margin: var(--isles-space-4) 0 0;
    color: rgba(255, 255, 255, 0.9);
    font-size: 17px;
    line-height: 1.7;
  }

  ul {
    display: flex;
    flex-direction: column;
    gap: var(--isles-space-2);
    margin: var(--isles-space-6) 0 0;
    padding: 0;
    list-style: none;
  }

  li {
    position: relative;
    padding-left: var(--isles-space-4);
    color: rgba(255, 255, 255, 0.88);
    font-size: var(--isles-font-sm);
    line-height: 1.6;

    &::before {
      content: '';
      position: absolute;
      top: 9px;
      left: 0;
      width: 6px;
      height: 6px;
      background: #f0a06b;
      border-radius: 50%;
    }
  }
}

.auth-layout__waves {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  width: 100%;
  height: clamp(130px, 24vh, 220px);
  pointer-events: none;
}

.auth-layout__panel {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: clamp(72px, 8vh, 96px) clamp(24px, 5vw, 64px) var(--isles-space-8);
  background: var(--isles-surface);
}

.auth-layout__prefs {
  position: absolute;
  top: var(--isles-space-4);
  right: var(--isles-space-4);
  display: flex;
  gap: var(--isles-space-2);
  align-items: center;

  :deep(.el-dropdown) {
    flex: none;
  }

  :deep(.language-entry) {
    width: auto;
    min-height: 44px;
    padding: 8px 12px;
    border-color: var(--isles-border);
    background: var(--isles-surface);
  }

  :deep(.theme-toggle--compact) {
    width: 44px;
    height: 44px;
    min-height: 44px;
    border-color: var(--isles-border);
    background: var(--isles-surface);
  }
}

:global(html.dark) .auth-layout__brand {
  background:
    radial-gradient(circle at 84% 14%, rgba(217, 104, 47, 0.42) 0 54px, transparent 55px),
    linear-gradient(150deg, #123f4e 0%, #0d3342 52%, #071e28 100%);
}

@media (max-width: 900px) {
  .auth-layout {
    grid-template-columns: 1fr;
    grid-template-rows: auto 1fr;
  }

  .auth-layout__brand {
    gap: var(--isles-space-4);
    padding: var(--isles-space-5) var(--isles-space-5) var(--isles-space-8);
  }

  .auth-layout__pitch {
    padding-bottom: 0;

    h1 {
      font-size: clamp(26px, 7vw, 34px);
    }

    p {
      margin-top: var(--isles-space-2);
      font-size: var(--isles-font-sm);
    }

    ul {
      display: none;
    }
  }

  .auth-layout__waves {
    height: 72px;
    opacity: 0.75;
  }

  .auth-layout__panel {
    align-items: flex-start;
    padding: var(--isles-space-6) var(--isles-space-5) var(--isles-space-8);
  }

  .auth-layout__prefs {
    position: fixed;
    z-index: 20;
    top: var(--isles-space-3);
    right: var(--isles-space-3);

    :deep(.language-entry),
    :deep(.theme-toggle--compact) {
      color: #fff;
      border-color: rgba(255, 255, 255, 0.35);
      background: rgba(12, 63, 78, 0.72);
      backdrop-filter: blur(6px);
    }

    :deep(.language-entry:hover),
    :deep(.theme-toggle--compact:hover) {
      color: #fff;
      background: rgba(12, 63, 78, 0.9);
    }

    :deep(.language-entry__caret),
    :deep(.theme-toggle .el-icon) {
      color: rgba(255, 255, 255, 0.85);
    }
  }
}
</style>
