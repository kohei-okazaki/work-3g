<script setup>
import { menuTrail, vueMenu } from "~/lib/menu.mjs";

const props = defineProps({ page: Object });
const emit = defineEmits(["navigate"]);
const menu = inject("articleMenu");
const error = inject("menuError");
const expanded = ref(new Set());
const navigation = ref(null);
const current = computed(() => props.page?.to);
const items = computed(() => [...menu.value, ...vueMenu]);

function toggle(path) {
  if (expanded.value.has(path)) expanded.value.delete(path);
  else expanded.value.add(path);
}
provide("sidebar", { expanded, current, toggle, navigate: () => emit("navigate") });

watch([current, items], async ([to, groups]) => {
  if (!to) return;
  for (const item of menuTrail(groups, to)) expanded.value.add(item.key);
  await nextTick();
  const container = navigation.value?.parentElement;
  const selected = navigation.value?.querySelector('a[aria-current="page"]');
  if (!selected || !container) return;
  // スクロール先はメニューだけに限定する。
  const top = selected.getBoundingClientRect().top - container.getBoundingClientRect().top;
  if (top < 0 || top > container.clientHeight - selected.offsetHeight) {
    container.scrollTop += top - container.clientHeight / 2;
  }
}, { immediate: true });
</script>

<template>
  <nav ref="navigation" aria-label="ドキュメント">
    <p v-if="error" role="alert">設計書のメニューを取得できませんでした。</p>
    <AppMenuItem v-for="item in items" :key="item.key" :item="item" />
  </nav>
</template>

<style scoped>
nav { padding: 20px 12px; font-size: 14px; }
p { color: var(--muted); padding: 8px; }
</style>
