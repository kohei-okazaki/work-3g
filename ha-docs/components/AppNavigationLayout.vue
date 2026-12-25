<script setup>
import { documents, findDocument } from "~/lib/navigation.mjs";
import { readTheme } from "~/lib/theme.mjs";
import { articleMenu, menuTrail } from "~/lib/menu.mjs";

const route = useRoute();
const { contentPages } = useAppConfig();
const page = computed(() => findDocument(route.path, contentPages));
const { data: navigation, error: menuError } = useFetch("/docs-navigation.json", { default: () => [] });
const menu = computed(() => articleMenu(navigation.value));
const trail = computed(() => page.value?.file ? menuTrail(menu.value, page.value.to) : []);
provide("articleMenu", menu);
provide("menuError", menuError);
const index = computed(() => documents.indexOf(page.value));
const article = ref(null);
const { headings, active } = usePageHeadings(article);
const drawer = ref(null);
const theme = useVTheme();
theme.change(readTheme(window));

useHead({
  title: computed(() => (page.value?.title ?? "健康管理アプリ 開発ガイド") + " | HA Docs"),
});

watch(() => route.path, () => drawer.value?.close());
</script>

<template>
  <v-app>
    <a class="skip" href="#main">本文へ移動</a>
    <AppHeader :page="page" @menu="drawer.showModal()" />
    <dialog ref="drawer" class="drawer" aria-label="ドキュメント一覧" @click.self="drawer.close()">
      <div>
        <div class="drawer-top">
          ドキュメント
          <button class="icon-btn" aria-label="メニューを閉じる" @click="drawer.close()">
            <v-icon icon="mdi-close" />
          </button>
        </div>
        <AppSidebar :page="page" @navigate="drawer.close()" />
      </div>
    </dialog>
    <main v-if="!page" id="main" tabindex="-1" class="home">
      <slot />
    </main>
    <div v-else class="reader" :class="{ 'has-toc': headings.length }">
      <aside class="sidebar">
        <AppSidebar :page="page" />
      </aside>
      <main id="main" tabindex="-1" class="document">
        <AppBreadCrumbs :page="page" :trail="trail" />
        <h1 v-if="!page.file">{{ page.title }}</h1>
        <AppTableOfContents v-if="headings.length" :items="headings" :active="active" />
        <article ref="article">
          <slot />
        </article>
        <AppPagination v-if="index >= 0" :previous="documents[index - 1]" :next="documents[index + 1]" />
      </main>
    </div>
    <footer>© {{ new Date().getFullYear() }} HA Docs</footer>
    <AppScroll />
  </v-app>
</template>

<style scoped>
.skip {
  position: fixed;
  top: -100px;
  left: 10px;
  z-index: 20;
  background: var(--surface);
  padding: 12px;
}
.skip:focus { top: 8px; }
.home, .reader { flex: 1; padding-top: var(--header); }
.reader {
  display: grid;
  width: min(100%, 1660px);
  margin-inline: auto;
  align-items: start;
  grid-template-columns: minmax(0, 1fr);
}
.sidebar {
  display: none;
  position: sticky;
  top: var(--header);
  height: calc(100dvh - var(--header));
  overflow-y: auto;
  overscroll-behavior: contain;
  border-right: 1px solid var(--border);
  background: var(--subtle);
}
.document {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  min-width: 0;
  padding: 24px clamp(18px, 4vw, 60px) 48px;
  overflow-wrap: anywhere;
}
.document > * { min-width: 0; }
.document h1 { margin-bottom: 26px; }
.drawer { margin: 0; width: min(340px, 90vw); height: 100dvh; max-height: none; }
.drawer-top {
  padding: 8px 10px 8px 24px;
  border-bottom: 1px solid var(--border);
  font-weight: bold;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
footer {
  border-top: 1px solid var(--border);
  color: var(--muted);
  font-size: 13px;
  text-align: center;
  padding: 20px;
}
@media (min-width: 960px) {
  .reader { grid-template-columns: clamp(244px, 20vw, 278px) minmax(0, 1fr); }
  .sidebar { display: block; }
  .document { padding-block-start: 36px; }
}
@media (min-width: 1280px) {
  .has-toc .document {
    grid-template-columns: minmax(0, 1fr) clamp(186px, 15vw, 232px);
    column-gap: clamp(28px, 3vw, 52px);
    padding-right: 24px;
  }
  .document > * { grid-column: 1; }
  .has-toc .document > :deep(.toc) { grid-column: 2; grid-row: 1 / span 4; }
}
</style>
