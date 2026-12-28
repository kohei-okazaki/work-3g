<template>
  <div class="d-flex">
    <v-btn
      :aria-label="`${label}を編集`"
      icon="mdi-pencil"
      color="primary"
      variant="text"
      size="small"
      :disabled="disabled"
      @click="$emit('edit')"
    />
    <v-btn
      :aria-label="`${label}を削除`"
      icon="mdi-delete"
      color="error"
      variant="text"
      size="small"
      :disabled="disabled"
      :loading="itemId != null && deleting"
      @click="confirming = true"
    />
    <v-dialog v-model="confirming" max-width="400" aria-label="削除確認">
      <v-card>
        <v-card-title>削除確認</v-card-title>
        <v-card-text>{{ label }}（ID {{ itemId }}）を削除しますか？</v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn @click="confirming = false">取消</v-btn>
          <v-btn
            color="error"
            variant="flat"
            :disabled="disabled"
            @click="confirming = false; $emit('delete')"
          >確認</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>
  </div>
</template>

<script setup>
import { ref } from "vue";

defineProps({ label: String, itemId: [String, Number], disabled: Boolean, deleting: Boolean });
defineEmits(["edit", "delete"]);
const confirming = ref(false);
</script>
