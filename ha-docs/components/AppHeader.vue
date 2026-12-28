<script setup>
import { designSection, primaryLinks, repository } from "~/lib/navigation.mjs";
import { saveTheme } from "~/lib/theme.mjs";

defineEmits(["menu"]);
const props = defineProps({ page: Object });
const route = useRoute();
const current = computed(() => {
  const page = props.page;
  if (!page?.file?.startsWith("03_design/")) return page?.parent;
  const folder = page.file === "03_design/機能一覧.md" ? route.hash.slice(2) : page.file.split("/")[1];
  return designSection(folder.endsWith("api") ? "02_api" : folder);
});

const theme = useVTheme();
const dark = computed(() => theme.global.current.value.dark);
const label = computed(() => dark.value ? "ライトモードに切り替え" : "ダークモードに切り替え");
const saved = ref(true);

function switchTheme() {
  const next = dark.value ? "light" : "dark";
  theme.change(next);
  saved.value = saveTheme(window, next);
}
</script>

<template>
  <header>
    <div class="bar">
      <button class="icon-btn menu" aria-label="メニューを開く" aria-haspopup="dialog" @click="$emit('menu')">
        <v-icon icon="mdi-menu" />
      </button>
      <NuxtLink class="logo" to="/" aria-label="HA Docs トップページ">
        <span><v-icon icon="mdi-book-open-page-variant-outline" size="23" /></span>
        HA Docs
      </NuxtLink>
      <AppSearch v-if="page" compact />
      <nav aria-label="主要カテゴリ">
        <NuxtLink v-for="[title, to] of primaryLinks" :key="to" :to="to" :class="{ selected: current === to }">
          {{ title }}
        </NuxtLink>
      </nav>
      <div class="tools">
        <button class="icon-btn" :aria-label="label" :title="label" @click="switchTheme">
          <v-icon :icon="dark ? 'mdi-weather-sunny' : 'mdi-weather-night'" size="21" />
        </button>
        <a :href="repository" class="icon-btn" aria-label="GitHub リポジトリ" title="GitHub">
          <v-icon icon="mdi-github" size="23" />
        </a>
      </div>
    </div>
    <p v-if="!saved" role="status">テーマはこの画面だけに適用されます。設定を保存できませんでした。</p>
  </header>
</template>

<style scoped>
header {
  position: fixed;
  inset: 0 0 auto;
  z-index: 10;
  background: var(--bg);
  border-bottom: 1px solid var(--border);
}
.bar, .logo, .tools, nav, nav a { display: flex; align-items: center; }
.bar { height: var(--header); max-width: 1660px; margin: auto; padding-inline: clamp(16px, 3.4vw, 54px); }
.logo { gap: 10px; font: 750 21px/1.2 system-ui, sans-serif; letter-spacing: -.65px; white-space: nowrap; }
.logo span {
  display: grid;
  place-content: center;
  width: 34px;
  height: 34px;
  background: var(--primary);
  color: var(--bg);
  border-radius: 10px;
}
nav { margin-left: auto; gap: clamp(16px, 2vw, 32px); height: 100%; }
nav a {
  height: 100%;
  padding-top: 2px;
  font-weight: 550;
  font-size: 14px;
  border-bottom: 2px solid transparent;
  white-space: nowrap;
}
nav .selected { color: var(--primary); border-bottom-color: currentColor; }
.tools { margin-left: 22px; }
.tools::before { content: ""; border-left: 1px solid var(--border); height: 22px; margin-right: 12px; }
.bar .menu { display: none; }
p { font-size: 13px; padding: 4px; background: var(--tint); text-align: center; }
@media (max-width: 959px) {
  .bar { padding: 0 8px; }
  .bar .menu { display: grid; margin-right: 4px; }
  .logo { margin-right: auto; font-size: 19px; gap: 8px; }
  .logo span { width: 30px; height: 30px; }
  nav, .tools::before { display: none; }
  .tools { margin: 0; }
}
</style>
