<script setup>
defineProps({ page: { type: Object, required: true } });
</script>

<template>
  <nav class="breadcrumbs" aria-label="パンくず">
    <NuxtLink to="/">TOP</NuxtLink>
    <v-icon icon="mdi-chevron-right" size="16" />
    <template v-if="page.to !== page.parent">
      <NuxtLink :to="page.parent">{{ page.section }}</NuxtLink>
      <v-icon icon="mdi-chevron-right" size="16" />
    </template>
    <span aria-current="page">{{ page.title }}</span>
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
