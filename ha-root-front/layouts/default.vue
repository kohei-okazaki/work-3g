<template>
  <v-app>
    <AppSidebar
      :mobile="mobile"
      :rail="!mobile && !expanded"
      :open="drawerOpen"
      @close="expanded = false"
    />
    <AppHeader
      :mobile="mobile"
      :expanded="expanded"
      :inert="drawerOpen"
      @toggle="expanded = !expanded"
    />
    <v-main class="console-main" :inert="drawerOpen">
      <div class="console-content">
        <slot />
      </div>
      <AppScroll />
      <AppFooter />
    </v-main>
  </v-app>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import { useDisplay } from "vuetify";

const { width } = useDisplay();
const mode = computed(() => {
  if (width.value < 960) return "drawer";
  return width.value < 1280 ? "rail" : "wide";
});
const mobile = computed(() => mode.value === "drawer");
const expanded = ref(mode.value === "wide");
const drawerOpen = computed(() => mobile.value && expanded.value);

// 同じ幅区分でのリサイズでは、管理者が選んだ開閉状態を維持する。
watch(mode, (value) => { expanded.value = value === "wide"; });
</script>
