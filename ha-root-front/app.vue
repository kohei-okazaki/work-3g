<script setup>
import { computed } from "vue";
import { pageFor } from "./utils/navigation.js";

const route = useRoute();
useHead({
  title: computed(() => {
    const page = pageFor(route.path);
    return `HA Admin | ${page.title ?? page.label}`;
  }),
});
</script>

<template>
  <NuxtLayout>
    <NuxtPage />
  </NuxtLayout>
</template>
