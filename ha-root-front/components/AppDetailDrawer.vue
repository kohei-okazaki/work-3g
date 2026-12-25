<template>
  <v-dialog
    class="detail-drawer"
    :aria-label="title"
    :model-value="open"
    transition="slide-x-reverse-transition"
    scrollable
    @update:model-value="close"
    @after-enter="closeButton?.$el.focus({ preventScroll: true })"
    @after-leave="trigger?.focus({ preventScroll: true })"
  >
    <v-card>
      <v-card-title class="d-flex align-center justify-space-between">
        {{ title }}
        <v-btn
          ref="closeButton"
          variant="text"
          prepend-icon="mdi-close"
          @click="close"
        >閉じる</v-btn>
      </v-card-title>
      <v-divider />
      <v-card-text>
        <slot />
      </v-card-text>
    </v-card>
  </v-dialog>
</template>

<script setup>
import { ref } from "vue";

defineProps({ title: String, open: Boolean, trigger: Object });
const emit = defineEmits(["close"]);
const closeButton = ref(null);
function close() {
  emit("close");
}
</script>

<style>
.v-dialog.detail-drawer { justify-content: flex-end; }
.v-dialog.detail-drawer > .v-overlay__content {
  width: min(500px, 100%);
  max-width: 100%;
  height: 100%;
  max-height: 100%;
  margin: 0;
}
.v-dialog.detail-drawer .v-card { height: 100%; border-radius: 0; }
.detail-fields { margin: 0; font-size: 14px; }
.detail-fields dt {
  font-size: 12px;
  font-weight: 600;
  color: rgb(var(--v-theme-on-surface-variant));
  margin-bottom: 4px;
}
.detail-fields dd {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  margin: 0 0 18px;
  font-variant-numeric: tabular-nums;
}
@media (max-width: 599px) {
  .v-dialog.detail-drawer > .v-overlay__content { width: 100%; }
}
</style>
