<script setup>
import { readTheme } from "~/lib/theme.mjs";

const props = defineProps({ error: Object });
const message = props.error?.statusCode === 404
  ? "ページが見つかりません" : "エラーが発生しました";
useVTheme().change(readTheme(window));
useHead({ title: message + " | HA Docs" });
</script>

<template>
  <v-app>
    <main>
      <v-icon icon="mdi-file-search-outline" size="56" color="primary" />
      <h1>{{ message }}</h1>
      <a href="/">HA Docs トップページに戻る</a>
    </main>
  </v-app>
</template>

<style scoped>
main { margin: auto; text-align: center; padding: 24px; }
h1 { margin: 16px 0; }
main a { color: var(--primary); text-decoration: underline; }
</style>
