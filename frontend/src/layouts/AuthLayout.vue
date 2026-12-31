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
    <div class="auth-layout__card">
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

        <svg class="auth-layout__edge" viewBox="0 0 64 720" preserveAspectRatio="none" aria-hidden="true">
          <path d="M64 0 C18 190 18 530 64 720 L64 0 Z" />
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
  </div>
</template>

<style scoped lang="scss">
.auth-layout {
  display: grid;
  place-items: center;
  min-height: 100dvh;
  padding: clamp(20px, 4vh, 44px) clamp(20px, 4vw, 56px);
  color: var(--isles-text);
  background:
    radial-gradient(rgba(20, 101, 122, 0.1) 1px, transparent 1.5px),
    radial-gradient(620px 420px at 90% 4%, rgba(217, 104, 47, 0.3), transparent 70%),
    radial-gradient(820px 560px at 2% 98%, rgba(20, 101, 122, 0.36), transparent 72%),
    radial-gradient(680px 440px at 72% 108%, rgba(240, 199, 141, 0.42), transparent 72%),
    linear-gradient(168deg, #93c6da 0%, #c3e0e9 34%, #dcecdf 62%, #a9cdc4 100%);
  background-size:
    22px 22px,
    auto,
    auto,
    auto,
    auto;
}

:global(html:not(.dark)) .auth-layout__card {
  border-color: rgba(20, 101, 122, 0.22);
  box-shadow:
    0 28px 70px rgba(12, 63, 78, 0.28),
    0 6px 18px rgba(12, 63, 78, 0.14);
}

.auth-layout__card {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr);
  width: min(1120px, 100%);
  min-height: min(700px, calc(100dvh - 88px));
  overflow: hidden;
  background: var(--isles-surface);
  border: 1px solid var(--isles-border);
  border-radius: 24px;
  box-shadow: var(--isles-shadow-lg);
}

.auth-layout__brand {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: var(--isles-space-8);
  padding: clamp(36px, 4vw, 52px) clamp(64px, 6vw, 84px) clamp(36px, 4vw, 52px) clamp(36px, 4vw, 52px);
  overflow: hidden;
  color: #fff;
  background:
    radial-gradient(circle at 82% 12%, rgba(217, 104, 47, 0.5) 0 54px, transparent 55px),
    linear-gradient(150deg, #1b7489 0%, var(--isles-brand-mark) 52%, #0c3f4e 100%);
}

.auth-layout__edge {
  position: absolute;
  top: 0;
  right: -1px;
  width: 58px;
  height: 100%;
  pointer-events: none;

  path {
    fill: var(--isles-surface);
  }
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
  max-width: 440px;
  margin-block: auto;
  padding-bottom: clamp(40px, 7vh, 72px);

  h1 {
    margin: 0;
    font-size: clamp(32px, 3.4vw, 44px);
    font-weight: 700;
    line-height: 1.24;
    letter-spacing: 0.01em;
  }

  p {
    margin: var(--isles-space-4) 0 0;
    color: rgba(255, 255, 255, 0.9);
    font-size: 16px;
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
  height: clamp(110px, 20vh, 180px);
  pointer-events: none;
}

.auth-layout__panel {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: clamp(64px, 7vh, 84px) clamp(28px, 3.5vw, 48px) var(--isles-space-8);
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

:global(html.dark) .auth-layout {
  background:
    radial-gradient(560px 380px at 88% 8%, rgba(217, 104, 47, 0.12), transparent 70%),
    radial-gradient(720px 520px at 6% 92%, rgba(20, 101, 122, 0.28), transparent 70%),
    linear-gradient(155deg, #0d1d26 0%, var(--isles-bg) 52%, #0a1712 100%);
}

:global(html.dark) .auth-layout__brand {
  background:
    radial-gradient(circle at 82% 12%, rgba(217, 104, 47, 0.42) 0 54px, transparent 55px),
    linear-gradient(150deg, #123f4e 0%, #0d3342 52%, #071e28 100%);
}

@media (max-width: 900px) {
  .auth-layout {
    place-items: start center;
    padding: var(--isles-space-4);
  }

  .auth-layout__card {
    grid-template-columns: 1fr;
    grid-template-rows: auto 1fr;
    min-height: 0;
    border-radius: 20px;
  }

  .auth-layout__brand {
    gap: var(--isles-space-4);
    padding: var(--isles-space-5) var(--isles-space-5) var(--isles-space-8);
  }

  .auth-layout__edge {
    display: none;
  }

  .auth-layout__pitch {
    margin-block: 0;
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

@media (max-width: 520px) {
  .auth-layout {
    padding: var(--isles-space-3);
  }

  .auth-layout__card {
    border-radius: 16px;
  }
}
</style>
