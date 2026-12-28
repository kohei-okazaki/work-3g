<template>
  <h1 class="page-title">
    <v-icon :icon="icon" size="25" color="primary" />
    {{ title }}
  </h1>
</template>

<script setup>
defineProps({ icon: String, title: String });
</script>

<style scoped>
.page-title {
  display: flex;
  gap: 10px;
  align-items: center;
  margin: 0 0 20px;
  font-size: 23px;
  line-height: 1.4;
}
</style>
