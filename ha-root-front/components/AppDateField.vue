<template>
  <v-text-field
    v-bind="$attrs"
    v-model="date"
    :label="label"
    :aria-label="label"
    hint="YYYY-MM-DD"
    persistent-hint
    clearable
  >
    <template #append-inner>
      <v-btn
        type="button"
        variant="text"
        size="small"
        icon="mdi-calendar-month-outline"
        :aria-label="label + 'のカレンダー'"
        :aria-expanded="open"
        @click.stop="open = !open"
      />
    </template>
  </v-text-field>
  <AppDatePicker
    v-if="open"
    class="mx-auto"
    max-width="100%"
    :model-value="/^\d{4}-\d{2}-\d{2}$/.test(date) ? date : ''"
    @update:model-value="selectDate"
  />
</template>

<script setup>
import { ref } from "vue";

defineOptions({ inheritAttrs: false });
defineProps({ label: { type: String, required: true } });
const date = defineModel({ type: String });
const open = ref(false);

function selectDate(value) {
  date.value = value;
  open.value = false;
}
</script>
