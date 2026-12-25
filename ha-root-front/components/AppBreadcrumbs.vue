<template>
  <nav aria-label="パンくず">
    <NuxtLink to="/" aria-label="運用概要へ">
      <v-icon icon="mdi-home-outline" size="18" />
    </NuxtLink>
    <v-icon icon="mdi-chevron-right" size="16" />
    <span>{{ page.category }}</span>
    <v-icon icon="mdi-chevron-right" size="16" />
    <strong aria-current="page">{{ page.label }}</strong>
  </nav>
</template>

<script setup>
import { computed } from "vue";
import { pageFor } from "../utils/navigation.js";

const route = useRoute();
const page = computed(() => pageFor(route.path));
</script>

<style scoped>
nav {
  display: flex;
  gap: 8px;
  align-items: center;
  font-size: 13px;
  color: rgb(var(--v-theme-on-surface-variant));
  min-width: 0;
}
a {
  display: flex;
  padding: 6px;
  color: inherit;
  text-decoration: none;
  border-radius: 4px;
}
a:hover { color: rgb(var(--v-theme-primary)); }
strong {
  font-size: 14px;
  color: rgb(var(--v-theme-on-surface));
}
@media (max-width: 599px) {
  nav > :not(strong) { display: none; }
  strong {
    display: -webkit-box;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    overflow: hidden;
    overflow-wrap: anywhere;
    line-height: 1.3;
  }
}
</style>
