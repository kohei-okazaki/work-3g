<template>
  <div>
    <AppList
      :list="list"
      title="メモ一覧"
      icon="mdi-note-text-outline"
      :headers="headers"
      :fields="fields"
      :item-key="content.itemKey"
      detail-title="メモの詳細"
      detail-label="メモの詳細を表示"
      :busy="busy"
    >
      <template #actions>
        <v-btn v-if="list.canWrite" color="primary" prepend-icon="mdi-plus" :disabled="busy" @click="editor.open()">
          新規登録
        </v-btn>
      </template>
      <template #feedback>
        <v-alert v-if="deletion.error" type="error" variant="tonal" closable @click:close="deletion.error = ''">
          {{ deletion.error }}
        </v-alert>
      </template>
      <template #[`item.title`]="{ item, open }">
        <button type="button" class="list-link list-truncate" @click="open(item)">
          {{ item.title || "（件名なし）" }}
        </button>
      </template>
      <template #[`item.detail`]="{ item }">
        {{ preview(item.detail) }}
      </template>
      <template #[`item.actions`]="{ item }">
        <AppContentActions
          :label="content.name"
          :item-id="item.seq_root_user_note_info_id"
          :disabled="busy || list.loading || list.stale || item.seq_root_user_note_info_id == null"
          :deleting="deletion.pendingId === item.seq_root_user_note_info_id"
          @edit="editor.open(item)"
          @delete="deletion.remove(item)"
        />
      </template>
      <template #detail="{ item }">
        <dl class="detail-fields">
          <dt>メモID</dt><dd>{{ item.seq_root_user_note_info_id }}</dd>
          <dt>件名</dt><dd>{{ item.title || "（件名なし）" }}</dd>
          <dt>登録日時</dt><dd>{{ item.reg_date || "—" }}</dd>
          <dt>更新日時</dt><dd>{{ item.update_date || "—" }}</dd>
          <dt>本文</dt><dd>{{ item.detail }}</dd>
        </dl>
      </template>
    </AppList>
    <AppEditDialog
      :can-save="list.canWrite && (editor.creating || list.canRead)"
      v-model="editor.show"
      :title="editor.creating ? 'メモの登録' : 'メモの編集'"
      :dirty="editor.dirty"
      :busy="editor.busy"
      :error="editor.error"
      :submit-label="editor.creating ? '登録' : '更新'"
      @submit="editor.save"
      @reset="editor.reset"
    >
      <NoteEntry v-model="editor.draft" />
    </AppEditDialog>
  </div>
</template>

<script setup>
import { computed } from "vue";
import { useContentDelete } from "~/composables/useContentDelete.js";
import { usePagedList } from "~/composables/usePagedList.js";
import { useRowEdit } from "~/composables/useRowEdit.js";

const { $store } = useNuxtApp();
const content = { resource: "note", itemKey: "seq_root_user_note_info_id", name: "メモ" };
const list = usePagedList(
  `note?seq_login_id=${$store.state.auth.seq_login_id}`, "note_list", "メモを取得できませんでした",
);
const deletion = useContentDelete(list, content);
const editor = useRowEdit(list, {
  ...content,
  allowCreate: true,
  toDraft: item => ({ title: item?.title ?? "", detail: item?.detail ?? "" }),
  toPayload: (draft, item) => item
    ? { ...draft }
    : { ...draft, seq_login_id: $store.state.auth.seq_login_id },
});
const busy = computed(() => editor.busy || deletion.pendingId !== null);
const headers = computed(() => [
  { title: "件名", key: "title" },
  { title: "本文", key: "detail", secondary: true },
  { title: "登録日時", key: "reg_date", secondary: true },
  { title: "更新日時", key: "update_date", secondary: true },
  ...(list.canWrite ? [{ title: "操作", key: "actions", sortable: false, width: 100 }] : []),
]);
const fields = [{ key: "title", label: "件名" }];

function preview(detail) {
  const characters = Array.from(detail ?? "");
  return characters.length > 15 ? characters.slice(0, 15).join("") + "..." : detail;
}
</script>
