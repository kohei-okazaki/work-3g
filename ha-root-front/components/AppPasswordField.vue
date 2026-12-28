<template>
  <v-text-field
    v-model="password"
    :label="label"
    :type="visible ? 'text' : 'password'"
    prepend-inner-icon="mdi-lock-outline"
  >
    <template #append-inner>
      <v-btn
        type="button"
        variant="text"
        size="small"
        :icon="visible ? 'mdi-eye-off-outline' : 'mdi-eye-outline'"
        :aria-label="label + (visible ? 'を隠す' : 'を表示')"
        @click.stop="visible = !visible"
      />
    </template>
  </v-text-field>
</template>

<script setup>
import { ref, watch } from "vue";

defineProps({ label: { type: String, required: true } });
const password = defineModel({ type: String });
const visible = ref(false);

watch(password, (value) => {
  if (!value) visible.value = false;
});
</script>
