<template>
  <div>
    <AppList
      :list="list"
      title="お知らせ一覧"
      icon="mdi-bullhorn-outline"
      :headers="headers"
      :fields="fields"
      :item-key="content.itemKey"
      detail-title="お知らせの詳細"
      detail-label="お知らせの詳細を表示"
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
          {{ item.title || "（タイトルなし）" }}
        </button>
      </template>
      <template #[`item.tag.name`]="{ item }">
        <v-chip v-if="item.tag?.name" :color="item.tag.color" size="small">
          <span class="list-truncate">{{ item.tag.name }}</span>
        </v-chip>
        <span v-else>—</span>
      </template>
      <template #[`item.detail`]="{ item }">
        <div class="list-truncate news-preview" v-html="sanitizeHtml(item.detail)"></div>
      </template>
      <template #[`item.actions`]="{ item }">
        <AppContentActions
          :label="content.name"
          :item-id="item.seq_news_info_id"
          :disabled="busy || list.loading || list.stale || item.seq_news_info_id == null"
          :deleting="deletion.pendingId === item.seq_news_info_id"
          @edit="editor.open(item)"
          @delete="deletion.remove(item)"
        />
      </template>
      <template #detail="{ item }">
        <dl class="detail-fields">
          <dt>お知らせID</dt><dd>{{ item.seq_news_info_id }}</dd>
          <dt>タイトル</dt><dd>{{ item.title || "（タイトルなし）" }}</dd>
          <dt>日付</dt><dd>{{ item.date || "—" }}</dd>
          <dt>タグ</dt><dd>{{ item.tag?.name || "—" }}</dd>
          <dt>登録日時</dt><dd>{{ item.reg_date || "—" }}</dd>
          <dt>更新日時</dt><dd>{{ item.update_date || "—" }}</dd>
          <dt>本文</dt><dd class="news-body" v-html="sanitizeHtml(item.detail)"></dd>
        </dl>
      </template>
    </AppList>
    <AppEditDialog
      :can-save="list.canWrite && (editor.creating || list.canRead)"
      v-model="editor.show"
      :title="editor.creating ? 'お知らせの登録' : 'お知らせの編集'"
      :dirty="editor.dirty"
      :busy="editor.busy"
      :error="editor.error"
      :submit-label="editor.creating ? '登録' : '更新'"
      @submit="editor.save"
      @reset="reset"
    >
      <NewsEntry v-model="editor.draft" :editing="!editor.creating" />
    </AppEditDialog>
  </div>
</template>

<script setup>
import DOMPurify from "dompurify";
import { computed } from "vue";
import { useContentDelete } from "~/composables/useContentDelete.js";
import { usePagedList } from "~/composables/usePagedList.js";
import { useRowEdit } from "~/composables/useRowEdit.js";
import { formatDateInput } from "~/utils/dateInput.mjs";

const content = { resource: "news", itemKey: "seq_news_info_id", name: "お知らせ" };
const list = usePagedList("news", "news_list", "お知らせを取得できませんでした");
const deletion = useContentDelete(list, content);
const editor = useRowEdit(list, {
  ...content,
  allowCreate: true,
  toDraft: item => ({
    title: item?.title ?? "",
    date: item ? (item.date ?? "").replaceAll("/", "-") : formatDateInput(new Date()),
    detail: item?.detail ?? "",
    tagName: item?.tag?.name ?? "",
    tagColor: item?.tag?.color || "blue",
  }),
  toPayload: (draft, item) => ({
    seq_news_info_id: item?.seq_news_info_id,
    title: draft.title,
    date: draft.date.replaceAll("-", "/"),
    detail: draft.detail,
    tag: { name: draft.tagName, color: draft.tagColor },
  }),
});
const busy = computed(() => editor.busy || deletion.pendingId !== null);
const headers = computed(() => [
  { title: "ID", key: content.itemKey, secondary: true, width: 86 },
  { title: "タイトル", key: "title" },
  { title: "タグ", key: "tag.name" },
  { title: "日付", key: "date", secondary: true },
  { title: "本文", key: "detail", secondary: true },
  ...(list.canWrite ? [{ title: "操作", key: "actions", sortable: false, width: 100 }] : []),
]);
const fields = computed(() => [
  { key: "title", label: "タイトル" },
  {
    key: "tag", label: "タグ", read: item => item.tag?.name,
    options: [...new Set(list.items.map(item => item.tag?.name).filter(Boolean))],
  },
]);

function reset() {
  editor.reset();
  editor.draft.tagColor = "blue";
}

function sanitizeHtml(html) {
  // 非対応環境では、DOMPurify が入力をそのまま返すため描画しない。
  if (!DOMPurify.isSupported) return "";

  return DOMPurify.sanitize(html ?? "", {
    USE_PROFILES: { html: true },
    // 記事の本文に入力欄や画面全体へ作用するスタイルを持ち込ませない。
    FORBID_TAGS: [
      "style", "form", "input", "button", "select", "textarea", "fieldset", "label", "option",
    ],
    FORBID_ATTR: ["style"],
    RETURN_TRUSTED_TYPE: false,
  });
}
</script>

<style scoped>
.news-preview { max-height: 1.6em; }
.news-body { overflow: auto; }
.news-body :deep(img) { max-width: 100%; height: auto; }
</style>
