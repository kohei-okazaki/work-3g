<script setup>
import { createFullTextSearch } from "~/lib/search.mjs";

const props = defineProps({ compact: Boolean });
const route = useRoute();
const query = useState("docs-query", () => "");
const input = ref(null);
const list = ref(null);
const dialog = ref(null);
const focused = ref(false);
const selected = ref(-1);
const { contentPages } = useAppConfig();
const sections = useState("docs-sections", () => shallowRef(null));
const searchDocs = computed(() => createFullTextSearch(contentPages, sections.value || []));
const loading = ref(false);
let pendingEnter = false;
const failed = ref(false);
const visible = computed(() => focused.value && !!query.value.trim());
const results = computed(() => visible.value && !loading.value ? searchDocs.value(query.value) : []);
const shortcut = navigator.platform.includes("Mac") ? "⌘ K" : "Ctrl K";

async function focusSearch() {
  focused.value = true;
  if (sections.value || loading.value) return;
  if (!globalThis.DecompressionStream) {
    failed.value = true;
    return;
  }
  failed.value = false;
  loading.value = true;
  try {
    const response = await fetch("/docs-search.bin");
    if (!response.ok || !response.body) throw new Error("検索データの取得に失敗しました");
    const decoded = response.body.pipeThrough(new DecompressionStream("gzip"));
    const index = await new Response(decoded).json();
    if (!Array.isArray(index)) throw new Error("検索データの形式が不正です");
    sections.value = index;
  } catch {
    failed.value = true;
  } finally {
    loading.value = false;
    await nextTick();
    if (pendingEnter && visible.value) list.value?.firstElementChild?.click();
    pendingEnter = false;
  }
}

function clearQuery() {
  query.value = "";
  input.value.focus();
}

watch([query, sections], () => {
  selected.value = -1;
  if (list.value) list.value.scrollTop = 0;
});

function open() {
  if (props.compact) dialog.value.showModal();
  else window.scrollTo({ top: 0 });
  input.value.focus();
  input.value.select();
}
function close() {
  pendingEnter = false;
  focused.value = false;
  if (props.compact) dialog.value?.close();
  input.value?.blur();
}
watch(() => route.fullPath, close);
function onShortcut(event) {
  if (!(event.metaKey || event.ctrlKey) || event.key.toLowerCase() !== "k") return;
  if (document.querySelector("dialog[open]")) return;
  event.preventDefault();
  open();
}
function onKey(event) {
  if (event.isComposing) return;
  if (event.key === "Escape") return close();
  if (loading.value) {
    if (event.key === "Enter") {
      event.preventDefault();
      pendingEnter = true;
    }
    return;
  }
  const count = results.value.length;
  if (!count) return;
  if (event.key === "Enter") {
    event.preventDefault();
    list.value.children[Math.max(0, selected.value)].click();
  } else if (event.key === "ArrowDown" || event.key === "ArrowUp") {
    event.preventDefault();
    const delta = event.key === "ArrowDown" ? 1 : -1;
    selected.value = selected.value === -1 && delta === -1
      ? count - 1 : (selected.value + delta + count) % count;
    list.value.children[selected.value].scrollIntoView({ block: "nearest" });
  }
}

onMounted(() => window.addEventListener("keydown", onShortcut));
onUnmounted(() => window.removeEventListener("keydown", onShortcut));
</script>

<template>
  <button v-if="compact" class="trigger" aria-label="ドキュメントを検索" aria-haspopup="dialog" @click="open">
    <v-icon icon="mdi-magnify" size="20" />
    <span>検索</span>
    <kbd>{{ shortcut }}</kbd>
  </button>
  <component
    :is="compact ? 'dialog' : 'div'"
    ref="dialog"
    class="search"
    aria-label="ドキュメント検索"
    @click.self="compact && close()"
    @focusout="!compact && !$event.currentTarget.contains($event.relatedTarget) && (focused = false)"
  >
    <div class="field">
      <v-icon icon="mdi-magnify" size="24" />
      <input
        ref="input"
        v-model="query"
        role="combobox"
        aria-label="設計書・API・バッチを検索"
        aria-autocomplete="list"
        aria-controls="search-results"
        :aria-expanded="visible"
        :aria-activedescendant="selected >= 0 ? 'result-' + selected : undefined"
        placeholder="設計書・API・バッチを検索"
        autocomplete="off"
        @focus="focusSearch"
        @input="pendingEnter = false"
        @keydown="onKey"
      />
      <button v-if="query" class="icon-btn" aria-label="検索入力をクリア" @mousedown.prevent @click="clearQuery">
        <v-icon icon="mdi-close-circle-outline" size="20" />
      </button>
      <button v-if="compact" class="icon-btn" aria-label="検索を閉じる" @click="close">
        <v-icon icon="mdi-close" size="20" />
      </button>
      <kbd v-else>{{ shortcut }}</kbd>
    </div>
    <div v-show="visible" class="matches">
      <p v-if="loading" role="status">本文を読み込んでいます…</p>
      <p v-else-if="failed" role="alert">本文を読み込めませんでした。既存ページの情報のみ検索できます。</p>
      <p v-else-if="!results.length" role="status">該当するドキュメントがありません</p>
      <div id="search-results" ref="list" role="listbox" aria-label="検索結果">
        <NuxtLink
          v-for="(item, i) in results"
          :id="'result-' + i"
          :key="item.to"
          :to="item.to"
          :prefetch="false"
          role="option"
          tabindex="-1"
          :aria-selected="selected === i"
          @mousedown.prevent
          @click="close"
        >
          <v-icon :icon="item.icon" size="18" />
          <span class="result">
            <small><SearchHighlight :text="item.category" :query="query" /></small>
            <SearchHighlight :text="item.title" :query="query" />
            <template v-if="item.heading"> › <SearchHighlight :text="item.heading" :query="query" /></template>
            <small v-if="item.snippet"><SearchHighlight :text="item.snippet" :query="query" /></small>
          </span>
          <v-icon :icon="item.to.startsWith('/') ? 'mdi-arrow-right' : 'mdi-open-in-new'" size="17" />
        </NuxtLink>
      </div>
    </div>
  </component>
</template>

<style scoped>
.trigger, .field, .matches a {
  display: flex;
  align-items: center;
  gap: 12px;
  border-radius: 10px;
  color: var(--muted);
}
.trigger {
  margin-left: 28px;
  font-size: 14px;
  padding-inline: 12px;
  width: clamp(150px, 16vw, 238px);
  height: 38px;
  background: var(--subtle);
  border: 1px solid var(--border);
}
.trigger:hover { border-color: var(--primary); }
.search {
  width: min(100%, 590px);
  margin-inline: auto;
  text-align: left;
  color: var(--ink);
  font-size: 16px;
}
div.search { position: relative; z-index: 3; }
dialog.search { margin-top: 12dvh; max-width: calc(100vw - 28px); border-radius: 15px; }
.field {
  padding: 0 16px;
  height: 58px;
  background: var(--surface);
  border: 1px solid color-mix(in srgb, var(--primary) 22%, var(--bg));
  border-radius: 14px;
  box-shadow: 0 5px 16px rgb(var(--v-theme-primary) / 8%);
  transition: border-color .18s, box-shadow .18s;
}
.field:focus-within {
  border-color: var(--primary);
  box-shadow: 0 0 0 3px rgb(var(--v-theme-primary) / 15%);
}
.field input { color: var(--ink); outline: none; flex: 1; min-width: 0; height: 100%; font-size: 16px; }
input::placeholder { color: var(--muted); opacity: 1; }
kbd {
  margin-left: auto;
  color: var(--muted);
  border: 1px solid var(--border);
  background: var(--subtle);
  padding: 3px 7px;
  border-radius: 5px;
  font: 500 12px/1.4 system-ui;
  white-space: nowrap;
}
.matches { background: var(--surface); padding: 6px; }
div.search .matches {
  position: absolute;
  inset: calc(100% + 8px) 0 auto;
  border-radius: 12px;
  border: 1px solid var(--border);
  box-shadow: 0 12px 24px rgb(var(--v-theme-on-surface) / 10%);
}
#search-results { max-height: min(42dvh, 400px); overflow-y: auto; overscroll-behavior: contain; }
.matches p { text-align: center; padding: 12px; font-size: 14px; }
.matches a { padding: 11px; font-size: 15px; color: var(--ink); }
.matches a:hover, .matches a[aria-selected=true] { background: var(--tint); color: var(--primary); }
.matches a .v-icon:last-child { margin-left: auto; }
small { display: block; color: var(--muted); }
.result { min-width: 0; overflow-wrap: anywhere; }
.result small { font-size: 12px; line-height: 1.55; }
@media (max-width: 1100px) {
  .trigger { width: 44px; height: 44px; margin-left: 0; background: none; border: 0; color: var(--ink); }
  .trigger span, .trigger kbd { display: none; }
}
@media (max-width: 599px) {
  .field { padding-inline: 12px; gap: 8px; height: 54px; }
  kbd { padding-inline: 4px; font-size: 11px; }
}
@media (max-width: 365px) {
  .field kbd { display: none; }
}
</style>
