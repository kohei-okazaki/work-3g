<template>
  <v-text-field
    v-model="draft.title"
    label="件名"
    hint="UTF-8 で30バイト以内"
    clearable
    required
    :rules="[required, titleLength]"
  />
  <v-textarea v-model="draft.detail" label="本文" clearable required :rules="[required]" />
</template>

<script setup>
const draft = defineModel({ type: Object, required: true });
const required = value => !!value?.trim() || "必ず入力してください";
const titleLength = value =>
  new TextEncoder().encode(value ?? "").length <= 30 || "件名は30バイト以内で入力してください";
</script>
