<template>
  <v-text-field v-model="draft.title" label="タイトル" clearable required :rules="[required]" />
  <AppDateField v-model="draft.date" label="日付" required :rules="[required]" />
  <v-textarea
    v-model="draft.detail"
    label="本文"
    hint="HTML タグを使用できます"
    clearable
    required
    :rules="[required]"
  />
  <p v-if="editing" class="text-body-2 text-on-surface-variant mb-4">
    タグ色とタグ名は変更しても保存されません。登録時のタグが維持されます。
  </p>
  <div class="news-tags">
    <NewsTagPullDown v-model="draft.tagColor" color="blue" />
    <v-text-field v-model="draft.tagName" label="タグ名" clearable required :rules="[required]" />
  </div>
</template>

<script setup>
defineProps({ editing: Boolean });
const draft = defineModel({ type: Object, required: true });
const required = value => !!value?.trim() || "必ず入力してください";
</script>

<style scoped>
.news-tags {
  display: grid;
  gap: 12px;
  grid-template-columns: 1fr 2fr;
}
@media (max-width: 480px) {
  .news-tags { grid-template-columns: 1fr; gap: 0; }
}
</style>
