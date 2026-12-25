<template>
  <div class="section-status" role="status">
    <template v-if="loading">
      <v-progress-circular indeterminate size="18" width="2" color="primary" />
      取得中…
    </template>
    <template v-else>
      <span class="text-error">取得失敗</span>
      <v-btn variant="text" color="primary" size="small" @click="$emit('retry')">再試行</v-btn>
    </template>
  </div>
</template>

<script setup>
defineProps({ loading: Boolean });
defineEmits(["retry"]);
</script>

<style scoped>
.section-status {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 52px;
  flex-wrap: wrap;
  font-size: 13px;
}
</style>
