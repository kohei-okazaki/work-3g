<template>
  <span class="environment-badge" :class="'environment-' + label.toLowerCase()">
    {{ label }}
  </span>
</template>

<script setup>
const name = useRuntimeConfig().public.env?.name;
const label = ["local", "dev", "prod"].includes(name) ? name.toUpperCase() : "UNKNOWN";
</script>

<style scoped>
.environment-badge {
  display: inline-flex;
  flex: none;
  white-space: nowrap;
  align-items: center;
  gap: 6px;
  padding: 3px 8px;
  border: 1px solid color-mix(in srgb, currentColor 22%, transparent);
  border-radius: 5px;
  background: color-mix(in srgb, currentColor 7%, transparent);
  color: rgb(var(--v-theme-on-surface-variant));
  font: 700 11px/16px Arial, sans-serif;
  letter-spacing: 0.06em;
}
.environment-badge::before {
  content: "";
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}
.environment-dev { color: rgb(var(--v-theme-primary)); }
.environment-prod { color: rgb(var(--v-theme-error)); }
</style>
