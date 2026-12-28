<template>
  <footer class="app-footer">
    <span>© {{ new Date().getFullYear() }} HA Admin</span>
    <button type="button" @click="notice.open()">管理者サイトについて</button>
    <a
      href="http://healthinfo-app-docs.s3-website-ap-northeast-1.amazonaws.com/"
      target="_blank"
      rel="noopener noreferrer"
    >健康管理アプリについて<v-icon icon="mdi-open-in-new" size="13" class="ml-1" /></a>
    <ModalContentAlertModal ref="notice" />
  </footer>
</template>

<script setup>
import { ref } from "vue";
const notice = ref();
</script>

<style scoped>
.app-footer {
  display: flex;
  align-items: center;
  gap: 0 18px;
  flex-wrap: wrap;
  font-size: 12px;
  padding: 10px 24px;
  color: rgb(var(--v-theme-on-surface-variant));
}
button, a {
  color: inherit;
  text-decoration: none;
  line-height: 32px;
}
button {
  background: transparent;
  border: 0;
  cursor: pointer;
  font: inherit;
  min-height: 32px;
  padding: 0;
}
button:hover, a:hover { text-decoration: underline; }
@media (max-width: 599px) {
  .app-footer { justify-content: center; padding-inline: 12px; gap: 0 10px; }
  span { width: 100%; text-align: center; }
}
</style>
