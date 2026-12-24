<script setup>
import { sections } from "~/lib/navigation.mjs";

const props = defineProps({ page: Object });
defineEmits(["navigate"]);
const expanded = ref(new Set());
const navigation = ref(null);

function toggle(path) {
  if (expanded.value.has(path)) expanded.value.delete(path);
  else expanded.value.add(path);
}

watch(() => props.page, async page => {
  if (!page) return;
  expanded.value.add(page.parent);
  await nextTick();
  const container = navigation.value?.parentElement;
  const current = navigation.value?.querySelector('[aria-current="page"]');
  if (!current || !container) return;
  // スクロール先はメニューだけに限定する。
  const top = current.getBoundingClientRect().top - container.getBoundingClientRect().top;
  if (top < 0 || top > container.clientHeight - current.offsetHeight) {
    container.scrollTop += top - container.clientHeight / 2;
  }
}, { immediate: true });
</script>

<template>
  <nav ref="navigation" aria-label="ドキュメント">
    <div v-for="group in sections" :key="group.to" class="group">
      <div class="group-title" :class="{ selected: group.to === page?.parent }">
        <NuxtLink :to="group.to" @click="$emit('navigate')">
          <v-icon :icon="group.icon" size="19" />
          {{ group.title }}
        </NuxtLink>
        <button
          v-if="group.pages.length"
          :aria-expanded="expanded.has(group.to)"
          :aria-label="group.title + 'のメニュー'"
          @click="toggle(group.to)"
        >
          <v-icon icon="mdi-chevron-down" size="18" />
        </button>
      </div>
      <div v-if="expanded.has(group.to)" class="children">
        <NuxtLink v-for="item in group.pages" :key="item.to" :to="item.to" @click="$emit('navigate')">
          {{ item.title }}
        </NuxtLink>
      </div>
    </div>
  </nav>
</template>

<style scoped>
nav { padding: 24px 12px; font-size: 14px; }
.group + .group { margin-top: 4px; }
.group-title, a { display: flex; align-items: center; }
.group-title { font-weight: 600; }
.group-title a { flex: 1; gap: 9px; min-height: 42px; }
button { width: 38px; height: 40px; }
button .v-icon { transition: transform .18s; }
button[aria-expanded=true] .v-icon { transform: rotate(180deg); }
a, button { border-radius: 8px; line-height: 1.6; }
a { padding: 7px 9px; overflow-wrap: anywhere; }
.children { margin: 3px 0 14px 17px; border-left: 1px solid var(--border); padding-left: 7px; }
.children a { color: var(--muted); }
.selected, a:hover, button:hover, .children a:hover { color: var(--primary); }
a:hover, button:hover, nav a[aria-current] { background: var(--tint); }
nav a[aria-current] { color: var(--primary); font-weight: 650; }
@media (max-width: 959px) {
  nav { padding-top: 12px; }
  a, button { min-height: 44px; }
}
</style>
