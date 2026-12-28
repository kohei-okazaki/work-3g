<script setup>
import { findDocument, relatedDocuments, sections } from "~/lib/navigation.mjs";

const route = useRoute();
const group = computed(() => sections.find(item => item.to === findDocument(route.path)?.parent));
const related = computed(() => relatedDocuments(group.value));
</script>

<template>
  <div class="section-index">
    <h2>ドキュメント一覧</h2>
    <NuxtLink v-for="item in group.pages" :key="item.to" :to="item.to">
      {{ item.title }}
      <v-icon icon="mdi-chevron-right" size="18" />
    </NuxtLink>
    <template v-if="related.length">
      <h2>関連ドキュメント</h2>
      <NuxtLink v-for="item in related" :key="item.to" :to="item.to">
        {{ item.title }}
        <v-icon :icon="item.to.startsWith('/') ? 'mdi-chevron-right' : 'mdi-open-in-new'" size="18" />
      </NuxtLink>
    </template>
  </div>
</template>

<style scoped>
.section-index { max-width: 860px; }
.section-index a {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 13px 4px;
  border-bottom: 1px solid var(--border);
}
.section-index a:hover { background: var(--subtle); }
</style>
