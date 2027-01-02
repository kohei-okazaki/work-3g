<script setup>
import { NuxtLink, ArticleCode } from "#components";
import { edit, findDocument, githubUrl, originalPath } from "~/lib/navigation.mjs";

definePageMeta({ key: route => route.path });

const page = findDocument(useRoute().path, useAppConfig().contentPages);
if (!page?.file) {
  throw createError({ statusCode: 404, statusMessage: "Document not found" });
}

// 配信ダンプを展開・参照できない場合にサーバー問い合わせへ切り替えない。
const canQuery = Boolean(globalThis.WebAssembly && globalThis.DecompressionStream);
// 同一の配信世代で前後や履歴を行き来する際、直近の記事と周辺情報を再利用する。
const recent = useState("recent-documents", () => shallowRef(new Map()));
const { data, error } = await useAsyncData(
  page.to,
  async () => {
    const [doc, neighbors] = await Promise.all([
      queryCollection("docs").path(page.to).first(),
      queryCollectionItemSurroundings("docs", page.to).order("sortKey", "ASC"),
    ]);
    return { doc, neighbors };
  },
  {
    immediate: canQuery,
    getCachedData: (key, _app, context) =>
      !import.meta.dev && context.cause === "initial" ? recent.value.get(key) : undefined,
  },
);
if (error.value) throw error.value;
const doc = computed(() => data.value?.doc);
const neighbors = computed(() => data.value?.neighbors.map(item =>
  item ? { title: item.title, to: item.path + "/" } : undefined,
));
if (canQuery && !doc.value) {
  throw createError({ statusCode: 404, statusMessage: "Document not found" });
}
if (doc.value) {
  if (!import.meta.dev) {
    const cache = recent.value;
    cache.delete(page.to);
    cache.set(page.to, data.value);
    if (cache.size > 3) cache.delete(cache.keys().next().value);
  }
  useHead({ title: doc.value.title + " | HA Docs", meta: [{ name: "description", content: doc.value.description }] });
}
</script>

<template>
  <div class="article-body">
    <template v-if="doc">
      <h1 :id="doc.meta.headingId">{{ doc.title }}</h1>
      <div class="metadata">
        <span>{{ doc.category }}</span>
        <time v-if="doc.updatedAt" :datetime="doc.updatedAt">更新日 {{ doc.updatedAt }}</time>
        <span v-for="tag in doc.tags" :key="tag" class="tag">{{ tag }}</span>
      </div>
      <p v-if="!doc.meta.hasIntro && doc.description" class="summary">{{ doc.description }}</p>
      <ContentRenderer :value="doc" :prose="false" :components="{ a: NuxtLink, pre: ArticleCode }" class="markdown"
        :class="{ 'with-intro': doc.meta.hasIntro }" />
    </template>
    <template v-else>
      <h1>{{ page.title }}</h1>
      <p role="alert">本文の表示には WebAssembly と DecompressionStream が必要です。GitHub でも原本を読めます。</p>
    </template>
    <footer class="sources">
      <a :href="githubUrl(originalPath(page))"><v-icon icon="mdi-github" size="18" />GitHub で原本を開く</a>
      <a :href="githubUrl(originalPath(page), edit)"><v-icon icon="mdi-pencil-outline" size="17" />GitHub で編集</a>
    </footer>
    <AppPagination v-if="neighbors?.some(Boolean)" :previous="neighbors[0]" :next="neighbors[1]" />
  </div>
</template>

<style scoped>
h1 {
  margin-bottom: 12px;
}

.metadata {
  display: flex;
  gap: 8px 16px;
  align-items: center;
  flex-wrap: wrap;
  color: var(--muted);
  font-size: 13px;
  margin-bottom: 20px;
}

.tag {
  padding: 1px 8px;
  border-radius: 6px;
  color: var(--primary);
  background: var(--tint);
}

.summary,
.with-intro :deep(> p:first-child) {
  margin-bottom: 24px;
  color: var(--muted);
}

.markdown :deep(:is(h1, h2, h3, h4, h5, h6)) {
  scroll-margin-top: calc(var(--header) + 20px);
}

.markdown :deep(:is(h4, h5, h6)) {
  line-height: 1.5;
  margin: 22px 0 10px;
}

.markdown :deep(h4) {
  font-size: 17px;
}

.markdown :deep(h5) {
  font-size: 16px;
}

.markdown :deep(h6) {
  font-size: 15px;
  color: var(--muted);
}

.markdown :deep(:is(ul, ol, blockquote, hr, details)) {
  margin-block: 16px;
}

.markdown :deep(li + li) {
  margin-top: 5px;
}

.markdown :deep(li:has(> input[type=checkbox])) {
  list-style: none;
}

.markdown :deep(input[type=checkbox]) {
  appearance: auto;
  margin-left: -1.3em;
  accent-color: var(--primary);
}

.markdown :deep(hr) {
  border: 0;
  border-top: 1px solid var(--border);
}

.markdown :deep(blockquote) {
  padding: 12px 18px;
  border-left: 3px solid var(--primary);
  background: var(--subtle);
}

.markdown :deep(details) {
  padding: 12px 16px;
  border: 1px solid var(--border);
  border-radius: 10px;
}

.markdown :deep(summary) {
  color: var(--primary);
  font-weight: 600;
  cursor: pointer;
}

.markdown :deep(details[open] > summary) {
  margin-bottom: 12px;
}

.markdown :deep(a) {
  text-underline-offset: 3px;
  text-decoration: underline;
}

:deep(table) {
  display: block;
  overflow-x: auto;
  margin-block: 16px;
  border-collapse: collapse;
  font-size: 14px;
}

:deep(th),
:deep(td) {
  border: 1px solid var(--border);
  padding: 9px 12px;
  min-width: 8em;
  max-width: min(480px, 76vw);
  text-align: left;
}

:deep(th) {
  background: var(--subtle);
}

:deep(tbody tr:hover) {
  background: var(--subtle);
}

.sources {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 24px;
  margin-top: 28px;
}

.sources a {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  color: var(--primary);
}

.sources a:hover {
  text-decoration: underline;
}
</style>
