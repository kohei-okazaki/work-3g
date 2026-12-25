<template>
  <v-btn
    variant="text"
    size="40"
    :icon="dark ? 'mdi-weather-sunny' : 'mdi-weather-night'"
    :aria-label="label"
    :title="label"
    @click="$setDarkTheme(!dark)"
  />
</template>

<script setup>
import { computed } from "vue";

const { $isDarkTheme } = useNuxtApp();
const dark = computed($isDarkTheme);
const label = computed(() => dark.value ? "ライトモードに切り替え" : "ダークモードに切り替え");
</script>
