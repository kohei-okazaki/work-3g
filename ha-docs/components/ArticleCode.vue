<script setup>
defineOptions({ inheritAttrs: false });
const props = defineProps({ code: String, language: String, className: String });
const message = ref("");
const block = ref(null);
const diagram = computed(() => props.language?.toLowerCase() === "mermaid");
const container = ref(null);
const nearViewport = ref(false);
let observer;

// 画面外の図は近付いたときに初めて Mermaid を読み込む。描画済みの図は保持する。
onMounted(() => {
  if (!diagram.value) return;
  if (!window.IntersectionObserver) {
    nearViewport.value = true;
    return;
  }
  observer = new IntersectionObserver(entries => {
    if (entries.some(entry => entry.isIntersecting)) {
      nearViewport.value = true;
      observer.disconnect();
    }
  }, { rootMargin: "400px 0px" });
  observer.observe(container.value);
});
const failed = ref(false);
const enlarged = ref(false);
const showSource = ref(false);
watch(() => props.code, () => { failed.value = false; });
let timer;

async function copy() {
  clearTimeout(timer);
  try {
    await navigator.clipboard.writeText(props.code ?? block.value.textContent);
    message.value = "コピーしました";
  } catch {
    message.value = "コピーできませんでした。原文を選択してください。";
  }
  timer = setTimeout(() => { message.value = ""; }, 3000);
}
onUnmounted(() => {
  observer?.disconnect();
  clearTimeout(timer);
});
</script>

<template>
  <section ref="container" class="code-block" :aria-label="(language || 'text') + ' コード'">
    <div class="bar">
      <span>{{ language || "text" }}</span>
      <span role="status">{{ message }}</span>
      <template v-if="diagram && !failed">
        <button type="button" :aria-pressed="showSource" @click="showSource = !showSource">原文</button>
        <button type="button" :aria-pressed="enlarged" @click="enlarged = !enlarged">
          <v-icon :icon="enlarged ? 'mdi-fit-to-screen-outline' : 'mdi-magnify-plus-outline'" size="17" />
          {{ enlarged ? "幅に合わせる" : "拡大" }}
        </button>
      </template>
      <button type="button" @click="copy">
        <v-icon icon="mdi-content-copy" size="16" />コピー
      </button>
    </div>
    <Mermaid v-if="diagram && nearViewport" :code="code" :natural-size="enlarged" @failed="failed = true" @rendered="failed = false" />
    <div v-else-if="diagram" class="placeholder" aria-hidden="true" />
    <pre v-if="diagram && (failed || showSource)" tabindex="0"><code>{{ code }}</code></pre>
    <pre v-else-if="!diagram" ref="block" :class="className || $attrs.class" tabindex="0"><slot /></pre>
  </section>
</template>

<style scoped>
.code-block { margin-block: 18px; min-width: 0; border: 1px solid var(--border); border-radius: 10px; overflow: hidden; }
.bar { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; padding: 4px 10px; font-size: 13px; background: var(--subtle); color: var(--muted); border-bottom: 1px solid var(--border); }
.bar > span:first-child { margin-right: auto; font-family: ui-monospace, monospace; }
button { display: inline-flex; align-items: center; gap: 6px; padding: 6px; color: var(--primary); white-space: nowrap; }
button:hover, button[aria-pressed=true] { background: var(--tint); border-radius: 6px; }
.mermaid-diagram { overflow-x: auto; padding: 16px; text-align: center; }
.placeholder { min-height: 180px; }
.code-block pre { margin: 0; border-radius: 0; white-space: pre; overflow-x: auto; font-size: 14px; background: var(--surface); }
.code-block :deep(code) { background: transparent; }
:global(.v-theme--dark .code-block .shiki span) {
  color: var(--shiki-dark, inherit);
  background-color: var(--shiki-dark-bg, transparent);
  font-style: var(--shiki-dark-font-style, inherit);
  font-weight: var(--shiki-dark-font-weight, inherit);
}
</style>
