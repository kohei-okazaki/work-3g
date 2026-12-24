<script setup>
defineProps({ previous: Object, next: Object });
</script>

<template>
  <nav aria-label="前後のページ" class="pagination">
    <NuxtLink v-if="previous" :to="previous.to" rel="prev">
      <small><v-icon icon="mdi-arrow-left" /> 前のページ</small>
      {{ previous.title }}
    </NuxtLink>
    <NuxtLink v-if="next" :to="next.to" rel="next">
      <small>次のページ <v-icon icon="mdi-arrow-right" /></small>
      {{ next.title }}
    </NuxtLink>
  </nav>
</template>

<style scoped>
.pagination {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 18px;
  margin-top: 46px;
  padding-top: 20px;
  border-top: 1px solid var(--border);
}
small { display: block; color: var(--muted); margin-bottom: 4px; }
a { color: var(--primary); font-weight: 600; font-size: 14px; }
a:hover { text-decoration: underline; }
a[rel=next] { grid-column: 2; text-align: right; }
</style>
