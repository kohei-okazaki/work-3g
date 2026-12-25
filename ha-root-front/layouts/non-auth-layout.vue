<template>
  <v-app class="auth-layout">
    <v-main class="auth-main">
      <div class="auth-theme"><AppTheme /></div>
      <svg class="pulse" viewBox="0 0 1440 200" preserveAspectRatio="none" aria-hidden="true">
        <path d="M0 108 H125 l15 -19 20 51 26 -109 25 135 21 -73 13 15 H360 l15 -18 16 18 H978 l19 -26 25 26 H1150 l12 -16 17 42 23 -94 25 122 19 -68 13 14 H1440" />
      </svg>
      <v-card class="auth-card">
        <div class="auth-brand">
          <AppTop />
          <AppEnvironmentBadge />
        </div>
        <p class="auth-description">健康管理システム 管理者コンソール</p>
        <slot />
      </v-card>
    </v-main>
    <AppFooter />
  </v-app>
</template>

<style scoped>
.auth-layout {
  background: rgb(var(--v-theme-sidebar));
  color: rgb(var(--v-theme-on-sidebar));
}
.auth-main {
  display: grid;
  place-items: center;
  grid-template-columns: minmax(0, 1fr);
  padding: 76px 16px 24px;
  position: relative;
}
.auth-theme {
  position: absolute;
  top: 16px;
  right: 20px;
}
.pulse {
  position: absolute;
  width: 100%;
  height: 200px;
  fill: none;
  stroke: rgb(var(--v-theme-sidebar-text));
  stroke-width: 2;
  opacity: 0.15;
  pointer-events: none;
}
.auth-main .auth-card {
  width: 100%;
  max-width: 440px;
  padding: 32px 36px;
  border-radius: 10px;
  box-shadow: 0 14px 44px rgba(var(--v-theme-shadow), 0.18);
}
.auth-brand {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}
.auth-description {
  margin: 0;
  padding: 10px 0 22px;
  font-size: 13px;
  color: rgb(var(--v-theme-on-surface-variant));
  border-bottom: 1px solid rgb(var(--v-theme-border));
}
.auth-layout .app-footer {
  color: rgb(var(--v-theme-sidebar-text));
  justify-content: center;
}
@media (max-width: 959px) {
  .pulse { display: none; }
}
@media (max-width: 599px) {
  .auth-main { padding-top: 64px; }
  .auth-main .auth-card { padding: 24px 20px; }
  .auth-theme { top: 10px; right: 12px; }
}
</style>
