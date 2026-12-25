<script setup>
defineProps({ page: { type: Object, required: true }, trail: { type: Array, default: () => [] } });
</script>

<template>
  <nav class="breadcrumbs" aria-label="パンくず">
    <NuxtLink to="/">TOP</NuxtLink>
    <v-icon icon="mdi-chevron-right" size="16" />
    <template v-for="item in trail.slice(0, -1)" :key="item.key">
      <NuxtLink v-if="item.to" :to="item.to">{{ item.title }}</NuxtLink>
      <span v-else>{{ item.title }}</span>
      <v-icon icon="mdi-chevron-right" size="16" />
    </template>
    <template v-if="!trail.length && page.to !== page.parent">
      <NuxtLink :to="page.parent">{{ page.section }}</NuxtLink>
      <v-icon icon="mdi-chevron-right" size="16" />
    </template>
    <span aria-current="page">{{ trail.at(-1)?.articleTitle || page.title }}</span>
  </nav>
</template>

<style scoped>
.breadcrumbs {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  color: var(--muted);
  font-size: 13px;
  margin-bottom: 18px;
}
</style>
