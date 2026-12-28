<script setup>
import { highlightParts } from "~/lib/search.mjs";
defineProps({ text: String, query: String });
</script>

<template>
  <template v-for="(part, i) in highlightParts(text, query)" :key="i">
    <mark v-if="part.match">{{ part.text }}</mark>
    <template v-else>{{ part.text }}</template>
  </template>
</template>

<style scoped>
mark { background: var(--tint); color: var(--primary); font-weight: 700; border-radius: 2px; }
</style>
