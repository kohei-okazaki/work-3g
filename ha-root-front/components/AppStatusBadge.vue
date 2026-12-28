<template>
  <v-chip :color="color" variant="tonal" size="small" label class="font-weight-bold">
    {{ label || (value == null || value === "" ? "不明" : value) }}
  </v-chip>
</template>

<script setup>
import { computed } from "vue";

const props = defineProps({ kind: String, value: [Number, String], label: String });
const colors = {
  inquiry: { "00": "warning", "01": "info", "02": "success" },
  job: { COMPLETED: "success", FAILED: "error", STARTED: "info" },
  http: { 2: "success", 3: "info", 4: "warning", 5: "error" },
};
const color = computed(() => {
  const map = colors[props.kind];
  const key = props.kind === "http"
    ? String(props.value).match(/^([2-5])\d\d$/)?.[1]
    : props.value;
  return Object.hasOwn(map, key) ? map[key] : "on-surface-variant";
});
</script>
