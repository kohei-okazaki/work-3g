<template>
  <v-app-bar flat color="surface" height="60" class="console-header">
    <v-btn
      ref="toggleButton"
      variant="text"
      size="40"
      :icon="expanded ? 'mdi-menu-open' : 'mdi-menu'"
      :aria-label="toggleLabel"
      :title="toggleLabel"
      :aria-expanded="expanded"
      aria-controls="sidebar"
      @click="$emit('toggle')"
    />
    <AppBreadcrumbs />
    <v-spacer />
    <AppEnvironmentBadge />
    <AppTheme />
    <v-divider vertical inset />
    <AppLoginUserMenu />
  </v-app-bar>
</template>

<script setup>
import { computed, ref, watch } from "vue";

const props = defineProps({ mobile: Boolean, expanded: Boolean });
defineEmits(["toggle"]);
const toggleButton = ref();
const toggleLabel = computed(() => {
  if (props.mobile) return props.expanded ? "メニューを閉じる" : "メニューを開く";
  return props.expanded ? "サイドバーを縮小" : "サイドバーを展開";
});

watch(() => props.mobile && props.expanded, (open) => {
  if (!open) toggleButton.value.$el.focus();
}, { flush: "post" });
</script>

<style scoped>
.console-header {
  border-bottom: 1px solid rgb(var(--v-theme-border));
  transition-duration: 180ms;
}
.console-header :deep(.v-toolbar__content) {
  padding-inline: 16px;
  gap: 10px;
}
@media (max-width: 759px) {
  .console-header :deep(.v-toolbar__content) {
    padding-inline: 6px;
    gap: 3px;
  }
  .v-divider { display: none; }
}
</style>
