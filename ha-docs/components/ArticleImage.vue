<script setup>
defineProps({
  src: { type: String, required: true },
  alt: { type: String, required: true },
  title: String,
});

const open = ref(false);
</script>

<template>
  <v-dialog v-model="open" :aria-label="alt" width="fit-content" scrollable>
    <template #activator="{ props }">
      <button v-bind="props" class="preview" type="button" :aria-label="alt + 'を拡大表示'">
        <img :src="src" :alt="alt" :title="title" loading="lazy" decoding="async" />
        <span><v-icon icon="mdi-magnify-plus-outline" size="18" /> 拡大</span>
      </button>
    </template>
    <v-card rounded="lg">
      <div class="toolbar">
        <strong>{{ alt }}</strong>
        <v-btn variant="text" prepend-icon="mdi-close" @click="open = false">閉じる</v-btn>
      </div>
      <div class="viewport" tabindex="0" role="region" :aria-label="alt + '（原寸）'">
        <img :src="src" :alt="alt" />
      </div>
    </v-card>
  </v-dialog>
</template>

<style scoped>
.preview {
  display: block;
  max-width: 100%;
  margin: 12px auto;
  border-radius: 8px;
  cursor: zoom-in;
}
.preview span {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
  margin-top: 4px;
  color: var(--primary);
  font-size: 14px;
}
.preview:is(:hover, :focus-visible) img { border-color: var(--primary); }
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 12px 8px 16px;
  border-bottom: 1px solid rgb(var(--v-theme-border));
}
.toolbar strong { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.viewport { overflow: auto; overscroll-behavior: contain; }
.viewport:focus-visible { outline: 3px solid rgb(var(--v-theme-primary)); outline-offset: -3px; }
.viewport img { display: block; max-width: none; height: auto; margin: auto; }
</style>
