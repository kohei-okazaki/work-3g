<template>
  <NuxtLink to="/" class="brand" aria-label="HA Admin" :title="compact ? 'HA Admin' : undefined">
    <span class="brand-icon"><v-icon icon="mdi-heart-pulse" size="24" /></span>
    <span v-if="!compact">HA Admin</span>
  </NuxtLink>
</template>

<script setup>
defineProps({ compact: Boolean });
</script>

<style scoped>
.brand {
  display: inline-flex;
  align-items: center;
  gap: 11px;
  color: inherit;
  font: 700 21px/1.2 Arial, sans-serif;
  letter-spacing: -0.035em;
  white-space: nowrap;
  text-decoration: none;
  border-radius: 6px;
}
.brand .brand-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  color: rgb(var(--v-theme-on-sidebar));
  background: rgb(var(--v-theme-sidebar-active));
  border-radius: 8px;
}
</style>
